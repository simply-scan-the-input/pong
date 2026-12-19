package com.example.btchat

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

val APP_UUID: UUID = UUID.fromString("a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d")

@SuppressLint("MissingPermission")
class AcceptThread(
    private val adapter: BluetoothAdapter,
    private val onConnected: (BluetoothSocket) -> Unit,
    private val onError: (String) -> Unit
) : Thread() {

    private var serverSocket: BluetoothServerSocket? = null

    override fun run() {
        try {
            serverSocket = adapter.listenUsingRfcommWithServiceRecord("BTChat", APP_UUID)
            val socket = serverSocket?.accept()
            if (socket != null) {
                onConnected(socket)
                serverSocket?.close()
            }
        } catch (e: IOException) {
            onError("Błąd serwera: ${e.message}")
        }
    }

    fun cancel() {
        try { serverSocket?.close() } catch (_: IOException) {}
    }
}

@SuppressLint("MissingPermission")
class ConnectThread(
    private val device: BluetoothDevice,
    private val onConnected: (BluetoothSocket) -> Unit,
    private val onError: (String) -> Unit
) : Thread() {

    private var socket: BluetoothSocket? = null

    override fun run() {
        try {
            socket = device.createRfcommSocketToServiceRecord(APP_UUID)
            socket?.connect()
            socket?.let { onConnected(it) }
        } catch (e: IOException) {
            onError("Błąd połączenia: ${e.message}")
            cancel()
        }
    }

    fun cancel() {
        try { socket?.close() } catch (_: IOException) {}
    }
}

class ConnectedThread(
    private val socket: BluetoothSocket,
    private val onMessageReceived: (String) -> Unit,
    private val onDisconnected: () -> Unit
) : Thread() {

    private val inputStream: InputStream = socket.inputStream
    private val outputStream: OutputStream = socket.outputStream

    override fun run() {
        val buffer = ByteArray(1024)
        while (true) {
            try {
                val bytes = inputStream.read(buffer)
                if (bytes > 0) {
                    val msg = String(buffer, 0, bytes, Charsets.UTF_8)
                    onMessageReceived(msg)
                }
            } catch (_: IOException) {
                onDisconnected()
                break
            }
        }
    }

    fun write(message: String) {
        try {
            outputStream.write(message.toByteArray(Charsets.UTF_8))
        } catch (_: IOException) {}
    }

    fun cancel() {
        try { socket.close() } catch (_: IOException) {}
    }
}
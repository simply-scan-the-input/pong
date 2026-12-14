package com.example.pong

import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket

private const val TAG = "PONG_NET"

class ServerThread(
    private val port: Int = 8080,
    private val onConnected: () -> Unit,
    private val getServerState: () -> String,
    private val onClientData: (String) -> Unit
) : Thread() {

    @Volatile private var running = true
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null

    override fun run() {
        try {
            Log.d(TAG, "[SERWER] Start na porcie $port, czekam na klienta...")
            serverSocket = ServerSocket(port)
            clientSocket = serverSocket?.accept()
            Log.d(TAG, "[SERWER] Klient dolaczyl: ${clientSocket?.inetAddress}")
            onConnected()

            val reader = BufferedReader(
                InputStreamReader(clientSocket!!.getInputStream())
            )
            val writer = PrintWriter(clientSocket!!.getOutputStream(), true)

            var count = 0
            while (running) {
                val state = getServerState()
                writer.println(state)
                val line = reader.readLine() ?: break
                onClientData(line)

                if (++count % 30 == 0) {
                    Log.d(TAG, "[SERWER] Wyslano: $state | Odebrano: $line")
                }
                sleep(30)
            }
        } catch (e: Exception) {
            Log.e(TAG, "[SERWER] Blad: ${e.message}", e)
        } finally {
            Log.d(TAG, "[SERWER] Zamykanie polaczenia")
            close()
        }
    }

    fun close() {
        running = false
        try { clientSocket?.close() } catch (_: Exception) {}
        try { serverSocket?.close() } catch (_: Exception) {}
    }
}

class ClientThread(
    private val dstAddress: String,
    private val dstPort: Int = 8080,
    private val onConnected: () -> Unit,
    private val getClientData: () -> String,
    private val onServerState: (String) -> Unit
) : Thread() {

    @Volatile private var running = true
    private var socket: Socket? = null

    override fun run() {
        try {
            Log.d(TAG, "[KLIENT] Laczenie z $dstAddress:$dstPort...")
            socket = Socket(dstAddress, dstPort)
            Log.d(TAG, "[KLIENT] Polaczono z serwerem!")
            onConnected()

            val reader = BufferedReader(
                InputStreamReader(socket!!.getInputStream())
            )
            val writer = PrintWriter(socket!!.getOutputStream(), true)

            var count = 0
            while (running) {
                val line = reader.readLine() ?: break
                onServerState(line)
                val paddle = getClientData()
                writer.println(paddle)

                if (++count % 30 == 0) {
                    Log.d(TAG, "[KLIENT] Odebrano: $line | Wyslano: $paddle")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "[KLIENT] Blad: ${e.message}", e)
        } finally {
            Log.d(TAG, "[KLIENT] Zamykanie polaczenia")
            close()
        }
    }

    fun close() {
        running = false
        try { socket?.close() } catch (_: Exception) {}
    }
}
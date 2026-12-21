package com.example.btchat

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Intent
import android.widget.TextView
import java.net.Socket
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ListView
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var targetDevice: BluetoothDevice? = null

    private lateinit var pairedDevicesSpinner: Spinner
    private lateinit var messagesListView: ListView
    private lateinit var etMessage: EditText
    private lateinit var cbSound: CheckBox
    private lateinit var tvStatus: TextView

    private val messages = ArrayList<String>()
    private lateinit var messagesAdapter: ArrayAdapter<String>

    private var acceptThread: TcpAcceptThread? = null
    private var connectThread: TcpConnectThread? = null
    private var connectedThread: TcpConnectedThread? = null
    private var toneGenerator: ToneGenerator? = null

    private val bluetoothPermissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.getOrDefault(Manifest.permission.BLUETOOTH_CONNECT, false)) {
            checkAndEnableBluetooth()
        }
    }

    private val requestEnableBluetooth = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            loadPairedDevices()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        pairedDevicesSpinner = findViewById(R.id.pairedDevicesSpinner)
        messagesListView = findViewById(R.id.messagesListView)
        etMessage = findViewById(R.id.etMessage)
        cbSound = findViewById(R.id.cbSound)

        messagesAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, messages)
        messagesListView.adapter = messagesAdapter

        toneGenerator = try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
        } catch (_: Exception) {
            null
        }

        findViewById<Button>(R.id.btnServer).setOnClickListener {
            // Zamieniamy Server na Connect, bo oba łacza się do Twojego Maca po lokalnym WiFi
            closeThreads()
            Toast.makeText(this, "Emulator (Lewy) łączy z Macem...", Toast.LENGTH_SHORT).show()
            connectThread = TcpConnectThread(
                ip = "192.168.1.60",
                port = 9876,
                onConnected = { socket -> startConnectedThread(socket) },
                onError = { err -> runOnUiThread { Toast.makeText(this, err, Toast.LENGTH_SHORT).show() } }
            ).also { it.start() }
        }

        findViewById<Button>(R.id.btnConnect).setOnClickListener {
            // To samo!
            closeThreads()
            Toast.makeText(this, "Emulator (Prawy) łączy z Macem...", Toast.LENGTH_SHORT).show()
            connectThread = TcpConnectThread(
                ip = "192.168.1.60",
                port = 9876,
                onConnected = { socket -> startConnectedThread(socket) },
                onError = { err -> runOnUiThread { Toast.makeText(this, err, Toast.LENGTH_SHORT).show() } }
            ).also { it.start() }
        }

        findViewById<Button>(R.id.btnSend).setOnClickListener {
            val text = etMessage.text.toString().trim()
            if (text.isNotEmpty() && connectedThread != null) {
                connectedThread?.write(text)
                messages.add("Ja: $text")
                messagesAdapter.notifyDataSetChanged()
                etMessage.text.clear()
            }
        }

        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Brak obsługi Bluetooth", Toast.LENGTH_LONG).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            bluetoothPermissionRequest.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
        } else {
            checkAndEnableBluetooth()
        }
    }

    @SuppressLint("MissingPermission")
    private fun checkAndEnableBluetooth() {
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            requestEnableBluetooth.launch(enableBtIntent)
        } else {
            loadPairedDevices()
        }
    }

    @SuppressLint("MissingPermission")
    private fun loadPairedDevices() {
        val pairedDevices = bluetoothAdapter?.bondedDevices ?: return
        val pairedDeviceList = ArrayList<String>()
        for (device in pairedDevices) {
            pairedDeviceList.add("${device.name} [${device.address}]")
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, pairedDeviceList)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        pairedDevicesSpinner.adapter = adapter

        if (pairedDeviceList.isNotEmpty()) {
            pairedDevicesSpinner.setSelection(0)
        }

        pairedDevicesSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                val deviceDesc = parent.getItemAtPosition(position).toString()
                val mac = deviceDesc.substring(deviceDesc.indexOf('[') + 1, deviceDesc.indexOf(']'))
                for (device in pairedDevices) {
                    if (device.address == mac) {
                        targetDevice = device
                    }
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun startConnectedThread(socket: Socket) {
        connectedThread = TcpConnectedThread(
            socket = socket,
            onMessageReceived = { msg ->
                runOnUiThread {
                    messages.add("Rozmówca: $msg")
                    messagesAdapter.notifyDataSetChanged()
                    if (cbSound.isChecked && toneGenerator != null) {
                        try {
                            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                        } catch (e: Exception) {
                            // Ignoruj błędy związane z brakiem dźwięku w emulatorze
                        }
                    }
                }
            },
            onDisconnected = {
                runOnUiThread {
                    Toast.makeText(this, "Rozłączono", Toast.LENGTH_SHORT).show()
                }
            }
        ).also { it.start() }

        runOnUiThread {
            Toast.makeText(this, "Połączono!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun closeThreads() {
        acceptThread?.cancel()
        connectThread?.cancel()
        connectedThread?.cancel()
    }

    private fun getLocalIpAddress(): String {
        try {
            val en = java.net.NetworkInterface.getNetworkInterfaces()
            while (en.hasMoreElements()) {
                val intf = en.nextElement()
                val enumIpAddr = intf.inetAddresses
                while (enumIpAddr.hasMoreElements()) {
                    val inetAddress = enumIpAddr.nextElement()
                    if (!inetAddress.isLoopbackAddress && inetAddress is java.net.Inet4Address) {
                        return inetAddress.hostAddress ?: ""
                    }
                }
            }
        } catch (ex: Exception) {
            ex.printStackTrace()
        }
        return "Brak IP"
    }

    override fun onDestroy() {
        super.onDestroy()
        closeThreads()
        toneGenerator?.release()
    }
}
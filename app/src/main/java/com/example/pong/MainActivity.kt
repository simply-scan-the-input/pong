package com.example.pong

import android.os.Bundle
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout

class MainActivity : AppCompatActivity() {

    private lateinit var drawView: DrawView
    private var serverThread: ServerThread? = null
    private var clientThread: ClientThread? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val layout = findViewById<ConstraintLayout>(R.id.mainView)
        drawView = DrawView(this)
        drawView.layoutParams = ConstraintLayout.LayoutParams(
            ConstraintLayout.LayoutParams.MATCH_PARENT,
            ConstraintLayout.LayoutParams.MATCH_PARENT
        )
        layout.addView(drawView)

        showRoleDialog()
    }

    private fun showRoleDialog() {
        val ipInput = EditText(this).apply {
            hint = "Adres IP serwera (np. 192.168.1.10)"
            setText("10.0.2.2")
        }

        AlertDialog.Builder(this)
            .setTitle("Tryb sieciowy Pong")
            .setMessage("Wybierz rolę urządzenia lub podaj IP serwera:")
            .setView(ipInput)
            .setCancelable(false)
            .setPositiveButton("Serwer (Góra)") { _, _ ->
                drawView.role = GameRole.SERVER
                serverThread = ServerThread(
                    port = 8080,
                    onConnected = { drawView.isConnected = true },
                    getServerState = { drawView.exportServerState() },
                    onClientData = { drawView.importClientPaddle(it) }
                ).also { it.start() }
            }
            .setNegativeButton("Klient (Dół)") { _, _ ->
                val ip = ipInput.text.toString().trim()
                drawView.role = GameRole.CLIENT
                clientThread = ClientThread(
                    dstAddress = ip,
                    dstPort = 8080,
                    onConnected = { drawView.isConnected = true },
                    getClientData = { drawView.exportClientPaddle() },
                    onServerState = { drawView.importServerState(it) }
                ).also { it.start() }
            }
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        serverThread?.close()
        clientThread?.close()
    }
}
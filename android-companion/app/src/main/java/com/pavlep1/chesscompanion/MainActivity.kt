package com.pavlep1.chesscompanion

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ActivityCompat
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

class MainActivity : Activity() {
    private val serviceId = UUID.fromString("6a2f4c7d-8e9b-4a1c-9d0e-112233445566")
    private var socket: BluetoothSocket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null
    private lateinit var status: TextView
    private lateinit var address: EditText
    private lateinit var from: EditText
    private lateinit var to: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
        }
        status = TextView(this).apply { text = "Pair the Nokia with this Android phone first." }
        address = EditText(this).apply { hint = "Paired Nokia Bluetooth MAC address" }
        from = EditText(this).apply { hint = "From square (0–63)"; inputType = 2 }
        to = EditText(this).apply { hint = "To square (0–63)"; inputType = 2 }
        layout.addView(status)
        layout.addView(address)
        layout.addView(Button(this).apply {
            text = "Connect to Nokia"
            setOnClickListener { connect() }
        })
        layout.addView(from)
        layout.addView(to)
        layout.addView(Button(this).apply {
            text = "Send test move"
            setOnClickListener { sendMove() }
        })
        setContentView(layout)
    }

    private fun connect() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 7)
            status.text = "Allow Bluetooth permission, then tap Connect again."
            return
        }
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Enable Bluetooth on this Android phone."
            return
        }
        Thread {
            try {
                val device = adapter.getRemoteDevice(address.text.toString().trim())
                val candidate = device.createRfcommSocketToServiceRecord(serviceId)
                adapter.cancelDiscovery()
                candidate.connect()
                socket = candidate
                input = DataInputStream(candidate.inputStream)
                output = DataOutputStream(candidate.outputStream)
                runOnUiThread { status.text = "Connected. Waiting for chess moves." }
                listen()
            } catch (e: Exception) {
                runOnUiThread { status.text = "Connection failed: ${e.message}" }
            }
        }.start()
    }

    private fun listen() {
        try {
            while (socket?.isConnected == true) {
                val packet = input?.readUTF() ?: break
                runOnUiThread { status.text = "Nokia sent: $packet" }
            }
        } catch (e: Exception) {
            runOnUiThread { status.text = "Bluetooth disconnected." }
        }
    }

    private fun sendMove() {
        val a = from.text.toString().toIntOrNull()
        val b = to.text.toString().toIntOrNull()
        if (a == null || b == null || a !in 0..63 || b !in 0..63) {
            status.text = "Enter square indexes from 0 to 63."
            return
        }
        Thread {
            try {
                output?.writeUTF("M|$a|$b|0")
                output?.flush()
                runOnUiThread { status.text = "Move packet sent." }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Send failed: ${e.message}" }
            }
        }.start()
    }

    override fun onDestroy() {
        try { socket?.close() } catch (_: Exception) { }
        super.onDestroy()
    }
}

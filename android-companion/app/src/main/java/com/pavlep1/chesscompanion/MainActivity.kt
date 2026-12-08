package com.pavlep1.chesscompanion

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Build
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

/** Android-side chessboard and RFCOMM client for a Nokia JSR-82 host. */
class MainActivity : Activity() {
    private val serviceId = UUID.fromString("6a2f4c7d-8e9b-4a1c-9d0e-112233445566")
    private val engine = ChessEngine()
    private var socket: BluetoothSocket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null
    private var selected = -1
    private lateinit var status: TextView
    private lateinit var address: EditText
    private lateinit var boardGrid: GridLayout
    private val squares = arrayOfNulls<TextView>(64)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 20, 12, 12)
            setBackgroundColor(Color.rgb(23, 27, 34))
        }
        status = TextView(this).apply {
            text = "Pair Android with the Nokia first. Nokia hosts the game."
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        address = EditText(this).apply {
            hint = "Nokia Bluetooth MAC address"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(0xFFADB5C0.toInt())
        }
        val connect = Button(this).apply {
            text = "Connect to Nokia"
            setOnClickListener { connect() }
        }
        boardGrid = GridLayout(this).apply {
            rowCount = 8
            columnCount = 8
            setBackgroundColor(Color.DKGRAY)
        }
        layout.addView(status)
        layout.addView(address)
        layout.addView(connect)
        layout.addView(boardGrid)
        setContentView(layout)
        buildBoard()
        refreshBoard()
    }

    private fun buildBoard() {
        val cell = (resources.displayMetrics.widthPixels - 24) / 8
        for (row in 0..7) {
            for (file in 0..7) {
                val square = (7 - row) * 8 + (7 - file)
                val view = TextView(this).apply {
                    gravity = Gravity.CENTER
                    textSize = 28f
                    setTextColor(0xFF252932.toInt())
                    setBackgroundColor(if ((row + file) % 2 == 0) 0xFFF0DDB4.toInt() else 0xFF986B45.toInt())
                    setOnClickListener { onSquare(square) }
                }
                val params = GridLayout.LayoutParams().apply {
                    width = cell
                    height = cell
                    rowSpec = GridLayout.spec(row)
                    columnSpec = GridLayout.spec(file)
                }
                boardGrid.addView(view, params)
                squares[square] = view
            }
        }
    }

    private fun connect() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED ||
             checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN), 7)
            status.text = "Allow Bluetooth permission, then tap Connect again."
            return
        }
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Enable Bluetooth on Android."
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
                runOnUiThread { status.text = "Connected. Waiting for Nokia (White) to move." }
                listenForNokiaMoves()
            } catch (e: Exception) {
                runOnUiThread { status.text = "Connection failed: ${e.message}" }
            }
        }.start()
    }

    private fun listenForNokiaMoves() {
        try {
            while (socket?.isConnected == true) {
                val packet = input?.readUTF() ?: break
                val fields = packet.split('|')
                if (fields.size == 4 && fields[0] == "M") {
                    val from = fields[1].toInt()
                    val to = fields[2].toInt()
                    runOnUiThread {
                        if (engine.turn == 1 && engine.play(from, to)) {
                            selected = -1
                            refreshBoard()
                            status.text = "Nokia moved. Your turn (Black)."
                        } else {
                            status.text = "Received an invalid or out-of-turn move."
                        }
                    }
                }
            }
        } catch (_: Exception) {
            runOnUiThread { status.text = "Bluetooth disconnected." }
        }
    }

    private fun onSquare(square: Int) {
        if (socket?.isConnected != true) {
            status.text = "Connect to the Nokia before playing."
            return
        }
        if (engine.turn != -1) {
            status.text = "Wait for the Nokia to make its move."
            return
        }
        if (selected < 0) {
            if (engine.board[square] < 0) {
                selected = square
                refreshBoard()
            }
            return
        }
        if (square == selected) {
            selected = -1
            refreshBoard()
            return
        }
        val from = selected
        if (engine.play(from, square)) {
            selected = -1
            refreshBoard()
            Thread {
                try {
                    output?.writeUTF("M|$from|$square|0")
                    output?.flush()
                    runOnUiThread { status.text = "Move sent. Waiting for Nokia." }
                } catch (e: Exception) {
                    runOnUiThread { status.text = "Move send failed: ${e.message}" }
                }
            }.start()
        } else if (engine.board[square] < 0) {
            selected = square
            refreshBoard()
        } else {
            status.text = "That is not a legal move."
        }
    }

    private fun refreshBoard() {
        val legal = if (selected >= 0) engine.legalMovesFrom(selected) else null
        for (square in 0..63) {
            val view = squares[square] ?: continue
            val file = square % 8
            val rank = square / 8
            val row = 7 - rank
            val displayFile = 7 - file
            val light = (row + displayFile) % 2 == 0
            var background = if (light) 0xFFF0DDB4.toInt() else 0xFF986B45.toInt()
            val piece = engine.board[square]
            view.text = pieceGlyph(piece)
            view.setTextColor(if (piece < 0) Color.WHITE else 0xFF252932.toInt())
            if (square == selected) background = 0xFFE0B84F.toInt()
            if (legal != null) {
                for (i in 0 until legal.size) {
                    val move = legal.elementAt(i) as Move
                    if (move.to == square) {
                        background = 0xFF6E9F72.toInt()
                        if (piece == 0) view.text = "•" else view.text = "×" + pieceGlyph(piece)
                    }
                }
            }
            view.setBackgroundColor(background)
        }
    }

    private fun pieceGlyph(piece: Int): String {
        return when (piece) {
            ChessEngine.PAWN -> "♙"
            ChessEngine.KNIGHT -> "♘"
            ChessEngine.BISHOP -> "♗"
            ChessEngine.ROOK -> "♖"
            ChessEngine.QUEEN -> "♕"
            ChessEngine.KING -> "♔"
            -ChessEngine.PAWN -> "♟"
            -ChessEngine.KNIGHT -> "♞"
            -ChessEngine.BISHOP -> "♝"
            -ChessEngine.ROOK -> "♜"
            -ChessEngine.QUEEN -> "♛"
            -ChessEngine.KING -> "♚"
            else -> ""
        }
    }

    override fun onDestroy() {
        try { socket?.close() } catch (_: Exception) { }
        super.onDestroy()
    }
}

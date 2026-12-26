package com.pavlep1.chesscompanion

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import kotlin.concurrent.thread
import kotlin.math.min

/**
 * Large, responsive Android companion for the Nokia J2ME Chess MIDlet.
 * Nokia hosts RFCOMM and is authoritative for the shared chess clock.
 */
class MainActivity : Activity() {
    private val serviceId = UUID.fromString("6a2f4c7d-8e9b-4a1c-9d0e-112233445566")
    private val engine = ChessEngine()
    private var socket: BluetoothSocket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null
    private var selected = -1
    private var gameOver = false
    @Volatile private var connected = false

    private lateinit var status: TextView
    private lateinit var devicePicker: Spinner
    private lateinit var connectButton: Button
    private lateinit var disconnectButton: Button
    private lateinit var boardView: ChessBoardView
    private val pairedDevices = mutableListOf<BluetoothDevice>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF17212B.toInt()
        window.navigationBarColor = 0xFF17212B.toInt()
        buildInterface()
        requestBluetoothPermissions()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(0xFF17212B.toInt())
        }

        status = TextView(this).apply {
            text = "♟  Pair your Nokia, then tap Connect"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 19f
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(12))
        }
        root.addView(status, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val deviceLabel = TextView(this).apply {
            text = "PAIRED NOKIA PHONE"
            setTextColor(0xFFB9C7D5.toInt())
            textSize = 13f
            gravity = Gravity.START
        }
        root.addView(deviceLabel)

        devicePicker = Spinner(this).apply {
            minimumHeight = dp(56)
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        root.addView(devicePicker, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(58)
        ))

        connectButton = bigButton("🔵  CONNECT TO NOKIA").apply {
            setOnClickListener { connectToSelectedDevice() }
        }
        root.addView(connectButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(68)
        ))

        val boardFrame = FrameLayout(this).apply {
            setPadding(0, dp(8), 0, dp(8))
        }
        boardView = ChessBoardView()
        boardFrame.addView(boardView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
            Gravity.CENTER
        ))
        root.addView(boardFrame, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val newGame = bigButton("↻  NEW GAME").apply {
            setOnClickListener {
                if (connected) {
                    Toast.makeText(this@MainActivity,
                        "Disconnect before starting a new game.", Toast.LENGTH_SHORT).show()
                } else {
                    engine.reset()
                    selected = -1
                    gameOver = false
                    status.text = "New game — White to move"
                    boardView.invalidate()
                }
            }
        }
        disconnectButton = bigButton("⏏  DISCONNECT").apply {
            isEnabled = false
            setOnClickListener { disconnect("Disconnected.") }
        }
        actions.addView(newGame, LinearLayout.LayoutParams(0, dp(68), 1f).apply {
            marginEnd = dp(6)
        })
        actions.addView(disconnectButton, LinearLayout.LayoutParams(0, dp(68), 1f).apply {
            marginStart = dp(6)
        })
        root.addView(actions)

        setContentView(root)
    }

    private fun bigButton(label: String): Button = Button(this).apply {
        text = label
        textSize = 17f
        isAllCaps = false
        minHeight = dp(64)
        minimumHeight = dp(64)
        setPadding(dp(10), dp(8), dp(10), dp(8))
    }

    private fun requestBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needed = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            ).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            if (needed.isNotEmpty()) {
                requestPermissions(needed.toTypedArray(), 41)
                return
            }
        }
        populatePairedDevices()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.isNotEmpty() && grantResults.all {
                    it == PackageManager.PERMISSION_GRANTED
                }) {
                populatePairedDevices()
            } else {
                status.text = "Bluetooth permission is needed to find your paired Nokia."
            }
        }
    }

    @Suppress("MissingPermission")
    private fun populatePairedDevices() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null) {
            status.text = "This Android device does not have Bluetooth."
            connectButton.isEnabled = false
            return
        }
        try {
            pairedDevices.clear()
            pairedDevices.addAll(adapter.bondedDevices.sortedBy {
                it.name ?: it.address
            })
            val labels = if (pairedDevices.isEmpty()) {
                listOf("No paired devices — pair the Nokia in Android Settings")
            } else {
                pairedDevices.map { device ->
                    (device.name ?: "Bluetooth device") + "  •  " + device.address
                }
            }
            devicePicker.adapter = ArrayAdapter(
                this, android.R.layout.simple_spinner_dropdown_item, labels
            ).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            status.text = if (pairedDevices.isEmpty()) {
                "First pair the Nokia in Android Bluetooth settings."
            } else {
                "Nokia host: choose the paired phone and tap Connect."
            }
        } catch (e: SecurityException) {
            status.text = "Allow Bluetooth permission, then reopen the app."
        }
    }

    @Suppress("MissingPermission")
    private fun connectToSelectedDevice() {
        if (connected) return
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Turn on Bluetooth on Android first."
            return
        }
        if (pairedDevices.isEmpty()) {
            status.text = "Pair the Nokia in Android Settings, then reopen this screen."
            return
        }
        val device = pairedDevices.getOrNull(devicePicker.selectedItemPosition) ?: return
        connectButton.isEnabled = false
        status.text = "Connecting to ${device.name ?: "Nokia"}…"

        thread(name = "NokiaBluetoothConnect") {
            var candidate: BluetoothSocket? = null
            try {
                candidate = device.createRfcommSocketToServiceRecord(serviceId)
                adapter.cancelDiscovery()
                candidate.connect()
                socket = candidate
                input = DataInputStream(candidate.inputStream)
                output = DataOutputStream(candidate.outputStream)
                connected = true
                runOnUiThread {
                    connectButton.isEnabled = false
                    disconnectButton.isEnabled = true
                    status.text = "Connected. Nokia plays White — waiting for its move."
                    boardView.invalidate()
                }
                listenForNokia()
            } catch (e: Exception) {
                try { candidate?.close() } catch (_: Exception) { }
                runOnUiThread {
                    connectButton.isEnabled = true
                    status.text = "Could not connect. Check that Nokia is on Bluetooth Host."
                }
            }
        }
    }

    private fun listenForNokia() {
        try {
            while (connected) {
                val packet = input?.readUTF() ?: break
                val fields = packet.split('|')
                when {
                    fields.size == 4 && fields[0] == "M" -> {
                        val from = fields[1].toInt()
                        val to = fields[2].toInt()
                        val promotion = fields[3].toInt()
                        runOnUiThread {
                            if (!gameOver && engine.turn == 1 &&
                                engine.play(Move(from, to, promotion, false, false))) {
                                selected = -1
                                boardView.invalidate()
                                val result = engine.status()
                                if (result != 0) {
                                    gameOver = true
                                    status.text = if (result == 2) "Checkmate — you lose."
                                    else "Draw — stalemate."
                                } else {
                                    status.text = "Nokia moved. Your turn — Black."
                                }
                            } else if (!gameOver) {
                                status.text = "The Nokia sent an invalid move. Reconnect to resync."
                            }
                        }
                    }
                    fields.size == 2 && fields[0] == "T" -> {
                        val winner = fields[1].toInt()
                        runOnUiThread {
                            gameOver = true
                            selected = -1
                            boardView.invalidate()
                            status.text = if (winner == 1) "White wins on time."
                            else "Black wins on time."
                        }
                    }
                    else -> runOnUiThread {
                        status.text = "Received an unknown Bluetooth message."
                    }
                }
            }
        } catch (_: Exception) {
            // A closed RFCOMM stream is a real disconnect, not a chess-clock timeout.
        } finally {
            runOnUiThread {
                if (connected) disconnect("Bluetooth connection lost.")
            }
        }
    }

    private fun onSquareTapped(square: Int) {
        if (!connected || gameOver) {
            if (!connected) status.text = "Connect to the Nokia host before playing."
            return
        }
        if (engine.turn != -1) {
            status.text = "Wait for the Nokia to make its move."
            return
        }

        if (selected < 0) {
            if (engine.board[square] < 0) {
                selected = square
                boardView.invalidate()
            }
            return
        }
        if (square == selected) {
            selected = -1
            boardView.invalidate()
            return
        }

        val from = selected
        val move = engine.legalMovesFrom(from).firstOrNull {
            (it as Move).to == square
        } as? Move

        if (move != null && engine.play(move)) {
            selected = -1
            boardView.invalidate()
            thread(name = "NokiaMoveSend") {
                try {
                    synchronized(this) {
                        output?.writeUTF("M|${move.from}|${move.to}|${move.promotion}")
                        output?.flush()
                    }
                    runOnUiThread {
                        val result = engine.status()
                        if (result != 0) {
                            gameOver = true
                            status.text = if (result == 2) "Checkmate — you win."
                            else "Draw — stalemate."
                        } else {
                            status.text = "Move sent. Waiting for Nokia — White."
                        }
                    }
                } catch (_: Exception) {
                    runOnUiThread { disconnect("Move could not be sent. Bluetooth lost.") }
                }
            }
        } else if (engine.board[square] < 0) {
            selected = square
            boardView.invalidate()
        } else {
            status.text = "That is not a legal move."
        }
    }

    private fun disconnect(message: String) {
        connected = false
        try { socket?.close() } catch (_: Exception) { }
        socket = null
        input = null
        output = null
        selected = -1
        connectButton.isEnabled = true
        disconnectButton.isEnabled = false
        status.text = message
        boardView.invalidate()
    }

    override fun onDestroy() {
        connected = false
        try { socket?.close() } catch (_: Exception) { }
        super.onDestroy()
    }

    /**
     * Draws a square board inside whatever space the device provides.
     * The board grows on tablets/tabletop displays and stays within phone screens.
     */
    private inner class ChessBoardView : View(this@MainActivity) {
        private val squarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            style = Paint.Style.FILL
            typeface = android.graphics.Typeface.create(
                "serif", android.graphics.Typeface.NORMAL
            )
        }
        private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyphs = mapOf(
            ChessEngine.KING to "♔", ChessEngine.QUEEN to "♕",
            ChessEngine.ROOK to "♖", ChessEngine.BISHOP to "♗",
            ChessEngine.KNIGHT to "♘", ChessEngine.PAWN to "♙",
            -ChessEngine.KING to "♚", -ChessEngine.QUEEN to "♛",
            -ChessEngine.ROOK to "♜", -ChessEngine.BISHOP to "♝",
            -ChessEngine.KNIGHT to "♞", -ChessEngine.PAWN to "♟"
        )

        init {
            isClickable = true
            contentDescription = "Chess board. Tap a piece, then its destination."
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val size = min(width.toFloat(), height.toFloat())
            if (size <= 0f) return
            val left = (width - size) / 2f
            val top = (height - size) / 2f
            val cell = size / 8f
            val legalTargets = HashSet<Int>()
            if (selected >= 0) {
                val moves = engine.legalMovesFrom(selected)
                for (i in 0 until moves.size) {
                    legalTargets.add((moves.elementAt(i) as Move).to)
                }
            }

            for (row in 0..7) {
                for (file in 0..7) {
                    val square = (7 - row) * 8 + file
                    val x = left + file * cell
                    val y = top + row * cell
                    squarePaint.color = if ((row + file) % 2 == 0)
                        0xFFF0DDB4.toInt() else 0xFF986B45.toInt()
                    canvas.drawRect(x, y, x + cell, y + cell, squarePaint)

                    if (square == selected) {
                        squarePaint.color = 0xAAE6C34A.toInt()
                        canvas.drawRect(x, y, x + cell, y + cell, squarePaint)
                    } else if (square in legalTargets) {
                        markerPaint.color = 0xAA287A48.toInt()
                        canvas.drawCircle(x + cell / 2, y + cell / 2,
                            cell * 0.13f, markerPaint)
                    }

                    val piece = engine.board[square]
                    val glyph = glyphs[piece]
                    if (glyph != null) {
                        piecePaint.textSize = cell * 0.76f
                        piecePaint.color = if (piece > 0) 0xFFFFFEF5.toInt()
                            else 0xFF17191D.toInt()
                        piecePaint.setShadowLayer(cell * 0.025f, 0f, cell * 0.025f,
                            if (piece > 0) 0xFF252525.toInt() else 0x66FFFFFF)
                        val baseline = y + cell / 2f -
                            (piecePaint.ascent() + piecePaint.descent()) / 2f
                        canvas.drawText(glyph, x + cell / 2f, baseline, piecePaint)
                        piecePaint.clearShadowLayer()
                    }
                }
            }

            squarePaint.color = 0xFF263746.toInt()
            squarePaint.style = Paint.Style.STROKE
            squarePaint.strokeWidth = maxOf(2f, cell * 0.025f)
            canvas.drawRect(left, top, left + size, top + size, squarePaint)
            squarePaint.style = Paint.Style.FILL
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action != MotionEvent.ACTION_UP) return true
            val size = min(width.toFloat(), height.toFloat())
            if (size <= 0f) return true
            val left = (width - size) / 2f
            val top = (height - size) / 2f
            val x = event.x - left
            val y = event.y - top
            if (x < 0 || y < 0 || x >= size || y >= size) return true
            val file = (x / (size / 8f)).toInt().coerceIn(0, 7)
            val row = (y / (size / 8f)).toInt().coerceIn(0, 7)
            onSquareTapped((7 - row) * 8 + file)
            performClick()
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
    }
}

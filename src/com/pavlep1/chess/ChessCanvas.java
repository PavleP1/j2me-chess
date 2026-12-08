package com.pavlep1.chess;

import java.util.Vector;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Font;

/**
 * Responsive MIDP chess screen. Uses vector-drawn pieces so no external
 * image files or Unicode chess glyph support are required.
 */
final class ChessCanvas extends Canvas {
    private static final int SCREEN_MENU = 0;
    private static final int SCREEN_GAME = 1;
    private static final int SCREEN_SETTINGS = 2;

    private static final int BACKGROUND = 0x171B22;
    private static final int WHITE = 0xF5F0E6;
    private static final int BLACK = 0x252932;
    private static final int GOLD = 0xD8B56A;
    private static final int DOT = 0x277A4B;

    private final ChessMIDlet midlet;
    private final ChessEngine engine = new ChessEngine();
    private int screen = SCREEN_MENU;
    private int menuIndex;
    private int selected = 12;
    private int origin = -1;
    private Vector targets = new Vector();
    private int themeIndex;
    private boolean t9Mode;
    private String message = "White to move";
    private boolean vsComputer;
    private boolean vsBluetooth;
    private boolean btConnected;
    private BluetoothLink bluetooth;
    private boolean aiThinking;
    private int aiLevel = 2;
    private final ChessAI ai = new ChessAI();
    private String lastMove = "";
    private final ChessClock clock = new ChessClock(10);
    private final Vector moveHistory = new Vector();
    private boolean clockTicker;

    private int animFrom = -1;
    private int animTo = -1;
    private int animPiece;
    private int animFrame;
    private boolean animating;

    ChessCanvas(ChessMIDlet midlet) {
        this.midlet = midlet;
        setFullScreenMode(true);
    }

    void stop() {
        animating = false;
        clockTicker = false;
        clock.stop(engine.turn);
        if (bluetooth != null) bluetooth.close();
        btConnected = false;
    }

    protected void paint(Graphics g) {
        int w = getWidth(), h = getHeight();
        g.setColor(BACKGROUND);
        g.fillRect(0, 0, w, h);
        if (screen == SCREEN_MENU) drawMenu(g, w, h);
        else if (screen == SCREEN_SETTINGS) drawSettings(g, w, h);
        else drawGame(g, w, h);
    }

    private void drawMenu(Graphics g, int w, int h) {
        g.setColor(GOLD);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD,
                h < 260 ? Font.SIZE_MEDIUM : Font.SIZE_LARGE));
        g.drawString("J2ME CHESS", w / 2, Math.max(8, h / 8),
                Graphics.TOP | Graphics.HCENTER);
        String[] items = {"Play vs computer", "Two players", "Bluetooth host", "Settings", "Exit"};
        int y = h / 2 - (h < 260 ? 22 : 30);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM));
        int i;
        for (i = 0; i < items.length; i++) {
            if (i == menuIndex) {
                g.setColor(GOLD);
                g.fillRoundRect(w / 2 - 75, y - 3, 150, 25, 7, 7);
                g.setColor(BACKGROUND);
            } else g.setColor(WHITE);
            g.drawString(items[i], w / 2, y, Graphics.TOP | Graphics.HCENTER);
            y += h < 260 ? 31 : 38;
        }
        g.setColor(0xA8B0BC);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        g.drawString("QWERTY + T9 keypad", w / 2, h - 22,
                Graphics.BOTTOM | Graphics.HCENTER);
        g.drawString("5 / ENTER: select   0: back", w / 2, h - 5,
                Graphics.BOTTOM | Graphics.HCENTER);
    }

    private void drawSettings(Graphics g, int w, int h) {
        g.setColor(GOLD);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
        g.drawString("SETTINGS", w / 2, 8, Graphics.TOP | Graphics.HCENTER);
        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM));
        g.drawString("Board theme: " + themeName(),
                10, h / 3, Graphics.TOP);
        g.drawString("Keypad: " + (t9Mode ? "T9" : "Auto / QWERTY"),
                10, h / 3 + 30, Graphics.TOP);
        g.drawString("AI level: " + aiLevel + " / 5", 10, h / 3 + 60, Graphics.TOP);
        g.setColor(0xA8B0BC);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        g.drawString("LEFT/RIGHT or 4/6: change", 10, h - 38, Graphics.TOP);
        g.drawString("UP/DOWN: choose setting", 10, h - 54, Graphics.TOP);
        g.drawString("0 / BACK: return", 10, h - 20, Graphics.TOP);
    }


    private String themeName() {
        String[] names = {"Dark", "Classic", "Green", "Blue", "Purple", "Mono"};
        return names[themeIndex];
    }

    private int lightSquare() {
        int[] colors = {0xD8DDE5, 0xF0DDB4, 0xEEEDD5, 0xDDEAF4, 0xE7DDF1, 0xE0E0E0};
        return colors[themeIndex];
    }

    private int darkSquare() {
        int[] colors = {0x536477, 0x986B45, 0x769656, 0x527FA3, 0x78628F, 0x606060};
        return colors[themeIndex];
    }

    private void drawGame(Graphics g, int w, int h) {
        boolean landscape = w > h;
        int boardSize;
        int x0, y0, cell;
        if (landscape) {
            boardSize = Math.min(h - 34, w - 112);
            if (boardSize > h - 30) boardSize = h - 30;
            x0 = 4;
            y0 = (h - boardSize) / 2;
        } else {
            boardSize = Math.min(w - 8, h - 58);
            x0 = (w - boardSize) / 2;
            y0 = Math.max(18, (h - boardSize - 30) / 2);
        }
        if (boardSize < 80) boardSize = Math.max(64, Math.min(w - 4, h - 4));
        cell = boardSize / 8;
        boardSize = cell * 8;
        int r, f, sq;
        for (r = 0; r < 8; r++) {
            for (f = 0; f < 8; f++) {
                sq = r * 8 + f;
                int x = x0 + f * cell;
                int y = y0 + (7 - r) * cell;
                boolean light = ((f + r) & 1) == 0;
                g.setColor(light ? lightSquare() : darkSquare());
                g.fillRect(x, y, cell, cell);

                if (sq == selected || sq == origin) {
                    g.setColor(GOLD);
                    g.fillRect(x, y, cell, cell);
                    g.setColor(light ? 0xD8DDE5 : 0x536477);
                    g.drawRect(x + 1, y + 1, cell - 3, cell - 3);
                }

                if (containsTarget(sq)) {
                    if (engine.board[sq] == 0) {
                        int d = Math.max(4, cell / 5);
                        g.setColor(DOT);
                        g.fillArc(x + (cell - d) / 2, y + (cell - d) / 2,
                                d, d, 0, 360);
                    } else {
                        g.setColor(0xD34B43);
                        g.drawArc(x + 2, y + 2, cell - 5, cell - 5, 0, 360);
                        g.drawArc(x + 4, y + 4, cell - 9, cell - 9, 0, 360);
                    }
                }

                if (!(animating && sq == animTo)) {
                    drawPiece(g, engine.board[sq], x, y, cell);
                }
            }
        }

        if (animating) drawMovingPiece(g, x0, y0, cell);

        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
        if (landscape) {
            int infoX = x0 + boardSize + 7;
            g.drawString(message, infoX, Math.max(5, y0 + 8), Graphics.TOP);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(engine.turn == 1 ? "WHITE" : "BLACK",
                    infoX, y0 + 30, Graphics.TOP);
            g.drawString("5: move", infoX, y0 + 58, Graphics.TOP);
            g.drawString("0: menu", infoX, y0 + 74, Graphics.TOP);
            g.drawString("*: theme", infoX, y0 + 90, Graphics.TOP);
            g.drawString("2/4/6/8 move", infoX, y0 + 108, Graphics.TOP);
            g.drawString("7: undo  9: hint", infoX, y0 + 126, Graphics.TOP);
            g.drawString("1: save  3: load", infoX, y0 + 142, Graphics.TOP);
            if (lastMove.length() > 0) g.drawString(lastMove, infoX, y0 + 144, Graphics.TOP);
            g.drawString("W " + clock.display(1), infoX, y0 + 162, Graphics.TOP);
            g.drawString("B " + clock.display(-1), infoX, y0 + 178, Graphics.TOP);
            if (aiThinking) g.drawString("AI thinking...", infoX, y0 + 162, Graphics.TOP);
        } else {
            g.drawString(message, w / 2, 2, Graphics.TOP | Graphics.HCENTER);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString("7: undo 9: hint 1: save 3: load", w / 2, h - 17,
                    Graphics.BOTTOM | Graphics.HCENTER);
            g.drawString(engine.turn == 1 ? "WHITE TO MOVE" : "BLACK TO MOVE",
                    w / 2, h - 2, Graphics.BOTTOM | Graphics.HCENTER);
        }
    }

    private void drawMovingPiece(Graphics g, int x0, int y0, int cell) {
        int fromX = x0 + (animFrom & 7) * cell;
        int fromY = y0 + (7 - (animFrom >> 3)) * cell;
        int toX = x0 + (animTo & 7) * cell;
        int toY = y0 + (7 - (animTo >> 3)) * cell;
        int x = fromX + (toX - fromX) * animFrame / 6;
        int y = fromY + (toY - fromY) * animFrame / 6;
        drawPiece(g, animPiece, x, y, cell);
    }

    /* Compact vector piece artwork: crisp at small Nokia resolutions. */
    private void drawPiece(Graphics g, int piece, int x, int y, int cell) {
        if (piece == 0) return;
        boolean white = piece > 0;
        int type = ChessEngine.abs(piece);
        int fill = white ? 0xF7F1E4 : 0x252A34;
        int edge = white ? 0x343943 : 0xE5DCCB;
        int cx = x + cell / 2;
        int baseY = y + cell - Math.max(3, cell / 9);
        int unit = Math.max(2, cell / 12);
        g.setColor(edge);
        g.fillRoundRect(x + cell / 4, baseY - unit * 2, cell / 2, unit * 2, unit, unit);
        g.fillRoundRect(x + cell / 3, baseY - unit * 3, cell / 3, unit, unit, unit);
        g.setColor(fill);

        if (type == ChessEngine.PAWN) {
            g.fillArc(cx - unit * 2, y + cell / 5, unit * 4, unit * 4, 0, 360);
            g.fillTriangle(cx - unit * 2, y + cell / 2,
                    cx + unit * 2, y + cell / 2, cx, baseY - unit * 2);
        } else if (type == ChessEngine.KNIGHT) {
            g.fillTriangle(cx - unit * 3, baseY - unit * 2,
                    cx + unit * 3, baseY - unit * 2, cx + unit * 2, y + unit * 2);
            g.fillTriangle(cx - unit * 3, baseY - unit * 2,
                    cx + unit * 2, y + unit * 2, cx - unit * 2, y + unit * 3);
            g.fillArc(cx - unit * 2, y + unit, unit * 4, unit * 4, 0, 360);
            g.setColor(edge);
            g.fillArc(cx + unit / 2, y + unit * 2, unit, unit, 0, 360);
        } else if (type == ChessEngine.BISHOP) {
            g.fillArc(cx - unit * 2, y + unit, unit * 4, unit * 4, 0, 360);
            g.fillTriangle(cx - unit * 2, y + cell / 2,
                    cx + unit * 2, y + cell / 2, cx, y + unit * 2);
            g.setColor(edge);
            g.drawLine(cx, y + unit * 2, cx, y + cell / 2);
        } else if (type == ChessEngine.ROOK) {
            g.fillRect(cx - unit * 2, y + cell / 3, unit * 4, baseY - y - cell / 3);
            g.fillRect(cx - unit * 3, y + cell / 4, unit * 2, unit * 2);
            g.fillRect(cx - unit, y + cell / 4, unit * 2, unit * 2);
            g.fillRect(cx + unit, y + cell / 4, unit * 2, unit * 2);
        } else if (type == ChessEngine.QUEEN) {
            g.fillTriangle(cx - unit * 3, baseY - unit * 2,
                    cx + unit * 3, baseY - unit * 2, cx, y + cell / 3);
            g.fillArc(cx - unit * 2, y + cell / 4, unit * 4, unit * 3, 0, 360);
            g.fillArc(cx - unit * 3, y + cell / 6, unit * 2, unit * 2, 0, 360);
            g.fillArc(cx - unit, y + unit, unit * 2, unit * 2, 0, 360);
            g.fillArc(cx + unit, y + cell / 6, unit * 2, unit * 2, 0, 360);
        } else {
            g.fillRect(cx - unit, y + cell / 4, unit * 2, baseY - y - cell / 4);
            g.fillRect(cx - unit * 3, y + cell / 3, unit * 6, unit * 2);
            g.fillRect(cx - unit * 2, y + cell / 5, unit * 4, unit * 2);
            g.fillRect(cx - unit / 2, y + unit, unit, cell / 3);
            g.fillRect(cx - unit * 2, y + cell / 4 + unit, unit * 4, unit);
        }
        g.setColor(edge);
        g.drawRoundRect(x + cell / 4, baseY - unit * 2, cell / 2, unit * 2, unit, unit);
    }

    private boolean containsTarget(int square) {
        int i;
        for (i = 0; i < targets.size(); i++)
            if (((Move) targets.elementAt(i)).to == square) return true;
        return false;
    }

    protected void keyPressed(int keyCode) {
        int action = 0;
        try { action = getGameAction(keyCode); } catch (IllegalArgumentException ignored) { }
        if (screen == SCREEN_MENU) {
            if (action == UP || keyCode == KEY_NUM2) menuIndex = (menuIndex + 4) % 5;
            else if (action == DOWN || keyCode == KEY_NUM8) menuIndex = (menuIndex + 1) % 5;
            else if (isSelect(keyCode)) {
                if (menuIndex == 0) startGame(true);
                else if (menuIndex == 1) startGame(false);
                else if (menuIndex == 2) startBluetoothHost();
                else if (menuIndex == 3) { menuIndex = 0; screen = SCREEN_SETTINGS; }
                else midlet.exit();
            }
        } else if (screen == SCREEN_SETTINGS) {
            if (action == LEFT || keyCode == KEY_NUM4 || action == RIGHT || keyCode == KEY_NUM6) {
                if (menuIndex == 0) themeIndex = (themeIndex + 1) % 6;
                else if (menuIndex == 1) t9Mode = !t9Mode;
                else aiLevel = aiLevel == 5 ? 1 : aiLevel + 1;
            } else if (action == UP || keyCode == KEY_NUM2) menuIndex = Math.max(0, menuIndex - 1);
            else if (action == DOWN || keyCode == KEY_NUM8) menuIndex = Math.min(2, menuIndex + 1);
            else if (keyCode == KEY_NUM0 || keyCode == -8) { screen = SCREEN_MENU; menuIndex = 0; }
        } else if (!animating && !aiThinking && (!vsBluetooth || (btConnected && engine.turn == 1))) {
            if (keyCode == KEY_NUM0 || keyCode == -8 || action == GAME_A) {
                clock.stop(engine.turn);
                clockTicker = false;
                screen = SCREEN_MENU;
                selected = 12;
                origin = -1;
                targets.removeAllElements();
            } else if (keyCode == KEY_STAR) themeIndex = (themeIndex + 1) % 6;
            else if (keyCode == KEY_POUND) t9Mode = !t9Mode;
            else if (keyCode == KEY_NUM7 || keyCode == 'u' || keyCode == 'U') undoMove();
            else if (keyCode == KEY_NUM9 || keyCode == 'h' || keyCode == 'H') showHint();
            else if (keyCode == KEY_NUM1 || keyCode == 's' || keyCode == 'S') message = GameStore.save(engine) ? "Game saved" : "Save failed";
            else if (keyCode == KEY_NUM3 || keyCode == 'l' || keyCode == 'L') { if (GameStore.load(engine)) { origin = -1; targets.removeAllElements(); message = "Game loaded"; updateStatus(); } else message = "No saved game"; }
            else if (action == UP || keyCode == KEY_NUM2) moveCursor(0, 1);
            else if (action == DOWN || keyCode == KEY_NUM8) moveCursor(0, -1);
            else if (action == LEFT || keyCode == KEY_NUM4) moveCursor(-1, 0);
            else if (action == RIGHT || keyCode == KEY_NUM6) moveCursor(1, 0);
            else if (isSelect(keyCode)) selectSquare();
        }
        repaint();
    }

    private void startGame(boolean computer) {
        engine.reset();
        clock.reset(10);
        clock.start();
        moveHistory.removeAllElements();
        vsComputer = computer;
        vsBluetooth = false;
        btConnected = false;
        if (bluetooth != null) bluetooth.close();
        bluetooth = null;
        aiThinking = false;
        lastMove = "";
        selected = 12;
        origin = -1;
        targets.removeAllElements();
        message = "White to move";
        screen = SCREEN_GAME;
        startClockTicker();
    }


    private void startBluetoothHost() {
        startGame(false);
        vsBluetooth = true;
        btConnected = false;
        message = "Bluetooth: waiting for Android";
        bluetooth = new BluetoothLink();
        final BluetoothLink link = bluetooth;
        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    String address = link.host();
                    btConnected = true;
                    message = "Android connected " + address;
                    repaint();
                    while (screen == SCREEN_GAME && bluetooth == link) {
                        int[] move = link.receiveMove();
                        if (engine.turn != -1 || !engine.play(move[0], move[1])) {
                            message = "Rejected remote move";
                            repaint();
                            continue;
                        }
                        lastMove = squareName(move[0]) + "-" + squareName(move[1]);
                        moveHistory.addElement(lastMove);
                        clock.movePlayed(engine.turn);
                        updateStatus();
                        if (engine.status() != 0) { clock.stop(engine.turn); clockTicker = false; }
                        animate(move[0], move[1], engine.board[move[1]]);
                    }
                } catch (Exception e) {
                    btConnected = false;
                    message = "Bluetooth unavailable / disconnected";
                    repaint();
                }
            }
        });
        worker.start();
    }

    private void moveCursor(int df, int dr) {
        int f = (selected & 7) + df, r = (selected >> 3) + dr;
        if (ChessEngine.inside(f, r)) selected = r * 8 + f;
        if (origin < 0 && engine.board[selected] != 0 &&
                ChessEngine.sign(engine.board[selected]) == engine.turn) {
            origin = selected;
            targets = engine.legalMovesFrom(selected);
        }
    }

    private void selectSquare() {
        if (origin >= 0 && containsTarget(selected)) {
            int piece = engine.board[origin];
            int from = origin, to = selected;
            if (engine.play(from, to)) {
                lastMove = squareName(from) + "-" + squareName(to);
                moveHistory.addElement(lastMove);
                clock.movePlayed(engine.turn);
                origin = -1;
                targets.removeAllElements();
                updateStatus();
                if (vsBluetooth && bluetooth != null && btConnected) {
                    try { bluetooth.sendMove(from, to, ChessEngine.abs(piece) == ChessEngine.PAWN && ((to >> 3) == 0 || (to >> 3) == 7) ? ChessEngine.QUEEN : 0); }
                    catch (Exception e) { message = "Bluetooth send failed"; }
                }
                if (engine.status() != 0) { clock.stop(engine.turn); clockTicker = false; }
                animate(from, to, piece);
            }
            return;
        }
        if (engine.board[selected] != 0 &&
                ChessEngine.sign(engine.board[selected]) == engine.turn) {
            origin = selected;
            targets = engine.legalMovesFrom(origin);
        } else {
            origin = -1;
            targets.removeAllElements();
        }
    }

    private void animate(int from, int to, int piece) {
        animFrom = from;
        animTo = to;
        animPiece = piece;
        animFrame = 0;
        animating = true;
        Thread worker = new Thread(new Runnable() {
            public void run() {
                int frame;
                for (frame = 1; frame <= 6 && animating; frame++) {
                    animFrame = frame;
                    repaint();
                    try { Thread.sleep(28); } catch (InterruptedException ignored) { }
                }
                animating = false;
                repaint();
                startComputerTurn();
            }
        });
        worker.start();
    }


    private void startClockTicker() {
        clockTicker = true;
        Thread ticker = new Thread(new Runnable() {
            public void run() {
                while (clockTicker && screen == SCREEN_GAME) {
                    try { Thread.sleep(1000); } catch (InterruptedException ignored) { }
                    if (clockTicker && screen == SCREEN_GAME) {
                        clock.tick(engine.turn);
                        if (clock.expired(engine.turn)) {
                            clock.stop(engine.turn);
                            message = engine.turn == 1 ? "White ran out of time" : "Black ran out of time";
                            clockTicker = false;
                        }
                        repaint();
                    }
                }
            }
        });
        ticker.start();
    }

    private void startComputerTurn() {
        if (!vsComputer || engine.turn != -1 || aiThinking || screen != SCREEN_GAME) return;
        if (engine.status() != 0) return;
        aiThinking = true;
        Thread worker = new Thread(new Runnable() {
            public void run() {
                Move move = ai.choose(engine.copy(), aiLevel);
                if (move != null && screen == SCREEN_GAME) {
                    int piece = engine.board[move.from];
                    lastMove = squareName(move.from) + "-" + squareName(move.to);
                    engine.play(move);
                    moveHistory.addElement(lastMove);
                    clock.movePlayed(engine.turn);
                    updateStatus();
                    if (engine.status() != 0) { clock.stop(engine.turn); clockTicker = false; }
                    aiThinking = false;
                    animate(move.from, move.to, piece);
                } else {
                    aiThinking = false;
                    repaint();
                }
            }
        });
        worker.start();
    }

    private void undoMove() {
        if (engine.undo()) {
            if (vsComputer && engine.turn == -1) engine.undo();
            origin = -1;
            targets.removeAllElements();
            if (moveHistory.size() > 0) moveHistory.removeElementAt(moveHistory.size() - 1);
            if (vsComputer && engine.turn == 1 && moveHistory.size() > 0) moveHistory.removeElementAt(moveHistory.size() - 1);
            lastMove = moveHistory.size() > 0 ? (String) moveHistory.lastElement() : "";
            aiThinking = false;
            clock.movePlayed(engine.turn);
            updateStatus();
        }
    }

    private void showHint() {
        Move hint = ai.choose(engine.copy(), 1);
        if (hint != null) message = "Hint: " + squareName(hint.from) + "-" + squareName(hint.to);
    }

    private String squareName(int square) {
        String files = "abcdefgh";
        return files.substring(square & 7, (square & 7) + 1) + (1 + (square >> 3));
    }

    private void updateStatus() {
        int status = engine.status();
        if (status == 2) message = engine.turn == 1 ?
                "Checkmate - Black wins" : "Checkmate - White wins";
        else if (status == 1) message = "Draw - stalemate";
        else if (engine.inCheck(engine.turn)) message = engine.turn == 1 ?
                "White in check" : "Black in check";
        else message = engine.turn == 1 ? "White to move" : "Black to move";
    }

    private boolean isSelect(int keyCode) {
        if (keyCode == KEY_NUM5 || keyCode == 10 || keyCode == 13) return true;
        try { return getGameAction(keyCode) == FIRE; }
        catch (IllegalArgumentException ignored) { return false; }
    }
}

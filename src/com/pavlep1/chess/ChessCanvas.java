package com.pavlep1.chess;

import java.util.Vector;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.AlertType;
import javax.microedition.lcdui.Display;

/**
 * Responsive MIDP chess screen. Uses vector-drawn pieces so no external
 * image files or Unicode chess glyph support are required.
 */
final class ChessCanvas extends Canvas {
    private static final int SCREEN_MENU = 0;
    private static final int SCREEN_GAME = 1;
    private static final int SCREEN_SETTINGS = 2;
    private static final int SCREEN_STATS = 3;
    private static final int SCREEN_TUTORIAL = 4;
    private static final int SCREEN_HISTORY = 5;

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
    private int btLocalSide = 1;
    private BluetoothLink bluetooth;
    private boolean aiThinking;
    private int aiLevel = 2;
    private boolean serbian;
    private boolean boardFlipped;
    private boolean soundOn = true;
    private int clockMinutes = 10;
    private int profileIndex;
    private boolean resultRecorded;
    private final ChessAI ai = new ChessAI();
    private String lastMove = "";
    private final ChessClock clock = new ChessClock(10);
    private final Vector moveHistory = new Vector();
    private boolean clockTicker;
    private int clockTickerGeneration;

    private int animFrom = -1;
    private int animTo = -1;
    private int animPiece;
    private int animFrame;
    private boolean animating;
    private int lastFrom = -1;
    private int lastTo = -1;

    ChessCanvas(ChessMIDlet midlet) {
        this.midlet = midlet;
        setFullScreenMode(true);
        PieceArt.loadAsync(new Runnable() {
            public void run() { repaint(); }
        });
    }

    protected void showNotify() {
        // Refresh the complete canvas when Series 60 wakes from screen timeout.
        repaint();
    }

    protected void sizeChanged(int w, int h) {
        repaint();
    }

    void stop() {
        animating = false;
        clockTicker = false;
        clockTickerGeneration++;
        clock.stop(engine.turn);
        if (bluetooth != null) bluetooth.close();
        btConnected = false;
    }

    protected void paint(Graphics g) {
        int w = getWidth(), h = getHeight();

        // The one-second clock refresh is restricted to its own small strip.
        // Do not redraw the 64 squares and all pieces just to change the clock.
        g.setClip(0, 0, w, h);

        drawBackdrop(g, w, h);
        if (screen == SCREEN_MENU) drawMenu(g, w, h);
        else if (screen == SCREEN_SETTINGS) drawSettings(g, w, h);
        else if (screen == SCREEN_STATS) drawStats(g, w, h);
        else if (screen == SCREEN_TUTORIAL) drawTutorial(g, w, h);
        else if (screen == SCREEN_HISTORY) drawHistory(g, w, h);
        else drawGame(g, w, h);
    }

    private boolean isClockOnlyClip(Graphics g, int w, int h) {
        int stripY = w > h ? h - 18 : 14;
        int stripH = 18;
        int cx = g.getClipX(), cy = g.getClipY();
        int cr = cx + g.getClipWidth(), cb = cy + g.getClipHeight();
        return cy >= stripY && cb <= stripY + stripH;
    }

    private void drawClockOnly(Graphics g, int w, int h) {
        int stripY = w > h ? h - 18 : 14;
        g.setColor(BACKGROUND);
        g.fillRect(0, stripY, w, 18);
        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        if (w > h) {
            g.drawString(vsBluetooth && btLocalSide != 1 ? "CLOCK ON HOST" : "W " + clock.display(1) + "   B " + clock.display(-1),
                    w / 2, h - 2, Graphics.BOTTOM | Graphics.HCENTER);
        } else {
            g.drawString(vsBluetooth && btLocalSide != 1 ? "CLOCK ON HOST" : "W " + clock.display(1) + "   B " + clock.display(-1),
                    w / 2, 16, Graphics.TOP | Graphics.HCENTER);
        }
    }

    private void drawBackdrop(Graphics g, int w, int h) {
        g.setColor(BACKGROUND);
        g.fillRect(0, 0, w, h);
        g.setColor(0x303B49);
        g.drawLine(0, 0, w - 1, 0);
        g.setColor(0x090C11);
        g.drawLine(0, h - 1, w - 1, h - 1);
    }

    private void drawMenu(Graphics g, int w, int h) {
        g.setColor(GOLD);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD,
                h < 260 ? Font.SIZE_MEDIUM : Font.SIZE_LARGE));
        g.drawString("J2ME CHESS", w / 2, Math.max(8, h / 8),
                Graphics.TOP | Graphics.HCENTER);
        String[] items = {tr("Play vs computer", "Protiv kompjutera"), tr("Two players", "Dva igraca"), tr("Bluetooth host", "Bluetooth host"), tr("Bluetooth join", "Bluetooth pridruzi se"), tr("Tutorial", "Uputstvo"), tr("Statistics", "Statistika"), tr("Settings", "Podesavanja"), tr("Exit", "Izlaz")};
        int rowGap = h < 260 ? 20 : 28;
        int y = h < 260 ? 49 : 66;
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN,
                h < 260 ? Font.SIZE_SMALL : Font.SIZE_MEDIUM));
        g.setColor(0x090D13);
        g.fillRoundRect(w / 2 - 88, y - 7, 176, rowGap * items.length + 9, 12, 12);
        g.setColor(0x3D4A5B);
        g.drawRoundRect(w / 2 - 88, y - 7, 176, rowGap * items.length + 9, 12, 12);
        int i;
        for (i = 0; i < items.length; i++) {
            if (i == menuIndex) {
                g.setColor(0x05080D);
                g.fillRoundRect(w / 2 - 77, y - 1, 154, rowGap - 1, 7, 7);
                g.setColor(GOLD);
                g.fillRoundRect(w / 2 - 78, y - 3, 156, rowGap - 2, 7, 7);
                g.setColor(0x171B22);
            } else g.setColor(WHITE);
            g.drawString(items[i], w / 2, y, Graphics.TOP | Graphics.HCENTER);
            y += rowGap;
        }
        g.setColor(0xA8B0BC);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        g.drawString("QWERTY + T9 keypad", w / 2, h - 22,
                Graphics.BOTTOM | Graphics.HCENTER);
        g.drawString("5 / ENTER: select   0: back", w / 2, h - 5,
                Graphics.BOTTOM | Graphics.HCENTER);
    }

    private void drawSettings(Graphics g, int w, int h) {
        String[] labels = {
            tr("Theme", "Tema") + ": " + themeName(),
            tr("Keypad", "Tastatura") + ": " + (t9Mode ? "T9" : "QWERTY"),
            tr("AI level", "Nivo AI") + ": " + aiLevel + "/5",
            tr("Language", "Jezik") + ": " + (serbian ? "Srpski" : "English"),
            tr("Board flip", "Okreni tablu") + ": " + (boardFlipped ? tr("Yes", "Da") : tr("No", "Ne")),
            tr("Sound", "Zvuk") + ": " + (soundOn ? tr("On", "Ukljucen") : tr("Off", "Iskljucen")),
            tr("Clock", "Sat") + ": " + clockMinutes + " min",
            tr("Profile", "Profil") + ": " + profileName()
        };
        g.setColor(GOLD);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
        g.drawString(tr("SETTINGS", "PODESAVANJA"), w / 2, 5, Graphics.TOP | Graphics.HCENTER);
        int gap = Math.max(19, (h - 66) / labels.length);
        int y = 27;
        int i;
        for (i = 0; i < labels.length; i++) {
            if (i == menuIndex) {
                g.setColor(GOLD);
                g.fillRoundRect(5, y - 1, w - 10, gap - 1, 5, 5);
                g.setColor(BACKGROUND);
            } else g.setColor(WHITE);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(labels[i], 10, y, Graphics.TOP);
            y += gap;
        }
        g.setColor(0xA8B0BC);
        g.drawString(tr("4/6 change  2/8 select", "4/6 menjaj  2/8 izbor"), 8, h - 31, Graphics.TOP);
        g.drawString(tr("0 / BACK: return", "0 / NAZAD: povratak"), 8, h - 15, Graphics.TOP);
    }


    private void drawHistory(Graphics g, int w, int h) {
        g.setColor(GOLD);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
        g.drawString(tr("MOVE HISTORY", "ISTORIJA POTEZA"), w / 2, 8, Graphics.TOP | Graphics.HCENTER);
        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        int start = Math.max(0, moveHistory.size() - 12);
        int i, y = 35;
        for (i = start; i < moveHistory.size(); i++) {
            g.drawString((i + 1) + ". " + (String) moveHistory.elementAt(i), 14, y, Graphics.TOP);
            y += 15;
        }
        if (moveHistory.size() == 0) g.drawString(tr("No moves yet", "Jos nema poteza"), w / 2, h / 2, Graphics.TOP | Graphics.HCENTER);
        g.setColor(0xA8B0BC);
        g.drawString(tr("0 / BACK: return", "0 / NAZAD: povratak"), w / 2, h - 8, Graphics.BOTTOM | Graphics.HCENTER);
    }

    private void drawStats(Graphics g, int w, int h) {
        int[] values = GameStats.read(profileIndex);
        g.setColor(GOLD);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
        g.drawString(tr("STATISTICS", "STATISTIKA"), w / 2, 12, Graphics.TOP | Graphics.HCENTER);
        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM));
        g.drawString(tr("Profile: ", "Profil: ") + profileName(), 12, h / 3 - 20, Graphics.TOP);
        g.drawString(tr("Games: ", "Partije: ") + values[0], 12, h / 3 + 10, Graphics.TOP);
        g.drawString(tr("White wins: ", "Bele pobede: ") + values[1], 12, h / 3 + 40, Graphics.TOP);
        g.drawString(tr("Black wins: ", "Crne pobede: ") + values[2], 12, h / 3 + 70, Graphics.TOP);
        g.drawString(tr("Draws: ", "Nereseno: ") + values[3], 12, h / 3 + 100, Graphics.TOP);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        g.drawString(tr("0 / BACK: return", "0 / NAZAD: povratak"), w / 2, h - 8, Graphics.BOTTOM | Graphics.HCENTER);
    }

    private void drawTutorial(Graphics g, int w, int h) {
        String[] titles = {tr("HOW TO PLAY", "KAKO SE IGRA"), tr("MOVEMENT", "KRETANJE"), tr("SPECIAL MOVES", "POSEBNI POTEZI"), tr("KEYS", "KONTROLE")};
        String[][] pages = {
            {tr("Capture the enemy king by", "Cilj je matirati protivnickog"), tr("checkmating it. White moves", "kralja. Beli igra prvi, zatim"), tr("first, then players alternate.", "se igraci smenjuju.")},
            {tr("Select a piece with 5/ENTER.", "Izaberi figuru tasterom 5/ENTER."), tr("Green dots show legal empty", "Zelene tacke su slobodna"), tr("squares; red rings show captures.", "polja, crveni krugovi su uzimanja.")},
            {tr("Castling protects the king.", "Rokada stiti kralja."), tr("Pawns can capture en passant.", "Pesaci mogu uzeti en passant."), tr("A pawn promotes to a queen.", "Pesak se pretvara u damu.")},
            {tr("2/4/6/8 move the cursor.", "2/4/6/8 pomeraju kursor."), tr("7 undo, 9 hint, 1 save, 3 load.", "7 vrati, 9 savet, 1 snimi, 3 ucitaj."), tr("* changes theme; 0 opens menu.", "* menja temu; 0 otvara meni.")}
        };
        g.setColor(GOLD);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM));
        g.drawString(titles[menuIndex], w / 2, 12, Graphics.TOP | Graphics.HCENTER);
        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        int y = h / 3;
        int i;
        for (i = 0; i < pages[menuIndex].length; i++) {
            g.drawString(pages[menuIndex][i], w / 2, y, Graphics.TOP | Graphics.HCENTER);
            y += 22;
        }
        g.setColor(0xA8B0BC);
        g.drawString("2/8: page   0: back", w / 2, h - 8, Graphics.BOTTOM | Graphics.HCENTER);
    }

    private String profileName() {
        String[] names = {"Guest", "Player 2", "Player 3"};
        return names[profileIndex];
    }

    private String tr(String english, String serbianText) {
        return serbian ? serbianText : english;
    }


    private String themeName() {
        String[] names = {"Dark", "Classic", "Green", "Blue", "Purple", "Mono"};
        return names[themeIndex];
    }

    private int lightSquare() {
        int[] colors = {0xD9E1EC, 0xE7C99B, 0xE7E6C9, 0xD2E4F1, 0xE1D5EF, 0xE0E0E0};
        return colors[themeIndex];
    }

    private int darkSquare() {
        int[] colors = {0x40556C, 0x875735, 0x66834D, 0x477698, 0x70578A, 0x555555};
        return colors[themeIndex];
    }

    private void drawGame(Graphics g, int w, int h) {
        boolean landscape = w > h;
        int boardSize;
        int x0, y0, cell;
        if (landscape) {
            // E72 is 320x240: use almost the full short edge for a legible board.
            boardSize = Math.min(h - 32, w - 16);
            x0 = (w - boardSize) / 2;
            y0 = 20;
        } else {
            boardSize = Math.min(w - 8, h - 58);
            x0 = (w - boardSize) / 2;
            y0 = Math.max(18, (h - boardSize - 30) / 2);
        }
        if (boardSize < 80) boardSize = Math.max(64, Math.min(w - 4, h - 4));
        cell = boardSize / 8;
        boardSize = cell * 8;
        drawBoardFrame(g, x0, y0, boardSize);
        int r, f, sq;
        for (r = 0; r < 8; r++) {
            for (f = 0; f < 8; f++) {
                sq = r * 8 + f;
                int displayF = boardFlipped ? 7 - f : f;
                int displayR = boardFlipped ? 7 - r : r;
                int x = x0 + displayF * cell;
                int y = y0 + (7 - displayR) * cell;
                boolean light = ((f + r) & 1) == 0;
                drawBoardSquare(g, x, y, cell, light);

                if (sq == lastFrom || sq == lastTo) {
                    g.setColor(0xD9B66D);
                    g.drawRect(x + 1, y + 1, cell - 3, cell - 3);
                }
                if (sq == selected || sq == origin) {
                    g.setColor(0xFFF0B5);
                    g.drawRect(x, y, cell - 1, cell - 1);
                    g.setColor(GOLD);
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
                    drawPiece(g, engine.board[sq], x, y, cell, sq == selected && origin >= 0 ? 2 : 0);
                }
            }
        }

        if (animating) {
            drawMovingPiece(g, x0, y0, cell);
            drawMoveRipple(g, x0, y0, cell);
        }
        drawCheckMarker(g, x0, y0, cell);

        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
        if (landscape) {
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(message, w / 2, 2, Graphics.TOP | Graphics.HCENTER);
            g.drawString(vsBluetooth && btLocalSide != 1 ? "CLOCK ON HOST" : "W " + clock.display(1) + "   B " + clock.display(-1),
                    w / 2, h - 2, Graphics.BOTTOM | Graphics.HCENTER);
        } else {
            g.drawString(message, w / 2, 2, Graphics.TOP | Graphics.HCENTER);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(vsBluetooth && btLocalSide != 1 ? "CLOCK ON HOST" : "W " + clock.display(1) + "   B " + clock.display(-1), w / 2, 16, Graphics.TOP | Graphics.HCENTER);
            g.drawString("7: undo 9: hint 1: save 3: load V: history", w / 2, h - 17,
                    Graphics.BOTTOM | Graphics.HCENTER);
            g.drawString(engine.turn == 1 ? "WHITE TO MOVE" : "BLACK TO MOVE",
                    w / 2, h - 2, Graphics.BOTTOM | Graphics.HCENTER);
        }
    }

    private void drawBoardFrame(Graphics g, int x, int y, int size) {
        g.setColor(0x171B22);
        g.fillRect(x - 2, y - 2, size + 4, size + 4);
        g.setColor(themeIndex == 1 ? 0xB8864B : 0x75869A);
        g.drawRect(x - 1, y - 1, size + 1, size + 1);
    }

    private void drawBoardSquare(Graphics g, int x, int y, int cell, boolean light) {
        g.setColor(light ? lightSquare() : darkSquare());
        g.fillRect(x, y, cell, cell);
    }

    private void drawPiece(Graphics g, int piece, int x, int y, int cell) {
        drawPiece(g, piece, x, y, cell, 0);
    }

    private void drawPiece(Graphics g, int piece, int x, int y, int cell, int lift) {
        PieceArt.draw(g, piece, x, y, cell, lift);
    }

    private void drawMovingPiece(Graphics g, int x0, int y0, int cell) {
        int fromFile = animFrom & 7, fromRank = animFrom >> 3;
        int toFile = animTo & 7, toRank = animTo >> 3;
        if (boardFlipped) {
            fromFile = 7 - fromFile; fromRank = 7 - fromRank;
            toFile = 7 - toFile; toRank = 7 - toRank;
        }
        int fromX = x0 + fromFile * cell;
        int fromY = y0 + (7 - fromRank) * cell;
        int toX = x0 + toFile * cell;
        int toY = y0 + (7 - toRank) * cell;
        int progress = animFrame * 100 / 12;
        int eased = 100 - ((100 - progress) * (100 - progress) / 100);
        int lift = (16 * progress * (100 - progress)) / 10000;
        int x = fromX + ((toX - fromX) * eased / 100);
        int y = fromY + ((toY - fromY) * eased / 100) - lift;
        drawPiece(g, animPiece, x, y, cell);
    }

    private void drawMoveRipple(Graphics g, int x0, int y0, int cell) {
        // Disabled on low-power Java ME hardware.
    }

    private void drawCheckMarker(Graphics g, int x0, int y0, int cell) {
        if (!engine.inCheck(engine.turn)) return;
        int i;
        for (i = 0; i < 64; i++) {
            if (engine.board[i] == engine.turn * ChessEngine.KING) {
                int file = i & 7, rank = i >> 3;
                if (boardFlipped) { file = 7 - file; rank = 7 - rank; }
                int x = x0 + file * cell, y = y0 + (7 - rank) * cell;
                g.setColor(0xE34C4C);
                g.drawRect(x + 1, y + 1, cell - 3, cell - 3);
                g.drawRect(x + 2, y + 2, cell - 5, cell - 5);
                return;
            }
        }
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
            if (action == UP || keyCode == KEY_NUM2) menuIndex = (menuIndex + 7) % 8;
            else if (action == DOWN || keyCode == KEY_NUM8) menuIndex = (menuIndex + 1) % 8;
            else if (isSelect(keyCode)) {
                if (menuIndex == 0) startGame(true);
                else if (menuIndex == 1) startGame(false);
                else if (menuIndex == 2) startBluetoothHost();
                else if (menuIndex == 3) startBluetoothJoin();
                else if (menuIndex == 4) { menuIndex = 0; screen = SCREEN_TUTORIAL; }
                else if (menuIndex == 5) screen = SCREEN_STATS;
                else if (menuIndex == 6) { menuIndex = 0; screen = SCREEN_SETTINGS; }
                else midlet.exit();
            }
        } else if (screen == SCREEN_SETTINGS) {
            if (action == LEFT || keyCode == KEY_NUM4 || action == RIGHT || keyCode == KEY_NUM6) {
                if (menuIndex == 0) themeIndex = (themeIndex + 1) % 6;
                else if (menuIndex == 1) t9Mode = !t9Mode;
                else if (menuIndex == 2) aiLevel = aiLevel == 5 ? 1 : aiLevel + 1;
                else if (menuIndex == 3) serbian = !serbian;
                else if (menuIndex == 4) boardFlipped = !boardFlipped;
                else if (menuIndex == 5) soundOn = !soundOn;
                else if (menuIndex == 6) clockMinutes = clockMinutes == 5 ? 10 : (clockMinutes == 10 ? 15 : 5);
                else profileIndex = (profileIndex + 1) % 3;
            } else if (action == UP || keyCode == KEY_NUM2) menuIndex = Math.max(0, menuIndex - 1);
            else if (action == DOWN || keyCode == KEY_NUM8) menuIndex = Math.min(7, menuIndex + 1);
            else if (keyCode == KEY_NUM0 || keyCode == -8) { screen = SCREEN_MENU; menuIndex = 0; }
        } else if (screen == SCREEN_HISTORY) {
            if (keyCode == KEY_NUM0 || keyCode == -8 || isSelect(keyCode)) screen = SCREEN_GAME;
        } else if (screen == SCREEN_STATS) {
            if (keyCode == KEY_NUM0 || keyCode == -8 || isSelect(keyCode)) screen = SCREEN_MENU;
        } else if (screen == SCREEN_TUTORIAL) {
            if (action == UP || keyCode == KEY_NUM2) menuIndex = (menuIndex + 3) % 4;
            else if (action == DOWN || keyCode == KEY_NUM8) menuIndex = (menuIndex + 1) % 4;
            else if (keyCode == KEY_NUM0 || keyCode == -8 || isSelect(keyCode)) { screen = SCREEN_MENU; menuIndex = 0; }
        } else if (!animating && !aiThinking) {
            if (keyCode == KEY_NUM0 || keyCode == -8 || action == GAME_A) {
                clock.stop(engine.turn);
                clockTicker = false;
                screen = SCREEN_MENU;
                selected = 12;
                origin = -1;
                targets.removeAllElements();
            } else if (keyCode == 'v' || keyCode == 'V') screen = SCREEN_HISTORY;
            else if (resultRecorded || (vsBluetooth && (!btConnected || engine.turn != btLocalSide))) { }
            else if (keyCode == KEY_STAR) themeIndex = (themeIndex + 1) % 6;
            else if (keyCode == KEY_POUND) t9Mode = !t9Mode;
            else if (keyCode == KEY_NUM7 || keyCode == 'u' || keyCode == 'U') undoMove();
            else if (keyCode == KEY_NUM9 || keyCode == 'h' || keyCode == 'H') showHint();
            else if (keyCode == KEY_NUM1 || keyCode == 's' || keyCode == 'S') message = GameStore.save(engine) ? "Game saved" : "Save failed";
            else if (keyCode == KEY_NUM3 || keyCode == 'l' || keyCode == 'L') { if (GameStore.load(engine)) { origin = -1; targets.removeAllElements(); resultRecorded = false; message = "Game loaded"; updateStatus(); } else message = "No saved game"; }
            else if (action == UP || keyCode == KEY_NUM2) moveCursor(0, 1);
            else if (action == DOWN || keyCode == KEY_NUM8) moveCursor(0, -1);
            else if (action == LEFT || keyCode == KEY_NUM4) moveCursor(-1, 0);
            else if (action == RIGHT || keyCode == KEY_NUM6) moveCursor(1, 0);
            else if (isSelect(keyCode)) selectSquare();
        }
        repaint();
        // Some Series 60 builds defer Canvas painting until another system
        // event (for example, the display waking). Flush input feedback now.
        try { serviceRepaints(); } catch (Throwable ignored) { }
    }

    private void startGame(boolean computer) {
        engine.reset();
        clock.reset(clockMinutes);
        clock.start();
        moveHistory.removeAllElements();
        vsComputer = computer;
        vsBluetooth = false;
        btLocalSide = 1;
        btConnected = false;
        if (bluetooth != null) bluetooth.close();
        bluetooth = null;
        aiThinking = false;
        resultRecorded = false;
        lastMove = "";
        lastFrom = -1;
        lastTo = -1;
        selected = 12;
        origin = -1;
        targets.removeAllElements();
        message = "White to move";
        screen = SCREEN_GAME;
        startClockTicker();
    }


    private void startBluetoothHost() {
        startGame(false);
        clock.stop(engine.turn);
        clockTicker = false;
        clockTickerGeneration++;
        vsBluetooth = true;
        btLocalSide = 1;
        btConnected = false;
        message = "Waiting for Bluetooth player";
        bluetooth = new BluetoothLink();
        final BluetoothLink link = bluetooth;
        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    String address = link.host();
                    clock.reset(clockMinutes);
                    clock.start();
                    startClockTicker();
                    btConnected = true;
                    message = "Android connected " + address;
                    repaint();
                    while (screen == SCREEN_GAME && bluetooth == link) {
                        int[] move = link.receiveMove();
                        if (resultRecorded) break;
                        if (move[0] == -2) {
                            message = move[1] == 1 ? "White wins on time" : "Black wins on time";
                            recordResult(move[1]);
                            repaint();
                            break;
                        }
                        if (move[0] == -1) continue;
                        if (engine.turn != -btLocalSide || !engine.play(move[0], move[1])) {
                            message = "Rejected remote move";
                            repaint();
                            continue;
                        }
                        lastMove = squareName(move[0]) + "-" + squareName(move[1]);
                        addHistory(lastMove);
                        if (!vsBluetooth || btLocalSide == 1) clock.movePlayed(engine.turn);
                        playMoveSound();
                        updateStatus();
                        if (engine.status() != 0) { clock.stop(engine.turn); clockTicker = false; }
                        animate(move[0], move[1], engine.board[move[1]]);
                    }
                } catch (Exception e) {
                    if (screen == SCREEN_GAME && bluetooth == link) {
                        btConnected = false;
                        message = "Bluetooth unavailable / disconnected";
                        repaint();
                    }
                }
            }
        });
        worker.start();
    }


    private void startBluetoothJoin() {
        startGame(false);
        clock.stop(engine.turn);
        clockTicker = false;
        clockTickerGeneration++;
        vsBluetooth = true;
        btLocalSide = -1;
        btConnected = false;
        message = "Searching for J2ME Chess";
        bluetooth = new BluetoothLink();
        final BluetoothLink link = bluetooth;
        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    link.discoverAndJoin();
                    btConnected = true;
                    message = "Connected - play Black";
                    repaint();
                    while (screen == SCREEN_GAME && bluetooth == link) {
                        int[] move = link.receiveMove();
                        if (resultRecorded) break;
                        if (move[0] == -2) {
                            message = move[1] == 1 ? "White wins on time" : "Black wins on time";
                            recordResult(move[1]);
                            repaint();
                            break;
                        }
                        if (move[0] == -1) continue;
                        if (engine.turn != -btLocalSide || !engine.play(move[0], move[1])) {
                            message = "Rejected remote move";
                            repaint();
                            continue;
                        }
                        lastMove = squareName(move[0]) + "-" + squareName(move[1]);
                        addHistory(lastMove);
                        if (!vsBluetooth || btLocalSide == 1) clock.movePlayed(engine.turn);
                        playMoveSound();
                        updateStatus();
                        animate(move[0], move[1], engine.board[move[1]]);
                    }
                } catch (Exception e) {
                    if (screen == SCREEN_GAME && bluetooth == link) {
                        btConnected = false;
                        message = "No Bluetooth chess host found";
                        repaint();
                    }
                }
            }
        });
        worker.start();
    }

    private void moveCursor(int df, int dr) {
        if (boardFlipped) { df = -df; dr = -dr; }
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
                if (!vsBluetooth || btLocalSide == 1) clock.movePlayed(engine.turn);
                playMoveSound();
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

    private void animate(final int from, final int to, final int piece) {
        lastFrom = from;
        lastTo = to;
        animFrom = from;
        animTo = to;
        animPiece = piece;
        animFrame = 0;
        animating = true;

        Thread animation = new Thread(new Runnable() {
            public void run() {
                int frame;
                for (frame = 0; frame <= 8 && screen == SCREEN_GAME; frame++) {
                    animFrame = frame;
                    repaint();
                    try { serviceRepaints(); } catch (Throwable ignored) { }
                    if (frame < 8) {
                        try { Thread.sleep(45); }
                        catch (InterruptedException ignored) { }
                    }
                }
                animating = false;
                repaint();
                try { serviceRepaints(); } catch (Throwable ignored) { }
                startComputerTurn();
            }
        });
        animation.start();
    }


    private void startClockTicker() {
        // Never start a second ticker for the same match.
        if (clockTicker) return;
        clockTicker = true;
        final int tickerId = ++clockTickerGeneration;
        Thread ticker = new Thread(new Runnable() {
            public void run() {
                while (clockTicker && tickerId == clockTickerGeneration
                        && screen == SCREEN_GAME) {
                    try { Thread.sleep(1000); }
                    catch (InterruptedException ignored) { }
                    if (clockTicker && tickerId == clockTickerGeneration
                            && screen == SCREEN_GAME) {
                        // In Bluetooth games the Nokia host owns both clocks.
                        // A joining device must never independently adjudicate a timeout.
                        if (!vsBluetooth || btLocalSide == 1) {
                            clock.tick(engine.turn);
                            if (clock.expired(engine.turn)) {
                                clock.stop(engine.turn);
                                message = engine.turn == 1
                                        ? tr("White ran out of time", "Beli je izgubio na vremenu")
                                        : tr("Black ran out of time", "Crni je izgubio na vremenu");
                                if (vsBluetooth && bluetooth != null && btConnected) {
                                    try { bluetooth.sendTimeout(-engine.turn); }
                                    catch (Exception ignored) { }
                                }
                                recordResult(-engine.turn);
                                clockTicker = false;
                                clockTickerGeneration++;
                                repaint();
                            } else {
                                // Only repaint the clock strip, not the chessboard.
                                repaint();
                            }
                        } else {
                            repaint();
                        }
                    }
                }
            }
        });
        ticker.start();
    }

    private void startComputerTurn() {
        if (!vsComputer || engine.turn != -1 || aiThinking || resultRecorded || screen != SCREEN_GAME) return;
        if (engine.status() != 0) return;
        aiThinking = true;
        Thread worker = new Thread(new Runnable() {
            public void run() {
                Move move = ai.choose(engine.copy(), aiLevel);
                // The search result is ready; pause briefly so the opponent
                // appears to consider the position before making its move.
                try { Thread.sleep(600); }
                catch (InterruptedException ignored) { }
                if (move != null && screen == SCREEN_GAME) {
                    int piece = engine.board[move.from];
                    lastMove = squareName(move.from) + "-" + squareName(move.to);
                    engine.play(move);
                    moveHistory.addElement(lastMove);
                    if (!vsBluetooth || btLocalSide == 1) clock.movePlayed(engine.turn);
                    playMoveSound();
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


    private void addHistory(String move) {
        moveHistory.addElement(move);
        if (moveHistory.size() > 80) moveHistory.removeElementAt(0);
    }

    private void undoMove() {
        if (resultRecorded) return;
        if (engine.undo()) {
            if (vsComputer && engine.turn == -1) engine.undo();
            origin = -1;
            targets.removeAllElements();
            if (moveHistory.size() > 0) moveHistory.removeElementAt(moveHistory.size() - 1);
            if (vsComputer && engine.turn == 1 && moveHistory.size() > 0) moveHistory.removeElementAt(moveHistory.size() - 1);
            lastMove = moveHistory.size() > 0 ? (String) moveHistory.lastElement() : "";
            aiThinking = false;
            if (!vsBluetooth || btLocalSide == 1) clock.movePlayed(engine.turn);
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
        if (status == 2) {
            message = engine.turn == 1 ? tr("Checkmate - Black wins", "Mat - Crni pobedjuje") :
                    tr("Checkmate - White wins", "Mat - Beli pobedjuje");
            recordResult(-engine.turn);
        } else if (status == 1) {
            message = tr("Draw - stalemate", "Nereseno - pat");
            recordResult(0);
        } else if (engine.inCheck(engine.turn)) message = engine.turn == 1 ?
                tr("White in check", "Beli je u sahu") : tr("Black in check", "Crni je u sahu");
        else message = engine.turn == 1 ? tr("White to move", "Beli je na potezu") : tr("Black to move", "Crni je na potezu");
    }

    private void recordResult(int winner) {
        if (!resultRecorded) {
            GameStats.record(profileIndex, winner);
            resultRecorded = true;
            clock.stop(engine.turn);
            clockTicker = false;
        }
    }

    private void playMoveSound() {
        if (soundOn) {
            try { AlertType.CONFIRMATION.playSound(Display.getDisplay(midlet)); }
            catch (Exception ignored) { }
        }
    }

    private boolean isSelect(int keyCode) {
        if (keyCode == KEY_NUM5 || keyCode == 10 || keyCode == 13) return true;
        try { return getGameAction(keyCode) == FIRE; }
        catch (IllegalArgumentException ignored) { return false; }
    }
}

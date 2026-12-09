package com.pavlep1.chess;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.game.Sprite;

/** Loads piece artwork off the Canvas paint thread for older Nokia devices. */
final class PieceArt {
    private static final Object LOCK = new Object();
    private static Image sheet;
    private static boolean loading;
    private static boolean attempted;

    private PieceArt() { }

    static void loadAsync(Runnable repaintWhenReady) {
        synchronized (LOCK) {
            if (sheet != null || loading || attempted) return;
            loading = true;
            loaderCallback = repaintWhenReady;
        }
        Thread loader = new Thread(new PieceLoader());
        loader.start();
    }

    private static Runnable loaderCallback;

    private static final class PieceLoader implements Runnable {
        public void run() {
            Image loaded = null;
            try {
                loaded = Image.createImage("/com/pavlep1/chess/pieces.png");
            } catch (Throwable ignored) {
                // Vector pieces remain available if the PNG is missing.
            }

            Runnable callback;
            synchronized (LOCK) {
                sheet = loaded;
                attempted = true;
                loading = false;
                callback = loaderCallback;
                loaderCallback = null;
            }
            if (callback != null) callback.run();
        }
    }

    static void draw(Graphics g, int piece, int x, int y, int cell, int lift) {
        if (piece == 0) return;
        int type = ChessEngine.abs(piece) - 1;
        if (type < 0 || type > 5) return;
        Image image = sheet;
        if (image != null) {
            int index = (piece > 0 ? 0 : 6) + type;
            int px = x + (cell - 24) / 2;
            int py = y + (cell - 24) / 2 - lift;
            g.setColor(0x10151B);
            g.fillArc(x + cell / 4, y + cell - 8 - lift / 2, cell / 2, 7, 0, 360);
            g.drawRegion(image, (index % 6) * 24, (index / 6) * 24,
                    24, 24, Sprite.TRANS_NONE, px, py,
                    Graphics.TOP | Graphics.LEFT);
        } else {
            drawFallback(g, piece, type, x, y - lift, cell);
        }
    }

    /** Simple silhouettes ensure the board is usable while PNG decoding runs. */
    private static void drawFallback(Graphics g, int piece, int type,
                                     int x, int y, int cell) {
        int cx = x + cell / 2;
        int base = y + cell - 4;
        boolean white = piece > 0;
        int fill = white ? 0xF4EBDD : 0x202630;
        int edge = white ? 0x655744 : 0xD5DCE5;
        int width = Math.max(8, cell - 8);
        int left = cx - width / 2;
        g.setColor(0x10151B);
        g.fillArc(x + cell / 4, y + cell - 7, cell / 2, 6, 0, 360);
        g.setColor(edge);
        g.fillRect(left, base - 4, width, 3);
        g.fillRect(left + 2, base - 7, width - 4, 3);
        g.setColor(fill);
        if (type == 0) {
            g.fillArc(cx - 3, base - 17, 6, 8, 0, 360);
        } else if (type == 1) {
            g.fillArc(cx - 5, base - 18, 10, 11, 0, 360);
            g.fillRect(cx - 4, base - 10, 8, 5);
        } else if (type == 2) {
            g.fillArc(cx - 6, base - 18, 12, 12, 0, 360);
            g.fillRect(cx - 5, base - 11, 10, 6);
        } else if (type == 3) {
            g.fillRect(cx - 5, base - 19, 10, 13);
            g.fillRect(cx - 7, base - 20, 14, 3);
            g.fillRect(cx - 7, base - 8, 14, 2);
        } else if (type == 4) {
            g.fillArc(cx - 7, base - 20, 14, 15, 0, 360);
            g.fillRect(cx - 6, base - 9, 12, 4);
        } else {
            g.fillArc(cx - 7, base - 21, 14, 15, 0, 360);
            g.fillRect(cx - 6, base - 10, 12, 5);
            g.setColor(edge);
            g.fillRect(cx - 1, base - 25, 2, 5);
            g.fillRect(cx - 4, base - 23, 8, 2);
        }
        g.setColor(edge);
        g.drawRect(left, base - 4, width, 3);
    }
}

package com.pavlep1.chess;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.game.Sprite;

/** Pre-rendered marble and onyx chess sprites, loaded once and reused. */
final class PieceArt {
    private static Image sheet;

    private PieceArt() { }

    private static Image sheet() {
        if (sheet == null) {
            try { sheet = Image.createImage("/com/pavlep1/chess/pieces.png"); }
            catch (Exception ignored) { }
        }
        return sheet;
    }

    static void draw(Graphics g, int piece, int x, int y, int cell, int lift) {
        if (piece == 0) return;
        int type = ChessEngine.abs(piece) - 1;
        if (type < 0 || type > 5) return;
        int index = (piece > 0 ? 0 : 6) + type;
        Image image = sheet();
        if (image == null) return;
        int px = x + (cell - 24) / 2;
        int py = y + (cell - 24) / 2 - lift;
        g.setColor(0x10151B);
        g.fillArc(x + cell / 4, y + cell - 8 - lift / 2,
                cell / 2, 7, 0, 360);
        g.drawRegion(image, (index % 6) * 24, (index / 6) * 24,
                24, 24, Sprite.TRANS_NONE, px, py,
                Graphics.TOP | Graphics.LEFT);
    }
}

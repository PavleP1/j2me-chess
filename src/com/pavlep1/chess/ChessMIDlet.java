package com.pavlep1.chess;

import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.Display;

public final class ChessMIDlet extends MIDlet {
    private ChessCanvas canvas;

    public void startApp() {
        if (canvas == null) {
            canvas = new ChessCanvas(this);
        }
        Display.getDisplay(this).setCurrent(canvas);
    }

    public void pauseApp() {
    }

    public void destroyApp(boolean unconditional) {
        if (canvas != null) {
            canvas.stop();
            canvas = null;
        }
    }

    void exit() {
        notifyDestroyed();
    }
}

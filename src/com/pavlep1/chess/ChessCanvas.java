package com.pavlep1.chess;

import java.util.Vector;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Font;

final class ChessCanvas extends Canvas {
    private static final int SCREEN_MENU = 0;
    private static final int SCREEN_GAME = 1;
    private static final int SCREEN_SETTINGS = 2;

    private static final int LIGHT = 0xE8D9B5;
    private static final int DARK = 0x876344;
    private static final int HIGHLIGHT = 0xD6B94E;
    private static final int BACKGROUND = 0x171B22;
    private static final int WHITE = 0xF5F0E6;
    private static final int BLACK = 0x252932;

    private final ChessMIDlet midlet;
    private final ChessEngine engine = new ChessEngine();
    private int screen = SCREEN_MENU;
    private int menuIndex;
    private int selected = -1;
    private Vector targets = new Vector();
    private boolean classicTheme;
    private boolean t9Mode;
    private String message = "White to move";

    ChessCanvas(ChessMIDlet midlet) {
        this.midlet = midlet;
        setFullScreenMode(true);
    }

    void stop() {
    }

    protected void paint(Graphics g) {
        int w=getWidth(), h=getHeight();
        g.setColor(BACKGROUND);
        g.fillRect(0,0,w,h);
        if (screen == SCREEN_MENU) drawMenu(g,w,h);
        else if (screen == SCREEN_SETTINGS) drawSettings(g,w,h);
        else drawGame(g,w,h);
    }

    private void drawMenu(Graphics g,int w,int h) {
        g.setColor(0xD8B56A);
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_LARGE));
        g.drawString("J2ME CHESS",w/2,Math.max(18,h/7),Graphics.TOP|Graphics.HCENTER);
        String[] items={"Play local game","Settings","Exit"};
        int i, y=h/2-24;
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_MEDIUM));
        for(i=0;i<items.length;i++) {
            if(i==menuIndex) {
                g.setColor(0xD8B56A);
                g.fillRoundRect(w/2-76,y-4,152,27,7,7);
                g.setColor(0x171B22);
            } else g.setColor(0xF1EEE7);
            g.drawString(items[i],w/2,y,Graphics.TOP|Graphics.HCENTER);
            y+=38;
        }
        g.setColor(0xA8B0BC);
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL));
        g.drawString("QWERTY + T9 keypad support",w/2,h-28,Graphics.BOTTOM|Graphics.HCENTER);
        g.drawString("5 / ENTER: select    0: back",w/2,h-10,Graphics.BOTTOM|Graphics.HCENTER);
    }

    private void drawSettings(Graphics g,int w,int h) {
        g.setColor(0xD8B56A);
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_LARGE));
        g.drawString("SETTINGS",w/2,18,Graphics.TOP|Graphics.HCENTER);
        g.setColor(WHITE);
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_MEDIUM));
        g.drawString("Board theme: "+(classicTheme?"Classic":"Dark"),12,70,Graphics.TOP);
        g.drawString("Keypad: "+(t9Mode?"T9":"Auto / QWERTY"),12,108,Graphics.TOP);
        g.setColor(0xA8B0BC);
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL));
        g.drawString("LEFT/RIGHT or 4/6: change",12,h-48,Graphics.TOP);
        g.drawString("0 / BACK: return",12,h-28,Graphics.TOP);
    }

    private void drawGame(Graphics g,int w,int h) {
        int boardSize=Math.min(w-12,h-58);
        if(boardSize>h-42) boardSize=h-58;
        if(boardSize<80) boardSize=Math.min(w-4,h-35);
        int cell=boardSize/8;
        int x0=(w-cell*8)/2;
        int y0=Math.max(3,(h-cell*8-27)/2);
        int r,f,sq;
        for(r=0;r<8;r++) for(f=0;f<8;f++) {
            sq=r*8+f;
            int x=x0+f*cell, y=y0+(7-r)*cell;
            boolean light=((f+r)&1)==0;
            g.setColor(light?(classicTheme?0xF0DDB4:LIGHT):(classicTheme?0x986B45:DARK));
            g.fillRect(x,y,cell,cell);
            if(sq==selected || containsTarget(sq)) {
                g.setColor(sq==selected?HIGHLIGHT:0x6C9D67);
                g.drawRect(x+1,y+1,cell-3,cell-3);
                if(containsTarget(sq) && engine.board[sq]==0) {
                    g.fillArc(x+cell/2-3,y+cell/2-3,6,6,0,360);
                }
            }
            drawPiece(g,engine.board[sq],x,y,cell);
        }
        g.setColor(0xF4F1E9);
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_SMALL));
        g.drawString(message,4,h-25,Graphics.TOP);
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL));
        g.drawString("5: select  0: menu  *: theme",4,h-11,Graphics.TOP);
        g.drawString(engine.turn==1?"WHITE":"BLACK",w-4,h-11,Graphics.TOP|Graphics.RIGHT);
    }

    private void drawPiece(Graphics g,int piece,int x,int y,int cell) {
        if(piece==0) return;
        String symbol;
        switch(ChessEngine.abs(piece)) {
            case ChessEngine.KING: symbol=piece>0?"K":"k"; break;
            case ChessEngine.QUEEN: symbol=piece>0?"Q":"q"; break;
            case ChessEngine.ROOK: symbol=piece>0?"R":"r"; break;
            case ChessEngine.BISHOP: symbol=piece>0?"B":"b"; break;
            case ChessEngine.KNIGHT: symbol=piece>0?"N":"n"; break;
            default: symbol=piece>0?"P":"p"; break;
        }
        g.setFont(Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,cell>=35?Font.SIZE_LARGE:Font.SIZE_MEDIUM));
        g.setColor(piece>0?WHITE:BLACK);
        g.drawString(symbol,x+cell/2,y+cell/2,Graphics.HCENTER|Graphics.VCENTER);
    }

    private boolean containsTarget(int square) {
        int i;
        for(i=0;i<targets.size();i++) if(((Move)targets.elementAt(i)).to==square) return true;
        return false;
    }

    protected void keyPressed(int keyCode) {
        int action=getGameAction(keyCode);
        if(screen==SCREEN_MENU) {
            if(action==UP || keyCode==KEY_NUM2) menuIndex=(menuIndex+2)%3;
            else if(action==DOWN || keyCode==KEY_NUM8) menuIndex=(menuIndex+1)%3;
            else if(isSelect(keyCode)) {
                if(menuIndex==0) startGame();
                else if(menuIndex==1) screen=SCREEN_SETTINGS;
                else midlet.exit();
            }
        } else if(screen==SCREEN_SETTINGS) {
            if(action==LEFT || keyCode==KEY_NUM4) {
                if(menuIndex==0) classicTheme=!classicTheme; else t9Mode=!t9Mode;
            } else if(action==RIGHT || keyCode==KEY_NUM6) {
                if(menuIndex==0) classicTheme=!classicTheme; else t9Mode=!t9Mode;
            } else if(action==UP || keyCode==KEY_NUM2) menuIndex=0;
            else if(action==DOWN || keyCode==KEY_NUM8) menuIndex=1;
            else if(keyCode==KEY_NUM0 || keyCode==KEY_BACKSPACE) screen=SCREEN_MENU;
        } else {
            if(keyCode==KEY_NUM0 || keyCode==KEY_BACKSPACE || action==GAME_A) {
                screen=SCREEN_MENU; selected=-1; targets.removeAllElements();
            } else if(keyCode==KEY_STAR) {
                classicTheme=!classicTheme;
            } else if(keyCode==KEY_POUND) {
                t9Mode=!t9Mode;
            } else if(action==UP || keyCode==KEY_NUM2) moveCursor(0,1);
            else if(action==DOWN || keyCode==KEY_NUM8) moveCursor(0,-1);
            else if(action==LEFT || keyCode==KEY_NUM4) moveCursor(-1,0);
            else if(action==RIGHT || keyCode==KEY_NUM6) moveCursor(1,0);
            else if(isSelect(keyCode)) selectSquare();
        }
        repaint();
    }

    private void startGame() {
        engine.reset();
        selected=-1;
        targets.removeAllElements();
        message="White to move";
        screen=SCREEN_GAME;
    }

    private void moveCursor(int df,int dr) {
        if(selected<0) selected=0;
        else {
            int f=(selected&7)+df, r=(selected>>3)+dr;
            if(ChessEngine.inside(f,r)) selected=r*8+f;
        }
        if(selected>=0 && engine.board[selected]!=0 && ChessEngine.sign(engine.board[selected])==engine.turn)
            targets=engine.legalMovesFrom(selected);
    }

    private void selectSquare() {
        if(selected<0) {
            selected=0;
            return;
        }
        if(containsTarget(selected) && selected>=0) {
            int from=-1, i;
            for(i=0;i<64;i++) {
                if(engine.board[i]!=0 && ChessEngine.sign(engine.board[i])==engine.turn) {
                    Vector ms=engine.legalMovesFrom(i);
                    int j;
                    for(j=0;j<ms.size();j++) if(((Move)ms.elementAt(j)).to==selected) { from=i; break; }
                }
                if(from>=0) break;
            }
            if(from>=0) {
                engine.play(from,selected);
                selected=-1;
                targets.removeAllElements();
                updateStatus();
                return;
            }
        }
        if(engine.board[selected]!=0 && ChessEngine.sign(engine.board[selected])==engine.turn) {
            targets=engine.legalMovesFrom(selected);
        } else {
            targets.removeAllElements();
        }
    }

    private void updateStatus() {
        int status=engine.status();
        if(status==2) message=engine.turn==1?"Checkmate - Black wins":"Checkmate - White wins";
        else if(status==1) message="Draw - stalemate";
        else if(engine.inCheck(engine.turn)) message=engine.turn==1?"White in check":"Black in check";
        else message=engine.turn==1?"White to move":"Black to move";
    }

    private boolean isSelect(int keyCode) {
        return keyCode==KEY_NUM5 || keyCode==KEY_NUM1 || keyCode==KEY_NUM3 ||
            keyCode==KEY_NUM7 || keyCode==KEY_NUM9 || keyCode==KEY_NUM0 ||
            keyCode==KEY_FIRE || keyCode==KEY_NUM8 && false ||
            keyCode==KEY_NUM2 && false || keyCode==KEY_NUM4 && false ||
            keyCode==KEY_NUM6 && false || keyCode==10 || keyCode==13;
    }
}

package com.pavlep1.chesscompanion;

public final class Move {
    public int from;
    public int to;
    public int promotion;
    public boolean enPassant;
    public boolean castle;

    public Move(int from, int to) {
        this(from, to, 0, false, false);
    }

    public Move(int from, int to, int promotion, boolean enPassant, boolean castle) {
        this.from = from;
        this.to = to;
        this.promotion = promotion;
        this.enPassant = enPassant;
        this.castle = castle;
    }
}

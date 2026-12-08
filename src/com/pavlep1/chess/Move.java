package com.pavlep1.chess;

final class Move {
    int from;
    int to;
    int promotion;
    boolean enPassant;
    boolean castle;

    Move(int from, int to) {
        this(from, to, 0, false, false);
    }

    Move(int from, int to, int promotion, boolean enPassant, boolean castle) {
        this.from = from;
        this.to = to;
        this.promotion = promotion;
        this.enPassant = enPassant;
        this.castle = castle;
    }
}

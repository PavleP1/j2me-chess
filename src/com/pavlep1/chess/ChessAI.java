package com.pavlep1.chess;

import java.util.Vector;

/** Small alpha-beta chess opponent suitable for low-memory Java ME phones. */
final class ChessAI {
    private static final int[] VALUE = {0, 100, 320, 330, 500, 900, 20000};
    private int nodes;

    Move choose(ChessEngine position, int level) {
        int depth = level <= 2 ? 1 : (level <= 4 ? 2 : 3);
        Vector moves = position.legalMoves();
        if (moves.size() == 0) return null;
        Move best = (Move) moves.elementAt(0);
        int bestScore = -1000000;
        int alpha = -1000000;
        int beta = 1000000;
        int i;
        nodes = 0;
        for (i = 0; i < moves.size(); i++) {
            Move m = (Move) moves.elementAt(i);
            ChessEngine child = position.copy();
            child.play(m);
            int score = -search(child, depth - 1, -beta, -alpha);
            if (score > bestScore) {
                bestScore = score;
                best = m;
            }
            if (score > alpha) alpha = score;
        }
        return best;
    }

    private int search(ChessEngine p, int depth, int alpha, int beta) {
        nodes++;
        if (depth <= 0) return evaluate(p);
        Vector moves = p.legalMoves();
        if (moves.size() == 0) return p.inCheck(p.turn) ? -50000 - depth : 0;
        int best = -1000000;
        int i;
        for (i = 0; i < moves.size(); i++) {
            Move m = (Move) moves.elementAt(i);
            ChessEngine child = p.copy();
            child.play(m);
            int score = -search(child, depth - 1, -beta, -alpha);
            if (score > best) best = score;
            if (score > alpha) alpha = score;
            if (alpha >= beta) break;
        }
        return best;
    }

    private int evaluate(ChessEngine p) {
        int score = 0;
        int i;
        for (i = 0; i < 64; i++) {
            int piece = p.board[i];
            if (piece != 0) {
                int value = VALUE[ChessEngine.abs(piece)];
                int rank = i >> 3;
                int file = i & 7;
                int center = 6 - (ChessEngine.abs(3-file) + ChessEngine.abs(3-rank));
                value += center * (ChessEngine.abs(piece) == ChessEngine.KNIGHT ||
                        ChessEngine.abs(piece) == ChessEngine.BISHOP ? 3 : 1);
                score += piece > 0 ? value : -value;
            }
        }
        return p.turn == 1 ? score : -score;
    }
}

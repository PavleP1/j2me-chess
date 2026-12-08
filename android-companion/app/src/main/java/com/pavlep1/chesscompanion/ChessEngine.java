package com.pavlep1.chesscompanion;

import java.util.Vector;

/**
 * Small, allocation-conscious chess rules engine.
 * Board squares are numbered a1=0 through h8=63.
 * White pieces are positive; black pieces are negative.
 */
public final class ChessEngine {
    public static final int EMPTY = 0;
    static final int PAWN = 1;
    static final int KNIGHT = 2;
    static final int BISHOP = 3;
    static final int ROOK = 4;
    static final int QUEEN = 5;
    static final int KING = 6;

    public final int[] board = new int[64];
    public int turn = 1;
    int enPassantSquare = -1;
    boolean whiteKingMoved;
    boolean blackKingMoved;
    boolean whiteARookMoved;
    boolean whiteHRookMoved;
    boolean blackARookMoved;
    boolean blackHRookMoved;
    int halfMoves;
    private final Vector history = new Vector();

    public ChessEngine() {
        reset();
    }

    public void reset() {
        int[] start = {
            ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK,
            PAWN, PAWN, PAWN, PAWN, PAWN, PAWN, PAWN, PAWN
        };
        int i;
        for (i = 0; i < 64; i++) board[i] = EMPTY;
        for (i = 0; i < 8; i++) {
            board[i] = start[i];
            board[8 + i] = PAWN;
            board[48 + i] = -PAWN;
            board[56 + i] = -start[i];
        }
        turn = 1;
        enPassantSquare = -1;
        whiteKingMoved = false;
        blackKingMoved = false;
        whiteARookMoved = false;
        whiteHRookMoved = false;
        blackARookMoved = false;
        blackHRookMoved = false;
        halfMoves = 0;
        history.removeAllElements();
    }

    public Vector legalMovesFrom(int square) {
        Vector all = legalMoves();
        Vector result = new Vector();
        int i;
        for (i = 0; i < all.size(); i++) {
            Move m = (Move) all.elementAt(i);
            if (m.from == square) result.addElement(m);
        }
        return result;
    }

    public Vector legalMoves() {
        Vector result = new Vector();
        int from;
        for (from = 0; from < 64; from++) {
            if (board[from] != 0 && sign(board[from]) == turn) {
                Vector pseudo = new Vector();
                generateFrom(from, pseudo);
                int i;
                for (i = 0; i < pseudo.size(); i++) {
                    Move m = (Move) pseudo.elementAt(i);
                    int[] copy = copyBoard();
                    int[] rights = copyRights();
                    int oldEp = enPassantSquare;
                    applyBoardMove(m);
                    boolean safe = !inCheck(turn);
                    restoreBoard(copy, oldEp, rights);
                    if (safe) result.addElement(m);
                }
            }
        }
        return result;
    }

    public boolean play(Move m) {
        Vector moves = legalMovesFrom(m.from);
        int i;
        for (i = 0; i < moves.size(); i++) {
            Move legal = (Move) moves.elementAt(i);
            if (legal.to == m.to && legal.promotion == m.promotion) {
                saveSnapshot();
                applyBoardMove(legal);
                turn = -turn;
                halfMoves++;
                return true;
            }
        }
        return false;
    }

    public boolean play(int from, int to) {
        Vector moves = legalMovesFrom(from);
        int i;
        for (i = 0; i < moves.size(); i++) {
            Move m = (Move) moves.elementAt(i);
            if (m.to == to) {
                if (m.promotion != 0) m.promotion = QUEEN;
                saveSnapshot();
                applyBoardMove(m);
                turn = -turn;
                halfMoves++;
                return true;
            }
        }
        return false;
    }

    public int status() {
        Vector moves = legalMoves();
        if (moves.size() == 0) return inCheck(turn) ? 2 : 1;
        return 0;
    }

    public boolean inCheck(int side) {
        int king = -1;
        int i;
        for (i = 0; i < 64; i++) {
            if (board[i] == side * KING) { king = i; break; }
        }
        if (king < 0) return true;
        return attacked(king, -side);
    }

    boolean attacked(int square, int bySide) {
        int file = square & 7;
        int rank = square >> 3;
        int pawnRank = rank - bySide;
        int i;
        if (pawnRank >= 0 && pawnRank < 8) {
            if (file > 0 && board[pawnRank * 8 + file - 1] == bySide * PAWN) return true;
            if (file < 7 && board[pawnRank * 8 + file + 1] == bySide * PAWN) return true;
        }
        int[] kf = {-2,-2,-1,-1,1,1,2,2};
        int[] kr = {-1,1,-2,2,-2,2,-1,1};
        for (i = 0; i < 8; i++) {
            int f = file + kf[i], r = rank + kr[i];
            if (inside(f,r) && board[r*8+f] == bySide * KNIGHT) return true;
        }
        int[] df = {-1,0,1,-1,1,-1,0,1};
        int[] dr = {-1,-1,-1,0,0,1,1,1};
        for (i = 0; i < 8; i++) {
            int f = file + df[i], r = rank + dr[i], distance = 1;
            while (inside(f,r)) {
                int p = board[r*8+f];
                if (p != 0) {
                    if (sign(p) == bySide) {
                        int type = abs(p);
                        if (distance == 1 && type == KING) return true;
                        boolean diagonal = (i == 0 || i == 2 || i == 5 || i == 7);
                        if ((diagonal && (type == BISHOP || type == QUEEN)) ||
                            (!diagonal && (type == ROOK || type == QUEEN))) return true;
                    }
                    break;
                }
                f += df[i]; r += dr[i]; distance++;
            }
        }
        return false;
    }

    private void generateFrom(int from, Vector out) {
        int piece = board[from], side = sign(piece), type = abs(piece);
        int f = from & 7, r = from >> 3;
        if (type == PAWN) {
            int step = side == 1 ? 1 : -1;
            int nr = r + step;
            if (inside(f,nr) && board[nr*8+f] == 0) {
                addPawnMove(from, nr*8+f, side, out);
                if ((side == 1 && r == 1) || (side == -1 && r == 6)) {
                    int nn = r + 2*step;
                    if (board[nn*8+f] == 0) out.addElement(new Move(from, nn*8+f));
                }
            }
            int df;
            for (df = -1; df <= 1; df += 2) {
                int nf = f + df;
                if (inside(nf,nr)) {
                    int to = nr*8+nf;
                    if (board[to] != 0 && sign(board[to]) == -side)
                        addPawnMove(from,to,side,out);
                    else if (to == enPassantSquare)
                        out.addElement(new Move(from,to,0,true,false));
                }
            }
        } else if (type == KNIGHT) {
            int[] df = {-2,-2,-1,-1,1,1,2,2};
            int[] dr = {-1,1,-2,2,-2,2,-1,1};
            int i;
            for (i = 0; i < 8; i++) addIfFreeOrEnemy(from,f+df[i],r+dr[i],side,out);
        } else if (type == KING) {
            int df, dr;
            for (df=-1; df<=1; df++) for (dr=-1; dr<=1; dr++)
                if (df != 0 || dr != 0) addIfFreeOrEnemy(from,f+df,r+dr,side,out);
            addCastles(from, side, out);
        } else {
            int[] df = {-1,0,1,-1,1,-1,0,1};
            int[] dr = {-1,-1,-1,0,0,1,1,1};
            int i;
            for (i=0; i<8; i++) {
                boolean diagonal = (i==0 || i==2 || i==5 || i==7);
                if (type == BISHOP && !diagonal) continue;
                if (type == ROOK && diagonal) continue;
                int nf=f+df[i], nr=r+dr[i];
                while (inside(nf,nr)) {
                    int to=nr*8+nf, target=board[to];
                    if (target == 0) out.addElement(new Move(from,to));
                    else {
                        if (sign(target) == -side) out.addElement(new Move(from,to));
                        break;
                    }
                    nf+=df[i]; nr+=dr[i];
                }
            }
        }
    }

    private void addPawnMove(int from, int to, int side, Vector out) {
        int rank = to >> 3;
        if ((side == 1 && rank == 7) || (side == -1 && rank == 0))
            out.addElement(new Move(from,to,QUEEN,false,false));
        else out.addElement(new Move(from,to));
    }

    private void addIfFreeOrEnemy(int from, int f, int r, int side, Vector out) {
        if (!inside(f,r)) return;
        int target=board[r*8+f];
        if (target == 0 || sign(target) == -side) out.addElement(new Move(from,r*8+f));
    }

    private void addCastles(int from, int side, Vector out) {
        if (side == 1 && from == 4 && !whiteKingMoved && !inCheck(1)) {
            if (!whiteHRookMoved && board[7] == ROOK && board[5] == 0 && board[6] == 0 &&
                !attacked(5,-1) && !attacked(6,-1))
                out.addElement(new Move(4,6,0,false,true));
            if (!whiteARookMoved && board[0] == ROOK && board[1] == 0 && board[2] == 0 && board[3] == 0 &&
                !attacked(3,-1) && !attacked(2,-1))
                out.addElement(new Move(4,2,0,false,true));
        } else if (side == -1 && from == 60 && !blackKingMoved && !inCheck(-1)) {
            if (!blackHRookMoved && board[63] == -ROOK && board[61] == 0 && board[62] == 0 &&
                !attacked(61,1) && !attacked(62,1))
                out.addElement(new Move(60,62,0,false,true));
            if (!blackARookMoved && board[56] == -ROOK && board[57] == 0 && board[58] == 0 && board[59] == 0 &&
                !attacked(59,1) && !attacked(58,1))
                out.addElement(new Move(60,58,0,false,true));
        }
    }

    private void applyBoardMove(Move m) {
        int piece = board[m.from], side = sign(piece);
        int oldRank = m.from >> 3, newRank = m.to >> 3;
        if (abs(piece) == KING) {
            if (side == 1) whiteKingMoved = true; else blackKingMoved = true;
            if (m.castle) {
                if (m.to == 6) { board[5] = board[7]; board[7] = 0; }
                else if (m.to == 2) { board[3] = board[0]; board[0] = 0; }
                else if (m.to == 62) { board[61] = board[63]; board[63] = 0; }
                else if (m.to == 58) { board[59] = board[56]; board[56] = 0; }
            }
        }
        if (abs(piece) == ROOK) markRookMoved(m.from);
        if (m.to == 0) whiteARookMoved = true;
        if (m.to == 7) whiteHRookMoved = true;
        if (m.to == 56) blackARookMoved = true;
        if (m.to == 63) blackHRookMoved = true;
        if (m.enPassant) board[m.to + (side == 1 ? -8 : 8)] = 0;
        board[m.to] = m.promotion == 0 ? piece : side * m.promotion;
        board[m.from] = 0;
        enPassantSquare = -1;
        if (abs(piece) == PAWN && abs(newRank-oldRank) == 2)
            enPassantSquare = (m.from + m.to) / 2;
    }

    private void markRookMoved(int square) {
        if (square == 0) whiteARookMoved = true;
        if (square == 7) whiteHRookMoved = true;
        if (square == 56) blackARookMoved = true;
        if (square == 63) blackHRookMoved = true;
    }

    private int[] copyBoard() {
        int[] copy = new int[64];
        int i;
        for (i=0;i<64;i++) copy[i]=board[i];
        return copy;
    }

    private int[] copyRights() {
        int[] r = new int[6];
        r[0] = whiteKingMoved ? 1 : 0;
        r[1] = blackKingMoved ? 1 : 0;
        r[2] = whiteARookMoved ? 1 : 0;
        r[3] = whiteHRookMoved ? 1 : 0;
        r[4] = blackARookMoved ? 1 : 0;
        r[5] = blackHRookMoved ? 1 : 0;
        return r;
    }

    private void restoreBoard(int[] copy, int oldEp, int[] r) {
        int i;
        for (i=0;i<64;i++) board[i]=copy[i];
        enPassantSquare=oldEp;
        whiteKingMoved = r[0] != 0;
        blackKingMoved = r[1] != 0;
        whiteARookMoved = r[2] != 0;
        whiteHRookMoved = r[3] != 0;
        blackARookMoved = r[4] != 0;
        blackHRookMoved = r[5] != 0;
    }


    private void saveSnapshot() {
        history.addElement(new Snapshot(this));
        if (history.size() > 80) history.removeElementAt(0);
    }

    public boolean undo() {
        if (history.size() == 0) return false;
        Snapshot state = (Snapshot) history.elementAt(history.size() - 1);
        history.removeElementAt(history.size() - 1);
        state.restore(this);
        return true;
    }

    int historyCount() { return history.size(); }

    public ChessEngine copy() {
        ChessEngine c = new ChessEngine();
        int i;
        for (i = 0; i < 64; i++) c.board[i] = board[i];
        c.turn = turn;
        c.enPassantSquare = enPassantSquare;
        c.whiteKingMoved = whiteKingMoved;
        c.blackKingMoved = blackKingMoved;
        c.whiteARookMoved = whiteARookMoved;
        c.whiteHRookMoved = whiteHRookMoved;
        c.blackARookMoved = blackARookMoved;
        c.blackHRookMoved = blackHRookMoved;
        c.halfMoves = halfMoves;
        c.history.removeAllElements();
        return c;
    }

    private static final class Snapshot {
        final int[] board = new int[64];
        final int turn, ep, halfMoves;
        final boolean wkm, bkm, war, whr, bar, bhr;
        Snapshot(ChessEngine e) {
            int i;
            for (i = 0; i < 64; i++) board[i] = e.board[i];
            turn=e.turn; ep=e.enPassantSquare; halfMoves=e.halfMoves;
            wkm=e.whiteKingMoved; bkm=e.blackKingMoved;
            war=e.whiteARookMoved; whr=e.whiteHRookMoved;
            bar=e.blackARookMoved; bhr=e.blackHRookMoved;
        }
        void restore(ChessEngine e) {
            int i;
            for (i = 0; i < 64; i++) e.board[i] = board[i];
            e.turn=turn; e.enPassantSquare=ep; e.halfMoves=halfMoves;
            e.whiteKingMoved=wkm; e.blackKingMoved=bkm;
            e.whiteARookMoved=war; e.whiteHRookMoved=whr;
            e.blackARookMoved=bar; e.blackHRookMoved=bhr;
        }
    }


    byte[] encode() {
        byte[] data = new byte[69];
        int i, flags = 0;
        for (i = 0; i < 64; i++) data[i] = (byte) board[i];
        data[64] = (byte) turn;
        data[65] = (byte) (enPassantSquare + 1);
        if (whiteKingMoved) flags |= 1;
        if (blackKingMoved) flags |= 2;
        if (whiteARookMoved) flags |= 4;
        if (whiteHRookMoved) flags |= 8;
        if (blackARookMoved) flags |= 16;
        if (blackHRookMoved) flags |= 32;
        data[66] = (byte) flags;
        data[67] = (byte) (halfMoves >> 8);
        data[68] = (byte) halfMoves;
        return data;
    }

    boolean decode(byte[] data) {
        if (data == null || data.length < 69) return false;
        int i, flags = data[66] & 255;
        for (i = 0; i < 64; i++) {
            int p = data[i];
            if (p < -KING || p > KING) return false;
            board[i] = p;
        }
        turn = data[64] < 0 ? -1 : 1;
        enPassantSquare = (data[65] & 255) - 1;
        if (enPassantSquare > 63) return false;
        whiteKingMoved = (flags & 1) != 0;
        blackKingMoved = (flags & 2) != 0;
        whiteARookMoved = (flags & 4) != 0;
        whiteHRookMoved = (flags & 8) != 0;
        blackARookMoved = (flags & 16) != 0;
        blackHRookMoved = (flags & 32) != 0;
        halfMoves = ((data[67] & 255) << 8) | (data[68] & 255);
        history.removeAllElements();
        return true;
    }

    public static int sign(int n) { return n < 0 ? -1 : (n > 0 ? 1 : 0); }
    public static int abs(int n) { return n < 0 ? -n : n; }
    public static boolean inside(int f, int r) { return f>=0 && f<8 && r>=0 && r<8; }
}

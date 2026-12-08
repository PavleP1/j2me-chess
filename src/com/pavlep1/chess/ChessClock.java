package com.pavlep1.chess;

/** Lightweight two-sided countdown clock; elapsed time is charged to the mover. */
final class ChessClock {
    private long whiteMillis;
    private long blackMillis;
    private long lastTick;
    private boolean running;

    ChessClock(int minutes) {
        reset(minutes);
    }

    void reset(int minutes) {
        long value = minutes * 60000L;
        whiteMillis = value;
        blackMillis = value;
        lastTick = System.currentTimeMillis();
        running = false;
    }

    void start() {
        lastTick = System.currentTimeMillis();
        running = true;
    }

    void stop(int side) {
        update(side);
        running = false;
    }

    void tick(int side) {
        update(side);
    }

    void movePlayed(int nextSide) {
        update(-nextSide);
        lastTick = System.currentTimeMillis();
    }

    void update(int sideToCharge) {
        if (!running) return;
        long now = System.currentTimeMillis();
        long elapsed = now - lastTick;
        if (elapsed < 0) elapsed = 0;
        lastTick = now;
        if (sideToCharge == 1) whiteMillis -= elapsed;
        else if (sideToCharge == -1) blackMillis -= elapsed;
    }

    long remaining(int side) {
        return side == 1 ? whiteMillis : blackMillis;
    }

    boolean expired(int side) {
        return remaining(side) <= 0;
    }

    String display(int side) {
        long ms = remaining(side);
        if (ms < 0) ms = 0;
        long seconds = ms / 1000;
        long minutes = seconds / 60;
        seconds %= 60;
        String sec = seconds < 10 ? "0" + seconds : "" + seconds;
        return minutes + ":" + sec;
    }
}

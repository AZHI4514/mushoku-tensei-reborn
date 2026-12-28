package com.azhi.mushoku.client;

/** One press, one start. A screen may clear all key mappings between two client ticks. */
final class ChantInput {
    enum Action { NONE, START, RELEASE, CANCEL }

    private boolean held;
    private boolean interrupted;
    private long started;

    boolean held() { return held; }
    void interrupt() { interrupted = held; }

    void reset() {
        held = false;
        interrupted = false;
    }

    Action poll(long tick, boolean pressed, boolean down, boolean inGame) {
        if (held) {
            if (interrupted || !inGame) {
                reset();
                return Action.CANCEL;
            }
            if (!down) {
                reset();
                return Action.RELEASE;
            }
        } else if (pressed && down && inGame) {
            started = tick;
            held = true;
            return Action.START;
        }
        return Action.NONE;
    }

    // A key-up packet makes the same trip as the start packet. Don't wait an
    // extra round trip to indicate the first five-tick window on the local HUD.
    double elapsed(double now) { return Math.max(0, now - started); }
}

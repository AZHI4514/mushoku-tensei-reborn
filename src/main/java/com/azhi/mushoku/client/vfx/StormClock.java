package com.azhi.mushoku.client.vfx;

/** Visual ticks since this cloud was born. Server time sync can move the level clock
 * in either direction between two renders, even in the middle of one client tick. */
final class StormClock {
    private double elapsed;
    private double rate = 1;

    StormClock(long elapsed) {
        this.elapsed = elapsed;
    }

    double elapsed(float partial) {
        return elapsed + partial * rate;
    }

    void tick(long serverElapsed) {
        // Begin exactly where the preceding tick ended. Catch up or slow down
        // gently, never moving the cloud backwards or skipping a tick of growth.
        elapsed += rate;
        rate = 1 + Math.clamp((serverElapsed - elapsed) / 5, -0.1, 0.1);
    }
}

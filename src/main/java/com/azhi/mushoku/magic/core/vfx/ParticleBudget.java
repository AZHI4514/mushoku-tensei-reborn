package com.azhi.mushoku.magic.core.vfx;

public final class ParticleBudget {
    public static final int FRAME_LIMIT = 300;
    public static final int LIVE_LIMIT = 2000;
    private ParticleBudget() {}

    public static int available(int requested, int added, int live, boolean custom) {
        int free = Math.max(0, FRAME_LIMIT - added);
        if (custom) free = Math.min(free, Math.max(0, LIVE_LIMIT - live));
        return Math.clamp(requested, 0, free);
    }
}

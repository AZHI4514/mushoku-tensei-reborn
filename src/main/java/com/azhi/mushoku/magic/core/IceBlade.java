package com.azhi.mushoku.magic.core;

import java.util.UUID;

/** Numbers and target policy for the beginner water spell Ice Blade. */
public final class IceBlade {
    public static final int MANA = 4;
    public static final int DURATION_TICKS = 12 * 20;
    public static final int DAMAGE = 6;
    public static final int SHATTER_TICKS = 8;
    public static final double BLADE_LENGTH = 1.35;
    public static final double BLADE_WIDTH = .24;

    private IceBlade() {}

    /** The effect is alive on the half-open interval [started, started + duration). */
    public static boolean alive(long now, long started) {
        return now >= started && now - started < DURATION_TICKS;
    }

    /** One physical blade can damage each UUID only once. */
    public static boolean firstHit(java.util.Set<UUID> struck, UUID target) {
        return target != null && struck.add(target);
    }

    /** A selected-slot change ends the virtual blade before another item can be used. */
    public static boolean sameSlot(int selected, int castSlot) {
        return selected == castSlot;
    }
}

package com.azhi.mushoku.magic.core;

/** Mana arithmetic. The no-cap overloads use the default cap {@link #MAX}; per-player caps come from {@code mana_max}. */
public final class Mana {
    public static final int MAX = 100;
    public static final int MIN_CAP = 1;
    public static final int MAX_CAP = 9999;

    private Mana() {}

    public static int clamp(int current) {
        return clamp(current, MAX);
    }

    public static int spend(int current, int amount) {
        return spend(current, amount, MAX);
    }

    public static int restore(int current, int amount) {
        return restore(current, amount, MAX);
    }

    /** Clamps a stored or requested cap into the administrator range. */
    public static int cap(int requested) {
        return Math.clamp(requested, MIN_CAP, MAX_CAP);
    }

    public static boolean validCap(int requested) {
        return requested >= MIN_CAP && requested <= MAX_CAP;
    }

    public static int clamp(int current, int cap) {
        return Math.clamp(current, 0, cap(cap));
    }

    public static int spend(int current, int amount, int cap) {
        requireNonNegative(amount);
        return Math.max(0, clamp(current, cap) - amount);
    }

    public static int restore(int current, int amount, int cap) {
        requireNonNegative(amount);
        return Math.clamp((long) clamp(current, cap) + amount, 0, cap(cap));
    }

    /** The full value for a cap, used by {@code fill} and respawn. */
    public static int full(int cap) {
        return cap(cap);
    }

    private static void requireNonNegative(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Mana amount must be non-negative");
        }
    }
}

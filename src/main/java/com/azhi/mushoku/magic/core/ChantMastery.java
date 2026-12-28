package com.azhi.mushoku.magic.core;

import static com.azhi.mushoku.magic.core.ChantMode.*;

/** A player's three counters for one school. A nonzero count marks training as started. */
public record ChantMastery(long full, long shortened, long silent) {
    public static final long THRESHOLD = 20;
    public static final ChantMastery EMPTY = new ChantMastery(0, 0, 0);

    public ChantMastery {
        if (full < 0 || shortened < 0 || silent < 0) throw new IllegalArgumentException("Negative practice");
    }

    static long add(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }

    public long total() { return add(add(full, shortened), silent); }

    public long count(ChantMode mode) {
        return switch (mode) {
            case FULL -> full;
            case SHORTENED -> shortened;
            case SILENT -> silent;
        };
    }

    public ChantMastery withCount(ChantMode mode, long count) {
        return switch (mode) {
            case FULL -> new ChantMastery(count, shortened, silent);
            case SHORTENED -> new ChantMastery(full, count, silent);
            case SILENT -> new ChantMastery(full, shortened, count);
        };
    }

    public boolean windowsUnlocked() { return full >= THRESHOLD; }

    /** Lowering a prerequisite by command suspends the later stages without erasing them. */
    public ChantMode automatic() {
        if (!windowsUnlocked() || shortened < THRESHOLD) return FULL;
        return silent < THRESHOLD ? SHORTENED : SILENT;
    }

    public ChantMode training() {
        if (!windowsUnlocked() || shortened == 0) return FULL;
        return shortened < THRESHOLD || silent == 0 ? SHORTENED : SILENT;
    }

    /** The actual release determines cooldown. It need not be the stage gaining practice. */
    public ChantMastery recordCast(ChantMode actual) {
        ChantMode target = training();
        if (windowsUnlocked() && actual != FULL) {
            if (shortened < THRESHOLD) target = SHORTENED;
            else if (actual == SILENT) target = SILENT;
        }
        return withCount(target, add(count(target), 1));
    }
}

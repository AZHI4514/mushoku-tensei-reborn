package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.Spell.Rank;
import java.util.Optional;
import static com.azhi.mushoku.magic.core.ChantMode.*;

/** A cast's immutable server decision, also used to draw the caster's release windows. */
public record ChantPlan(Rank rank, ChantMode automatic, boolean canShorten, boolean canSilence) {
    public static final int WINDOW_TICKS = 5;

    public ChantPlan {
        if (!automatic.available(rank)) automatic = FULL;
        canShorten &= SHORTENED.available(rank) && automatic == FULL;
        canSilence &= SILENT.available(rank) && automatic != SILENT;
    }

    public static ChantPlan forCaster(Rank rank, ChantMastery mastery) {
        // The silent window is a second stage. Full-chant practice unlocks the
        // shortened window first, and only completed shortened practice may
        // open the Rudeus-style silent window.
        return new ChantPlan(rank, mastery.automatic(), mastery.windowsUnlocked(), mastery.shortened() >= ChantMastery.THRESHOLD);
    }

    public int start(ChantMode mode) {
        return mode.timing(rank).chantTicks();
    }

    public int endExclusive(ChantMode mode) {
        return start(mode) + WINDOW_TICKS;
    }

    public boolean open(ChantMode mode, int elapsed) {
        boolean enabled = switch (mode) {
            case FULL -> false;
            case SHORTENED -> canShorten;
            case SILENT -> canSilence;
        };
        return enabled && elapsed >= start(mode) && elapsed < endExclusive(mode);
    }

    public Optional<ChantMode> release(int elapsed) {
        if (open(SILENT, elapsed)) return Optional.of(SILENT);
        if (open(SHORTENED, elapsed)) return Optional.of(SHORTENED);
        return Optional.empty();
    }
}

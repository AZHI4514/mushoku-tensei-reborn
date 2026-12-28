package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.Spell.Rank;

/** One tick is 1/20 s. God-rank spells also require a magic circle. */
public enum ChantMode {
    FULL, SHORTENED, SILENT;

    public record Timing(int chantTicks, int recoveryTicks) {}

    public boolean available(Rank rank) {
        return this == FULL || rank != Rank.GOD;
    }

    public Timing timing(Rank rank) {
        return switch (rank) {
            case BEGINNER -> row(100, 0, 40, 4, 5, 10);
            case INTERMEDIATE -> row(160, 10, 60, 10, 6, 20);
            case ADVANCED -> row(240, 20, 100, 20, 8, 40);
            case SAINT -> row(400, 60, 160, 40, 10, 100);
            case KING -> row(600, 100, 240, 80, 14, 200);
            case EMPEROR -> row(900, 160, 360, 120, 20, 400);
            case GOD -> {
                if (!available(rank)) throw new IllegalArgumentException("God rank requires a full chant");
                yield new Timing(1800, 600);
            }
        };
    }

    private Timing row(int full, int fullCd, int shortened, int shortenedCd, int silent, int silentCd) {
        return switch (this) {
            case FULL -> new Timing(full, fullCd);
            case SHORTENED -> new Timing(shortened, shortenedCd);
            case SILENT -> new Timing(silent, silentCd);
        };
    }

    /** Keep custom full-chant data pack timings. Shipped spells are checked against the rank table. */
    public Timing timing(Spell spell) {
        return this == FULL ? new Timing(spell.chantTicks(), spell.recoveryTicks()) : timing(spell.rank());
    }
}

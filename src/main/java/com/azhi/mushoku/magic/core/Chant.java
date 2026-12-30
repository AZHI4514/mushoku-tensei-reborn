package com.azhi.mushoku.magic.core;

/** One instance per caster. Completion authorizes one mana debit by the caller. */
public final class Chant {
    public static final int DURATION_TICKS = 100;
    /** Default waterball fixture. Live chants take their cost from the data-driven spell. */
    public static final int COST = 4;

    public enum Result {
        NONE, STARTED, INTERRUPTED, COMPLETED, INSUFFICIENT_MANA, INELIGIBLE
    }

    private final int cost;
    private final int duration;
    private final ChantPlan plan;
    private ChantMode mode;

    public Chant() { this(COST, DURATION_TICKS); }

    public Chant(int cost, int duration) {
        this(cost, duration, new ChantPlan(Spell.Rank.BEGINNER, ChantMode.FULL, false, false));
    }

    public Chant(Spell spell, ChantMastery mastery) {
        this(spell, ChantPlan.forCaster(spell.rank(), mastery));
    }

    private Chant(Spell spell, ChantPlan plan) {
        this(spell.mana(), plan.automatic().timing(spell).chantTicks(), plan);
    }

    private Chant(int cost, int duration, ChantPlan plan) {
        if (cost <= 0 || duration <= 0) throw new IllegalArgumentException("Invalid chant cost or duration");
        this.cost = cost;
        this.duration = duration;
        this.plan = plan;
        this.mode = plan.automatic();
    }

    // Zero means idle, including immediately after a terminal transition.
    private int remainingTicks;

    public int duration() { return duration; }
    public ChantPlan plan() { return plan; }
    public ChantMode mode() { return mode; }

    public int remainingTicks() {
        return remainingTicks;
    }

    public Result start(int mana, boolean spectator, boolean alive) {
        if (remainingTicks > 0) return Result.NONE;
        if (spectator || !alive) return Result.INELIGIBLE;
        if (mana < cost) return Result.INSUFFICIENT_MANA;
        mode = plan.automatic();
        remainingTicks = duration;
        return Result.STARTED;
    }

    public Result interrupt() {
        if (remainingTicks == 0) return Result.NONE;
        remainingTicks = 0;
        return Result.INTERRUPTED;
    }

    /** Only an intentional key-up can take an earlier window. A missed window costs nothing. */
    public Result release(int mana) {
        if (remainingTicks == 0) return Result.NONE;
        var alternate = plan.release(duration - remainingTicks);
        if (alternate.isEmpty()) return interrupt();
        remainingTicks = 0;
        if (mana < cost) return Result.INSUFFICIENT_MANA;
        mode = alternate.get();
        return Result.COMPLETED;
    }

    /** Advance exactly one server game tick using the caster's current balance. */
    public Result tick(int mana) {
        if (remainingTicks == 0) return Result.NONE;
        remainingTicks--;
        if (remainingTicks > 0) return Result.NONE;
        return mana >= cost ? Result.COMPLETED : Result.INSUFFICIENT_MANA;
    }
}

package com.azhi.mushoku.magic.core.storm;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import java.util.List;
import java.util.SplittableRandom;

/** The seed varies the shape, never the time or the locked landing column. */
public final class StormPlan {
    private final StormParams params;
    private final List<Bolt> bolts;
    private final int shortenedTicks, silentTicks;

    public StormPlan(long seed, StormParams params) {
        this.params = params;
        this.bolts = bolts(seed, params);
        var rank = params.rainOnly() ? Spell.Rank.ADVANCED
                : params == StormParams.LIGHTNING ? Spell.Rank.KING : Spell.Rank.SAINT;
        shortenedTicks = ChantMode.SHORTENED.timing(rank).chantTicks();
        silentTicks = ChantMode.SILENT.timing(rank).chantTicks();
    }

    public StormParams params() { return params; }

    public double visibility(double horizontalDistance) {
        return 1 - smooth((horizontalDistance - params.radius()) / (params.radius() * 1.2));
    }

    public List<Bolt> bolts() { return bolts; }
    public Bolt finale() { return bolts.getFirst(); }

    /** Bolts striking exactly on this tick. */
    public List<Bolt> at(int tick) {
        return tick == params.finale() ? bolts : List.of();
    }

    /** Earliest possible visibility; rendering also requires server confirmation. */
    public List<Bolt> visible(double age, int window) {
        return age >= params.finale() && age < params.finale() + window ? bolts : List.of();
    }

    public static List<Bolt> bolts(long seed, StormParams p) {
        if (p.rainOnly()) return List.of();
        var random = new SplittableRandom(seed);
        return List.of(new Bolt(p.finale(), 0, 0, Bolt.Kind.FINALE, random.nextLong(), 0));
    }

    // ---- Curves over the storm's age, all in [0, 1] and all zero once the storm has cleared. ----

    static double smooth(double x) {
        x = Math.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Growth stops at cancellation. A cloud without a successful cast never has a storm age. */
    public record Cloud(double spread, double wallDrop, double opacity, double darkness) {
        /** The deck and vapour share the same moving edge; wind is shown by their motion. */
        public double radius(StormParams params) { return params.radius() * spread; }

        /** Shared by the turning deck and the wind-blown vapour from the first frame. */
        public double windStrength() { return Math.sqrt(opacity); }
    }

    public Cloud forming(double elapsed, int duration, double sinceCancel) {
        double progress = formationProgress(elapsed, duration);
        double fade = 1 - smooth(sinceCancel / params.cancelTicks());
        // Adapt Supercell sc_deck_r (orbital-laser, MIT): a broad initial shelf, then smooth growth.
        double initial = params.rainOnly() ? 70.0 / 300.0 : 0.12;
        double width = (initial + (1 - initial) * smooth(progress)) * fade;
        double wall = smooth((progress - 0.25) / 0.75) * fade;
        return new Cloud(width, wall, width * fade, 0.7 * width);
    }

    private double formationProgress(double elapsed, int duration) {
        double t = Math.clamp(elapsed / duration, 0, 1);
        // The silent window opens very early in a shortened chant. Gather a visible
        // nucleus by then, while leaving room to grow if the player keeps holding.
        if (duration == shortenedTicks) t += (1 - t) * 0.30 * smooth(elapsed / (1.25 * silentTicks));
        return t;
    }

    /** Only the condensation follows the moving edge. Mature rain keeps its original footprint. */
    public record Frame(Cloud cloud, double condensation, double activation) {
        public double rainRadius(StormParams params) {
            return activation < 1 && !params.rainOnly() ? cloud.radius(params) : params.radius();
        }
    }

    /** A successful early release completes the remaining growth over one silent chant. */
    public Frame activationFrame(double elapsed, int duration, double age, int retiredAt, double transitionAge) {
        double blend = smooth(transitionAge / silentTicks);
        // The visual handoff may overlap rain on a late packet. Convergence, retirement
        // and clearing always use the unmodified storm age.
        if (params.rainOnly() || duration <= 0 || retiredAt >= 0 || age >= params.convergeEnd() || blend >= 1) {
            return new Frame(active(age, retiredAt), 0, 1);
        }
        var preview = forming(elapsed, duration, 0);
        double width = preview.spread() + (1 - preview.spread()) * blend;
        double wall = preview.wallDrop() + (1 - preview.wallDrop()) * blend;
        var cloud = new Cloud(width, wall, width, 0.7 * width);
        return new Frame(cloud, formingRain(elapsed, duration, 0) * (1 - blend), blend);
    }

    public Cloud active(double age, int retiredAt) {
        double fade = retireFade(age, retiredAt);
        double spread = spread(age) * fade;
        return new Cloud(spread, spread, spread, darkness(age) * fade);
    }

    public double spread(double age) {
        return age < 0 ? 0 : 1 - dissolve(age);
    }

    public double rain(double age) {
        if (age < 0 || age >= params.clearEnd()) return 0;
        if (params.rainOnly()) return age >= params.rainStart() && age < params.clearEnd() - params.fadeTicks() ? 1 : 0;
        return smooth((age - params.rainStart()) / 40.0) * (1 - dissolve(age));
    }

    /** Same open circle and nonzero rainfall as storm_weather, independent of observer distance. */
    public boolean rainsAt(int age, int retiredAt, double dx, double dz) {
        return dx * dx + dz * dz < params.radius() * params.radius()
                && rain(age) > 0 && retireFade(age, retiredAt) > 0;
    }

    /** A small condensation curtain during the chant. This is visual moisture only and never changes the rain schedule. */
    public double formingRain(double elapsed, int duration, double sinceCancel) {
        if (params.rainOnly() || duration <= 0) return 0;
        double progress = formationProgress(elapsed, duration);
        double fade = 1 - smooth(sinceCancel / params.cancelTicks());
        double gather = smooth((progress - 0.08) / 0.92);
        return fade * (0.018 + 0.075 * gather);
    }

    /** Loose leaves lift only on activation. Vapour follows Cloud.windStrength() during formation too. */
    public double gust(double age) {
        return params.rainOnly() ? 0 : spread(age);
    }

    /** Downward displacement in blocks from the onset of rain, independent of gusts. */
    public double rainFall(double age) {
        return Math.max(0, age - params.rainStart()) * 0.8;
    }

    /** Sky and fog darkening under the storm, deepest in the hush before the thunderclap. */
    public double darkness(double age) {
        if (age < 0 || age >= params.clearEnd()) return 0;
        double base = 0.7 * spread(age);
        double hush = hush(age) ? 0.25 * smooth((age - params.convergeEnd()) / 8.0) : 0;
        return Math.min(1, base + hush);
    }

    /** Squall only fades the cloud. The two thunderstorms fade their rainfall with the cloud. */
    public double dissolve(double age) {
        return smooth((age - (params.clearEnd() - params.fadeTicks())) / params.fadeTicks());
    }

    public boolean hush(double age) {
        return !params.rainOnly() && age >= params.convergeEnd() && age < params.finale();
    }

    public double convergence(double age) {
        if (params.rainOnly()) return 0;
        // Lightning dissolves from the impact shape. Only Cumulonimbus opens back out.
        if (params == StormParams.LIGHTNING && age >= params.finale()) return 1;
        int window = params.finale() - params.convergeEnd();
        return 1 - smooth(Math.abs(age - params.finale()) / window);
    }

    public double shake(double age, double distance) {
        if (params.rainOnly()) return 0;
        double elapsed = age - params.finale();
        if (elapsed < 0 || elapsed >= 20 || distance >= 144) return 0;
        double decay = 1 - elapsed / 20;
        return 2.4 * (1 - distance / 144) * decay * decay;
    }

    /** Whether a point at this horizontal distance from a bolt's foot is inside that bolt's damage reach. */
    public boolean reaches(Bolt bolt, double distance) {
        return !params.rainOnly() && bolt.kind() == Bolt.Kind.FINALE && distance <= params.finaleRadius();
    }

    /** Ticks an explicitly retired cloud takes to break up, the same as the normal clearing. */
    public int retireTicks() { return params.fadeTicks(); }

    /**
     * An explicitly retired cloud stops striking at {@code retiredAt} and fades out over
     * {@link #retireTicks()}. Returns the remaining visibility, 1 for a cloud that was never retired.
     */
    public double retireFade(double age, int retiredAt) {
        if (retiredAt < 0) return 1;
        return 1 - smooth((age - retiredAt) / retireTicks());
    }

    /** The impact decal may outlive the rain. */
    public double scorch(double ageSinceStrike, double stormAge) {
        if (params.rainOnly() || ageSinceStrike < 0 || stormAge >= params.scorchEnd()) return 0;
        int start = params.finale() + params.fadeTicks();
        return 1 - smooth((stormAge - start) / (params.scorchEnd() - start));
    }
}

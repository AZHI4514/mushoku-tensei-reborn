package com.azhi.mushoku.magic.core.storm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The seed fixes timing, shape and fallback positions. Only the server resolves actual landing sites.
 */
public final class StormPlan {
    private final StormParams params;
    private final List<Bolt> bolts;

    public StormPlan(long seed, StormParams params) {
        this.params = params;
        this.bolts = bolts(seed, params);
    }

    public StormParams params() { return params; }
    public List<Bolt> bolts() { return bolts; }

    /** Bolts striking exactly on this tick. */
    public List<Bolt> at(int tick) {
        return bolts.stream().filter(b -> b.tick() == tick).toList();
    }

    /** Bolts whose leader, strokes or fade can be on screen at this age. */
    public List<Bolt> visible(double age, int window) {
        return bolts.stream().filter(b -> age >= b.tick() - 3 && age < b.tick() + window).toList();
    }

    public static List<Bolt> bolts(long seed, StormParams p) {
        var random = new SplittableRandom(seed);
        var out = new ArrayList<Bolt>(p.totalBolts());
        double r = p.targetRadius();
        // Scattered single bolts, the gaps shrinking about fourfold.
        for (int tick : accelerating(p.flurryBolts(), p.flurryStart(), p.flurryEnd())) {
            double[] point = disc(random, r * 0.95);
            out.add(new Bolt(tick, point[0], point[1], Bolt.Kind.FLURRY, random.nextLong(), random.nextInt(3)));
        }
        // Waves of two to four at once.
        int remaining = p.waveBolts();
        var batches = new ArrayList<Integer>();
        while (remaining > 0) {
            int size = Math.min(remaining, 2 + random.nextInt(3));
            batches.add(size);
            remaining -= size;
        }
        int[] waveTicks = accelerating(batches.size(), p.flurryEnd(), p.waveEnd());
        for (int i = 0; i < batches.size(); i++) {
            for (int j = 0; j < batches.get(i); j++) {
                double[] point = disc(random, r * 0.95);
                int tick = Math.min(p.waveEnd() - 1, waveTicks[i] + random.nextInt(3));
                out.add(new Bolt(tick, point[0], point[1], Bolt.Kind.WAVE, random.nextLong(), random.nextInt(3)));
            }
        }
        // Drawing in onto the target: each bolt lands closer to the centre.
        int[] convergeTicks = accelerating(p.convergeBolts(), p.waveEnd(), p.convergeEnd());
        for (int i = 0; i < convergeTicks.length; i++) {
            double t = convergeTicks.length == 1 ? 1 : (double) i / (convergeTicks.length - 1);
            double distance = r * (0.8 - 0.75 * t) * (0.9 + 0.2 * random.nextDouble());
            double angle = random.nextDouble() * Math.PI * 2;
            out.add(new Bolt(convergeTicks[i], Math.cos(angle) * distance, Math.sin(angle) * distance,
                    Bolt.Kind.CONVERGE, random.nextLong(), 1 + random.nextInt(2)));
        }
        // The thunderclap: one channel on the target and a ring snapping in from round the wall cloud.
        double phase = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < p.ringBolts(); i++) {
            double angle = phase + Math.PI * 2 * i / p.ringBolts();
            out.add(new Bolt(p.finale(), Math.cos(angle) * p.wallRadius(), Math.sin(angle) * p.wallRadius(),
                    Bolt.Kind.RING, random.nextLong(), 0));
        }
        out.add(new Bolt(p.finale(), 0, 0, Bolt.Kind.FINALE, random.nextLong(), 3));
        out.sort(Comparator.comparingInt(Bolt::tick));
        return List.copyOf(out);
    }

    /** {@code count} ticks in [start, end) whose gaps shrink linearly to a quarter of the first gap. */
    static int[] accelerating(int count, int start, int end) {
        int[] ticks = new int[count];
        if (count == 1) {
            ticks[0] = start;
            return ticks;
        }
        double[] gaps = new double[count];
        double sum = 0;
        for (int i = 0; i < count; i++) sum += gaps[i] = 4 - 3.0 * i / (count - 1);
        double at = 0, scale = (end - start - 1) / sum;
        for (int i = 0; i < count; i++) {
            ticks[i] = start + (int) Math.round(at);
            at += gaps[i] * scale;
        }
        return ticks;
    }

    private static double[] disc(SplittableRandom random, double radius) {
        double distance = radius * Math.sqrt(random.nextDouble());
        double angle = random.nextDouble() * Math.PI * 2;
        return new double[] {Math.cos(angle) * distance, Math.sin(angle) * distance};
    }

    // ---- Curves over the storm's age, all in [0, 1] and all zero once the storm has cleared. ----

    static double smooth(double x) {
        x = Math.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Growth stops at cancellation. A cloud without a successful cast never has a storm age. */
    public record Cloud(double spread, double wallDrop, double opacity, double darkness) {
        /** The deck, vapour and horizontal spray share the same moving edge. */
        public double radius(StormParams params) { return params.radius() * spread; }

        /** Keep fine spray visible even through the small, translucent initial cloud. */
        public double windStrength() { return Math.sqrt(opacity); }
    }

    public Cloud forming(double elapsed, int duration, double sinceCancel) {
        double progress = Math.clamp(elapsed / duration, 0, 1);
        double fade = 1 - smooth(sinceCancel / params.cancelTicks());
        double width = (0.12 + 0.88 * smooth(progress)) * fade;
        double wall = smooth((progress - 0.25) / 0.75) * fade;
        return new Cloud(width, wall, width * fade, 0.7 * width);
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
        return smooth((age - params.rainStart()) / 40.0) * (1 - smooth((age - params.finale()) / 100.0));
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

    /** 0 until the thunderclap, then 1 when the storm is gone. */
    public double dissolve(double age) {
        return smooth((age - params.finale()) / (double) (params.clearEnd() - params.finale()));
    }

    public boolean hush(double age) {
        return age >= params.convergeEnd() && age < params.finale();
    }

    /** Whether a point at this horizontal distance from a bolt's foot is inside that bolt's damage reach. */
    public boolean reaches(Bolt bolt, double distance) {
        return distance <= (bolt.kind() == Bolt.Kind.FINALE ? params.finaleRadius() : params.hitRadius());
    }

    /** Ticks a replaced cloud takes to break up, the same as the normal clearing. */
    public int retireTicks() { return params.clearEnd() - params.finale(); }

    /**
     * A cloud replaced by its caster's newer cloud stops striking at {@code retiredAt} and fades out over
     * {@link #retireTicks()}. Returns the remaining visibility, 1 for a cloud that was never replaced.
     */
    public double retireFade(double age, int retiredAt) {
        if (retiredAt < 0) return 1;
        return 1 - smooth((age - retiredAt) / retireTicks());
    }

    /** Scorch decals fade out between the end of the storm and {@code scorchEnd}. */
    public double scorch(double ageSinceStrike, double stormAge) {
        if (ageSinceStrike < 0 || stormAge >= params.scorchEnd()) return 0;
        return 1 - smooth((stormAge - params.clearEnd()) / (double) (params.scorchEnd() - params.clearEnd()));
    }
}

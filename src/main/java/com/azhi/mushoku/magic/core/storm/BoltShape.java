package com.azhi.mushoku.magic.core.storm;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The channel of one bolt: a kinked main path from root to foot and a few forks branching down and fading.
 * Kinks come from midpoint displacement at several scales, so the path bends sharply rather than wobbling.
 */
public record BoltShape(List<double[]> main, List<Fork> forks) {
    /** A branch: its points and the index on the main channel it leaves from. */
    public record Fork(int from, List<double[]> points) {}

    public static final int DEPTH = 6; // 65 points on the main channel

    public static BoltShape of(double[] root, double[] foot, long seed, int forkCount) {
        var random = new SplittableRandom(seed);
        double length = distance(root, foot);
        var main = displace(root, foot, DEPTH, 0.22 * length, random);
        var forks = new ArrayList<Fork>();
        for (int i = 0; i < forkCount; i++) {
            int from = 4 + random.nextInt((int) (main.size() * 0.65));
            double[] start = main.get(from);
            double remaining = length * (1 - (double) from / main.size());
            double reach = remaining * (0.25 + 0.2 * random.nextDouble());
            double angle = random.nextDouble() * Math.PI * 2;
            double[] dir = direction(main.get(from), main.get(Math.min(main.size() - 1, from + 4)));
            double spread = 0.55 + 0.35 * random.nextDouble();
            double[] end = {
                    start[0] + (dir[0] * (1 - spread) + Math.cos(angle) * spread) * reach,
                    start[1] + Math.min(-0.35, dir[1]) * reach,
                    start[2] + (dir[2] * (1 - spread) + Math.sin(angle) * spread) * reach};
            forks.add(new Fork(from, displace(start, end, 4, 0.25 * reach, random)));
        }
        return new BoltShape(List.copyOf(main), List.copyOf(forks));
    }

    private static List<double[]> displace(double[] a, double[] b, int depth, double amplitude, SplittableRandom random) {
        var points = new ArrayList<double[]>();
        points.add(a.clone());
        points.add(b.clone());
        double amp = amplitude;
        for (int level = 0; level < depth; level++) {
            var next = new ArrayList<double[]>(points.size() * 2);
            for (int i = 0; i + 1 < points.size(); i++) {
                double[] p = points.get(i), q = points.get(i + 1);
                next.add(p);
                double[] m = {(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2};
                m[0] += (random.nextDouble() * 2 - 1) * amp;
                m[2] += (random.nextDouble() * 2 - 1) * amp;
                m[1] += (random.nextDouble() * 2 - 1) * amp * 0.25;
                next.add(m);
            }
            next.add(points.getLast());
            points = next;
            amp *= 0.5;
        }
        return points;
    }

    private static double distance(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    private static double[] direction(double[] a, double[] b) {
        double d = Math.max(1e-9, distance(a, b));
        return new double[] {(b[0] - a[0]) / d, (b[1] - a[1]) / d, (b[2] - a[2]) / d};
    }

    // ---- Timing of the strokes ----

    /** Ticks the stepped leader takes to creep down before the return stroke. */
    public static final int LEADER = 3;
    /** Ticks the thunderclap's channel is held at full brightness. */
    public static final int FINALE_HOLD = 10;

    /** Fraction of the channel the leader has drawn, 0 before it starts and 1 at the return stroke. */
    public static double leader(Bolt bolt, double age) {
        if (age < bolt.tick() - LEADER) return 0;
        return Math.min(1, (age - (bolt.tick() - LEADER)) / LEADER);
    }

    /** Ticks after the bolt's own tick at which each re-strike fires. */
    public static double[] restrikes(Bolt bolt) {
        var random = new SplittableRandom(bolt.seed() ^ 0x5DEECE66DL);
        double[] at = new double[bolt.restrikes()];
        double t = 0;
        for (int i = 0; i < at.length; i++) at[i] = t += 2.5 + random.nextDouble() * 2.5;
        return at;
    }

    /** Brightness of the channel, 1 at the return stroke, decaying, re-lit by each re-strike. */
    public static double intensity(Bolt bolt, double age) {
        double since = age - bolt.tick();
        if (since < 0) return 0;
        if (bolt.kind() == Bolt.Kind.FINALE) {
            return since < FINALE_HOLD ? 1 : Math.exp(-(since - FINALE_HOLD) / 2.0);
        }
        double value = Math.exp(-since / 1.6);
        for (double t : restrikes(bolt)) if (since >= t) value = Math.max(value, 0.85 * Math.exp(-(since - t) / 1.2));
        return Math.min(1, value);
    }

    /** Ticks after the bolt's tick until the channel has faded out completely. */
    public static double lifetime(Bolt bolt) {
        if (bolt.kind() == Bolt.Kind.FINALE) return FINALE_HOLD + 12;
        double[] r = restrikes(bolt);
        return (r.length == 0 ? 0 : r[r.length - 1]) + 7;
    }
}

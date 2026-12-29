package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import java.util.SplittableRandom;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** World-space offsets in blocks, time in ticks from the end of a straight-up flight. */
public final class FireballBloom {
    public static final int SPARKS = 144;
    public static final int TICKS = 48;
    private static final int[] COLOURS = {
            0xff389e, 0xf65dfb, 0xa86aff, 0x35deff, 0x5affb4, 0xffbd4b, 0xff6495
    };

    private FireballBloom() {}

    public record Spark(Vector reach, double delay, double lifetime, double size, int colour) {
        public Vector position(double age) {
            double t = Math.max(0, age - delay);
            // Air drag rapidly slows the shell. Gravity bends each luminous trail independently.
            return reach.times(1 - Math.exp(-.092 * t)).plus(new Vector(0, -.0034 * t * t, 0));
        }

        public double opacity(double age) {
            double t = age - delay;
            return smooth(t / 1.5) * smooth((lifetime - t) / 14) * Math.exp(-.01 * t);
        }
    }

    /** Stable prefixes let a busy client draw fewer stars without moving the others. */
    public static Spark[] sparks(long seed, int count) {
        var random = new SplittableRandom(seed);
        var sparks = new Spark[count];
        double rotation = random.nextDouble(Math.TAU);
        for (int i = 0; i < count; i++) {
            // Orbital Laser strike.wgsl: debris_angle and the seven ejecta rays of meteor_storm.
            // Interleave the spherical shell with slower, clustered streamers.
            boolean inner = i % 3 == 2;
            double h = random.nextDouble();
            double angle = rotation + (inner
                    ? Math.floor(h * 7) * Math.TAU / 7 + random.nextDouble(-.09, .09)
                    : (i - i / 3) * .381966 * Math.TAU);
            double y = inner ? random.nextDouble(-.82, .91) : 2 * ((i * .754877666 + h * .045) % 1) - 1;
            double horizontal = Math.sqrt(1 - y * y);
            double length = inner ? 4.5 + 4 * h * h : random.nextDouble(9.3, 11.8);
            var reach = new Vector(Math.cos(angle) * horizontal, y, Math.sin(angle) * horizontal).times(length);
            double lag = random.nextDouble();
            double delay = (inner ? 6 : 3) + 3 * lag * lag;
            double lifetime = random.nextDouble(27, TICKS - delay);
            sparks[i] = new Spark(reach, delay, lifetime, random.nextDouble(.34, .62), COLOURS[i % COLOURS.length]);
        }
        return sparks;
    }
}

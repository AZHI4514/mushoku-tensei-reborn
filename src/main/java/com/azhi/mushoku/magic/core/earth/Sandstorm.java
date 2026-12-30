package com.azhi.mushoku.magic.core.earth;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** The same finite cylinder and growth clock drive gameplay and rendering. Units are blocks and ticks. */
public final class Sandstorm {
    public static final int RANGE = 48, RADIUS = 24, HEIGHT = 12, DETECTION = 3;
    public static final int SPREAD = 40, LIFETIME = 960;
    public static final int DELAY = 60, INTERVAL = 40, DAMAGE = 2;
    public static final int MAX_HITS = 1 + (LIFETIME - 1 - DELAY) / INTERVAL;

    private Sandstorm() {}

    public static double radius(double age) {
        return RADIUS * smooth(age / SPREAD);
    }

    public static boolean contains(long age, double x, double y, double z) {
        if (age < 0 || age >= LIFETIME || y < 0 || y > HEIGHT) return false;
        double radius = radius(age);
        return x * x + z * z <= radius * radius;
    }

    /** One clock per cast and target. A gap is a fresh breath, never a refund of past hits. */
    public static final class Exposure {
        private long last = -2;
        private long next;
        private int hits;

        public boolean tick(long age) {
            if (age < 0 || age >= LIFETIME || age <= last || hits >= MAX_HITS) return false;
            if (age != last + 1) next = age + DELAY;
            last = age;
            if (age < next) return false;
            next += INTERVAL;
            hits++;
            return true;
        }
    }
}

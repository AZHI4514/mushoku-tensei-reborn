package com.azhi.mushoku.magic.core;

/** A dense spray. The leading and trailing shards bound the damaging shell. */
public final class Blizzard {
    public static final int RANGE = 12;
    public static final float DAMAGE = 16;
    public static final int FLIGHT = 16;
    public static final int STAGGER = 4;
    public static final int END = FLIGHT + STAGGER;
    public static final int SHARDS = 128;

    private Blizzard() {}

    public static double radius(double age) {
        return RANGE * Math.clamp(age / FLIGHT, 0, 1);
    }

    /** Sweep the whole last step, including both endpoints of the last tick. */
    public static boolean reaches(int tick, double distance) {
        return tick >= 1 && tick <= END && distance <= radius(tick)
                && distance >= radius(tick - 1 - STAGGER);
    }

    // Crystal Bloom's three pushes, adapted from cb_grow. See META-INF/licenses/orbital-laser.txt.
    private static double push(double x) {
        double y = 1 - Math.clamp(x, 0, 1);
        return 1 - y * y * y;
    }

    public static double growth(double progress) {
        return .3 * push(progress / .12) + .4 * push((progress - .18) / .3)
                + .3 * push((progress - .55) / .45);
    }

    public record Shard(double x, double y, double z, double delay, double length, double roll) {}

    /** Golden-angle spacing keeps both the near-horizontal spray and the high pieces evenly distributed. */
    public static Shard shard(int index, double turn) {
        double yaw = index * 2.399963229728653 + turn;
        double vertical = index % 3 == 0 ? (index + 1.0) * 2 / SHARDS - 1 : .12 * Math.sin(index * 2.73);
        double horizontal = Math.sqrt(1 - vertical * vertical);
        double width = .5 + .5 * Math.cos(index * 1.87);
        return new Shard(Math.cos(yaw) * horizontal, vertical, Math.sin(yaw) * horizontal,
                (index * 17 % 31) * STAGGER / 30.0, .33 + .86 * width * width, index * 1.7);
    }
}

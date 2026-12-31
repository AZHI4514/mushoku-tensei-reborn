package com.azhi.mushoku.magic.core;

/** Time is measured in simulation ticks, never wall clock or client render frames. */
public final class Waterfall {
    public static final int DURATION = 480;
    public static final int RANGE = 32;
    public static final int SPREAD = 7;

    private Waterfall() {}

    public static boolean supplying(long now, long start) {
        return now >= start && now - start < DURATION;
    }

    // Orbital Laser tsunami.wgsl ts_puff / ts_boil (MIT). Sample the tallest
    // overlapping cap at two scales for a rolling, irregular breaker.
    private static double puff(double x, double z) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double height = 0;
        for (int u = ix - 1; u <= ix + 1; u++) {
            for (int v = iz - 1; v <= iz + 1; v++) {
                int bits = (u * 8191 + 100003) ^ (v * 131071 + 7);
                bits = (bits ^ (bits >>> 16)) * 0x7feb352d;
                bits = (bits ^ (bits >>> 15)) * 0x846ca68b;
                bits ^= bits >>> 16;
                double a = (bits & 65535) / 65536.0, b = (bits >>> 16) / 65536.0;
                double dx = u + a - x, dz = v + b - z;
                double radius = .5 + .5 * a * b + .25 * b;
                height = Math.max(height, radius * radius - dx * dx - dz * dz);
            }
        }
        return Math.sqrt(height);
    }

    public static double foam(double x, double z) {
        return puff(x, z) + .42 * puff(x * 2.7 + 11.3, z * 2.7 + 4.7);
    }
}

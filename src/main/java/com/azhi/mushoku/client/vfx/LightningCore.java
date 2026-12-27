package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;

/** The cloud-relative centre and radius shared by the volume and its scattered sparks. */
record LightningCore(double y, double radius) {
    static final LightningCore NONE = new LightningCore(0, 0);

    static LightningCore of(StormPlan.Cloud cloud, double convergence, double altitude, double wallDrop) {
        // Grow with the uncompressed deck. During convergence the deck contracts faster than the core.
        double clearance = Math.max(0, altitude - 2);
        double radius = Math.min(cloud.radius(StormParams.LIGHTNING) * (0.28 - 0.17 * convergence),
                clearance * 0.65);
        // Meet the bolt at the original wall height, even while its surroundings thin out.
        double drop = wallDrop * (1.15 * cloud.spread() * (1 - convergence) + convergence);
        return new LightningCore(-Math.min(drop, clearance - radius), radius);
    }

    static StormPlan.Cloud deck(StormPlan.Cloud cloud, double convergence) {
        if (convergence <= 0) return cloud;
        double compact = 1.0 - 0.88 * convergence;
        return new StormPlan.Cloud(cloud.spread() * compact, cloud.wallDrop() * compact,
                cloud.opacity() * (0.78 + 0.22 * compact), cloud.darkness());
    }
}

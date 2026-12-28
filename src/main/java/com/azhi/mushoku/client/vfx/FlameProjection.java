package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.magic.core.CastingPose;

/** Local first-person handoff only. Interpolate the apparent radius with the centre,
 * keeping the globe smaller than a quarter of the camera distance until it clears the hand. */
public record FlameProjection(double worldWeight, double radius) {
    static final double PALM_RADIUS = .23;

    static FlameProjection at(double distance) {
        double weight = CastingPose.smooth(distance * PALM_RADIUS);
        double worldRadius = Math.min(1, distance * PALM_RADIUS);
        return new FlameProjection(weight, PALM_RADIUS + (worldRadius - PALM_RADIUS) * weight);
    }
}

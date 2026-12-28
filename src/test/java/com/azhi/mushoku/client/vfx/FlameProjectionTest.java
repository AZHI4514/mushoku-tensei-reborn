package com.azhi.mushoku.client.vfx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlameProjectionTest {
    @Test void firstSpawnAtTheEyeCannotFillTheScreen() {
        // The first entity packet can be at the camera or 1.5 blocks in front.
        // Sweep partial ticks through the first three updates, including both cases.
        for (int i = 0; i <= 450; ++i) {
            double distance = i / 100.0;
            var view = FlameProjection.at(distance);
            double depth = (1 - view.worldWeight()) + distance * view.worldWeight();
            assertTrue(view.radius() > 0 && view.radius() <= .24 * depth,
                    "Ex-Flame occludes the camera at distance " + distance + ", radius=" + view.radius());
        }
        assertEquals(new FlameProjection(1, 1), FlameProjection.at(4.5));
    }
}

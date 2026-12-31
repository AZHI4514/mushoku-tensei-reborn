package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WaterArrowTest {
    @Test void tipInterpolatesAtRenderTimeWithoutExtendingTheShot() {
        assertEquals(.2, WaterArrow.LENGTH);
        assertEquals(0, WaterArrow.distance(-.1));
        for (int frame = 0; frame <= 80; ++frame) {
            assertEquals(.4 * frame, WaterArrow.distance(frame / 4.0), 1e-12);
        }
        assertEquals(32, WaterArrow.distance(20.25));
    }
}

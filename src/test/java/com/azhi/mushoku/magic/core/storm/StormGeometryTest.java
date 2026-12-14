package com.azhi.mushoku.magic.core.storm;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StormGeometryTest {
    final StormParams p = StormParams.DEFAULT;

    @Test void flatGroundUsesTheSettledHeights() {
        var h = StormGeometry.heights(64, 64, 320, p);
        assertEquals(92, h.base());
        assertEquals(82, h.wall());
        assertEquals(112, h.top());
    }

    @Test void hillsLiftTheWholeCloud() {
        var h = StormGeometry.heights(64, 100, 320, p);
        assertEquals(106, h.base());
        assertEquals(96, h.wall());
        assertEquals(126, h.top());
    }

    @Test void outerRidgeLiftsTheDeckOnlyUpToTheCeiling() {
        // The runtime samples the entire 64-block disc, including a ridge higher than the old top.
        var ridge = StormGeometry.heights(64, 140, 320, p);
        assertEquals(new StormGeometry.Heights(146, 136, 166), ridge);
        assertEquals(new StormGeometry.Heights(296, 286, 316), StormGeometry.heights(64, 315, 320, p));
    }

    @Test void buildLimitCapsTheTop() {
        var h = StormGeometry.heights(300, 300, 320, p);
        assertEquals(316, h.top());
        assertEquals(296, h.base());
        assertEquals(296, h.wall());
    }

    @Test void netherRoofKeepsTheCloudUnderTheBuildLimit() {
        var h = StormGeometry.heights(128, 128, 256, p);
        assertTrue(h.top() <= 252);
    }

    @Test void rangeEndFollowsTheUnitLook() {
        double[] end = StormGeometry.rangeEnd(new double[] {0, 70, 0}, new double[] {0, 0, 2}, 64);
        assertArrayEquals(new double[] {0, 70, 64}, end, 1e-9);
        assertArrayEquals(new double[] {1, 2, 3}, StormGeometry.rangeEnd(new double[] {1, 2, 3}, new double[] {0, 0, 0}, 64));
    }
}

package com.azhi.mushoku.magic.core.storm;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StormGeometryTest {
    final StormParams p = StormParams.DEFAULT;

    @Test void overworldDeckIsEightBlocksBelowVanillaAcrossGroundElevations() {
        var expected = new StormGeometry.Heights(184, 164, 224);
        for (int ground : new int[]{-60, 64, 100, 160}) {
            assertEquals(expected, StormGeometry.heights(ground, ground, 320, true, p));
        }
        assertEquals(expected, StormGeometry.heights(64, 178, 320, true, p));
    }

    @Test void dimensionsWithoutCloudsKeepTerrainRelativePlacement() {
        assertEquals(new StormGeometry.Heights(84, 66, 124), StormGeometry.heights(64, 64, 256, false, p));
        assertEquals(new StormGeometry.Heights(106, 86, 146), StormGeometry.heights(64, 100, 256, false, p));
    }

    @Test void outerRidgeLiftsTheDeckOnlyUpToTheCeiling() {
        var ridge = StormGeometry.heights(64, 179, 320, true, p);
        assertEquals(new StormGeometry.Heights(185, 165, 225), ridge);
        assertEquals(new StormGeometry.Heights(276, 256, 316), StormGeometry.heights(64, 315, 320, true, p));
    }

    @Test void buildLimitCapsTheTop() {
        var h = StormGeometry.heights(300, 300, 320, true, p);
        assertEquals(316, h.top());
        assertEquals(276, h.base());
        assertEquals(276, h.wall());
    }

    @Test void netherRoofKeepsTheCloudUnderTheBuildLimit() {
        var h = StormGeometry.heights(128, 128, 256, false, p);
        assertEquals(new StormGeometry.Heights(148, 130, 188), h);
    }

    @Test void rangeEndFollowsTheUnitLook() {
        double[] end = StormGeometry.rangeEnd(new double[] {0, 70, 0}, new double[] {0, 0, 2}, p.range());
        assertArrayEquals(new double[] {0, 70, 128}, end, 1e-9);
        assertArrayEquals(new double[] {1, 2, 3}, StormGeometry.rangeEnd(new double[] {1, 2, 3}, new double[] {0, 0, 0}, p.range()));
    }
}

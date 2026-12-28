package com.azhi.mushoku.magic.core.earth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EarthMotionTest {
    @Test void platesStaggerOvershootAndSettle() {
        assertEquals(0, EarthMotion.ease(-.5));
        assertTrue(EarthMotion.ease(.5) > 1.07);
        assertEquals(1, EarthMotion.ease(1));
        assertTrue(EarthMotion.lift(.16, 0) > EarthMotion.lift(.16, 1));
        for (double d : new double[]{0, .25, .8, 1}) {
            assertEquals(0, EarthMotion.lift(0, d));
            assertEquals(1, EarthMotion.lift(.999, d), 1e-9);
            for (int i = 0; i <= 100; i++) {
                double h = EarthMotion.lift(i / 100., d);
                assertTrue(h >= 0 && h < 1.04);
            }
        }
    }

    @Test void aSingleThrustStaysWithinVanillaPistonTravel() {
        for (var mode : FortressPlan.Mode.values()) {
            for (var column : FortressPlan.columns(mode)) {
                if (column.roof()) continue;
                var deepest = column.atGround(-2);
                double previous = deepest.motion(0).y();
                for (int tick = 1; tick <= 80; tick++) {
                    double next = deepest.motion(tick / 80.0).y();
                    assertTrue(next - previous <= .51, "Cannot carry a standing entity at tick " + tick);
                    previous = next;
                }
                assertEquals(0, previous);
            }
        }
    }

    @Test void lanceIsAThreeByThreeRectangularColumnWithAFlatLift() {
        int[][] heights = new int[3][3];
        int[] layers = new int[4];
        for (var c : LancePlan.COLUMNS) {
            assertEquals(0, c.bottom());
            assertFalse(c.roof());
            assertTrue(Math.abs(c.x()) <= 1 && Math.abs(c.z()) <= 1);
            assertEquals(0, heights[c.x() + 1][c.z() + 1], "Two columns share a cell");
            heights[c.x() + 1][c.z() + 1] = c.top();
            assertEquals(LancePlan.HEIGHT, c.top(), "Every footprint column must reach the same flat top");
            for (int y = 0; y < c.top(); y++) layers[y]++;
        }
        assertArrayEquals(new int[]{9, 9, 9, 9}, layers, "Earth Lance must leave a 3x3x4 rectangular prism");
        assertArrayEquals(new int[]{4, 4, 4}, heights[0]);
        assertArrayEquals(new int[]{4, 4, 4}, heights[1]);
        assertArrayEquals(new int[]{4, 4, 4}, heights[2]);
    }

    @Test void lanceNeverDropsOrPausesBetweenThrusts() {
        for (var c : LancePlan.COLUMNS) {
            assertEquals(0, LancePlan.lift(c, -1));
            assertEquals(c.top(), LancePlan.lift(c, 1));
            assertEquals(c.top(), LancePlan.lift(c, 2));
            double previous = 0;
            for (int frame = 1; frame <= LancePlan.TICKS * 10; frame++) {
                double height = LancePlan.lift(c, frame / (10.0 * LancePlan.TICKS));
                assertTrue(height > previous && height - previous < .051);
                previous = height;
            }
        }
    }

    @Test void dustExpandsBeyondTheLastHeaveThenClears() {
        for (int duration : new int[]{LancePlan.TICKS, 40, 80, 120, 240}) {
            assertEquals(0, EarthMotion.dust(0, duration).force());
            var stop = EarthMotion.dust(duration, duration);
            var late = EarthMotion.dust(duration + 18, duration);
            assertTrue(stop.force() > late.force() && late.force() > 0);
            assertTrue(late.front() > stop.front() && late.haze() > stop.haze());
            var gone = EarthMotion.dust(duration + EarthMotion.DUST_TICKS, duration);
            assertEquals(0, gone.force());
            assertEquals(0, gone.haze());
        }
    }
}

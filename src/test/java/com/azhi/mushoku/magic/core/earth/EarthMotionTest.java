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

    @Test void dustExpandsBeyondTheLastHeaveThenClears() {
        for (int duration : new int[]{40, 80, 120, 240}) {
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

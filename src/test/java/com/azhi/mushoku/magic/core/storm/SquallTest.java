package com.azhi.mushoku.magic.core.storm;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SquallTest {
    private final StormParams p = StormParams.SQUALL;
    private final StormPlan plan = new StormPlan(130, p);

    @Test void everyWetTickAndNoStrikeAtAnyAge() {
        assertEquals(0, p.totalBolts());
        assertEquals(0, p.damage());
        assertTrue(plan.bolts().isEmpty());
        int wet = 0;
        for (int age = -1; age <= p.clearEnd() + 1; ++age) {
            boolean raining = age >= 0 && age < 720;
            assertEquals(raining, plan.rainsAt(age, -1, 0, 0), "rain at tick " + age);
            assertEquals(raining ? 1 : 0, plan.rain(age + .999));
            if (plan.rain(age) > 0) wet++;
            assertTrue(plan.at(age).isEmpty());
            assertTrue(plan.visible(age, 20).isEmpty());
            assertFalse(plan.hush(age));
            assertEquals(0, plan.convergence(age));
            assertEquals(0, plan.shake(age, 0));
            assertEquals(0, plan.scorch(age, age));
            assertEquals(0, plan.gust(age));
        }
        assertEquals(720, wet);
        assertEquals(1, plan.spread(720));
        assertTrue(plan.spread(730) < 1 && plan.spread(730) > 0);
        assertEquals(0, plan.spread(p.clearEnd()));
    }

    @Test void topFloorIsStillBelowTheLocalRainCloud() {
        var heights = StormGeometry.heights(319, 320, 320, true, p);
        assertTrue(heights.base() > 320, "Open roof lies above Squall: " + heights);
        assertTrue(heights.wall() > 320);
        assertEquals(28, StormGeometry.heights(0, 0, 320, true, p).base());
    }

    @Test void openCircleIsIndependentOfTheViewersDistance() {
        assertEquals(64, p.range());
        assertEquals(48, p.radius());
        assertTrue(plan.rainsAt(0, -1, 47.999, 0));
        assertFalse(plan.rainsAt(0, -1, -48, 0));
        assertFalse(plan.rainsAt(719, -1, 34, 34));
        assertTrue(plan.visibility(65) > 0);
    }

    @Test void formingAndInterruptedCloudsAreDryInAllThreeModes() {
        for (var mode : ChantMode.values()) {
            int ticks = mode.timing(Spell.Rank.ADVANCED).chantTicks();
            double last = 0;
            for (int tick = 0; tick <= ticks; tick++) {
                var cloud = plan.forming(tick, ticks, 0);
                assertTrue(cloud.spread() >= last);
                last = cloud.spread();
                assertEquals(0, plan.formingRain(tick, ticks, 0));
                assertEquals(0, plan.formingRain(tick, ticks, 1));
                assertEquals(0, plan.forming(tick, ticks, p.cancelTicks()).opacity());
            }
            assertEquals(1, last);
            var frame = plan.activationFrame(8, ticks, 0, -1, 0);
            assertEquals(p.radius(), frame.rainRadius(p));
            assertEquals(0, frame.condensation());
        }
    }

    @Test void anotherCloudKeepsItsOwnClockAfterRainAndAfterDispersal() {
        var thunder = new StormPlan(130, StormParams.DEFAULT);
        int offset = 280;
        for (int age : new int[]{719, 720, p.clearEnd(), offset + 560}) {
            assertEquals(age < 720, plan.rainsAt(age, -1, 0, 0));
            assertTrue(thunder.rainsAt(age - offset, -1, 0, 0));
            assertEquals(age - offset == 560 ? 1 : 0, thunder.at(age - offset).size());
        }
        assertEquals(0, thunder.rain(960));
    }
}

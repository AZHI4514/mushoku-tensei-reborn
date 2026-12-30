package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LightningCoreTest {
    private final StormPlan plan = new StormPlan(4514, StormParams.LIGHTNING);

    @Test void coreGrowsDuringChantAndFadesOnCancel() {
        double previous = 0;
        for (int tick = 0; tick <= 600; tick++) {
            var core = LightningCore.of(plan.forming(tick, 600, 0), plan.convergence(-1), 120, 12);
            assertTrue(core.radius() > previous);
            assertTrue(core.y() < 0);
            previous = core.radius();
        }
        assertEquals(LightningCore.of(plan.forming(600, 600, 0), 0, 120, 12),
                LightningCore.of(plan.active(0, -1), 0, 120, 12));
        assertEquals(0, LightningCore.of(plan.forming(300, 600, 100), 0, 120, 12).radius());
    }

    @Test void coreFitsInsideDeckHorizontallyAndReachesStrikeOrigin() {
        var p = plan.params();
        double previous = Double.POSITIVE_INFINITY;
        for (int tick = p.convergeEnd(); tick <= p.clearEnd(); tick++) {
            var cloud = plan.active(tick, -1);
            double convergence = plan.convergence(tick);
            var core = LightningCore.of(cloud, convergence, 120, p.wallDrop());
            var deck = LightningCore.deck(cloud, convergence);
            assertTrue(core.radius() <= deck.radius(p));
            if (tick <= p.finale() || tick > p.clearEnd() - p.fadeTicks()) {
                assertTrue(core.radius() < previous);
            } else if (tick <= p.finale() + 20) {
                assertTrue(core.radius() > previous);
            } else {
                assertEquals(previous, core.radius());
                assertEquals(p.radius(), deck.radius(p));
            }
            if (tick == p.finale()) {
                assertEquals(-p.wallDrop(), core.y());
                assertTrue(core.radius() > 0.8 * deck.radius(p));
            }
            previous = core.radius();
        }
        assertEquals(0, previous);
    }

    @Test void coreRespectsLowTerrainClearance() {
        for (double altitude : new double[]{4, 20, 120, 244}) {
            var core = LightningCore.of(plan.active(0, -1), 0, altitude, Math.min(12, altitude - 2));
            assertTrue(core.radius() > 0);
            assertTrue(altitude + core.y() - core.radius() >= 2 - 1e-9);
        }
    }
}

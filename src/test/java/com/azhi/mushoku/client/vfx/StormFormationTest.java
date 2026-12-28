package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StormFormationTest {
    @Test void bothReleaseWindowsGrowFromTheLastChantFrameAtEveryValidTick() {
        for (var params : List.of(StormParams.DEFAULT, StormParams.LIGHTNING)) {
            var rank = params == StormParams.DEFAULT ? Spell.Rank.SAINT : Spell.Rank.KING;
            var plan = new StormPlan(4514, params);
            int silent = ChantMode.SILENT.timing(rank).chantTicks();
            for (var mode : List.of(ChantMode.FULL, ChantMode.SHORTENED)) {
                var next = mode == ChantMode.FULL ? ChantMode.SHORTENED : ChantMode.SILENT;
                int duration = mode.timing(rank).chantTicks();
                int start = next.timing(rank).chantTicks();
                for (int release = start; release < start + ChantPlan.WINDOW_TICKS; release++) {
                    String label = rank + " " + mode + " release " + release;
                    var prev = plan.forming(release, duration, 0);
                    var first = plan.activationFrame(release, duration, 0, -1, 0);
                    assertEquals(prev, first.cloud(), label + " snapped at release");
                    assertEquals(plan.formingRain(release, duration, 0), first.condensation(), label);
                    assertTrue(prev.spread() > .25 && prev.spread() < .6, label + " missing partial cloud");
                    for (int i = 1; i <= silent * 4; i++) {
                        double age = i / 4.0;
                        var frame = plan.activationFrame(release + age, duration, age, -1, age);
                        var cloud = frame.cloud();
                        assertTrue(cloud.spread() > prev.spread() && cloud.spread() - prev.spread() < .04, label);
                        assertTrue(cloud.wallDrop() >= prev.wallDrop() && cloud.wallDrop() - prev.wallDrop() < .05, label);
                        assertEquals(cloud.radius(params), frame.rainRadius(params), label);
                        assertEquals(cloud.spread(), cloud.opacity(), label);
                        assertEquals(.7 * cloud.spread(), cloud.darkness(), label);
                        if (params == StormParams.LIGHTNING) {
                            var before = LightningCore.of(prev, 0, 120, params.wallDrop());
                            var core = LightningCore.of(cloud, 0, 120, params.wallDrop());
                            assertTrue(core.radius() > before.radius() && core.radius() - before.radius() < 1, label);
                        }
                        prev = cloud;
                    }
                    assertEquals(plan.active(silent, -1), prev, label);
                }
            }
        }
    }

    @Test void serverTimeCorrectionsCannotReverseOrSkipTheGrowingCloud() {
        // Two renders around a one-tick correction during an actual early release.
        var plan = new StormPlan(4514, StormParams.DEFAULT);
        for (long serverElapsed : new long[]{19, 21}) {
            var clock = new StormClock(19);
            double before = clock.elapsed(.84f);
            var last = plan.activationFrame(before, 160, before - 12, -1, before - 12.36);
            clock.tick(serverElapsed);
            double after = clock.elapsed(.06f);
            var next = plan.activationFrame(after, 160, serverElapsed - 12 + .06, -1, after - 12.36);
            double change = next.cloud().spread() - last.cloud().spread();
            assertTrue(change > 0 && change < .03, "cloud jumped on time sync by " + change);
            for (int i = 1; i <= 30; i++) {
                double boundary = clock.elapsed(1);
                clock.tick(serverElapsed + i);
                assertEquals(boundary, clock.elapsed(0));
                assertEquals(1, clock.elapsed(1) - boundary, .101);
            }
            assertEquals(serverElapsed + 30, clock.elapsed(0), .01);
        }
    }

    @Test void evenLateConfirmationPicksUpTheCurrentFrameWithoutSkippingToRain() {
        for (var params : List.of(StormParams.DEFAULT, StormParams.LIGHTNING)) {
            var rank = params == StormParams.DEFAULT ? Spell.Rank.SAINT : Spell.Rank.KING;
            var plan = new StormPlan(4514, params);
            int duration = ChantMode.SHORTENED.timing(rank).chantTicks();
            int release = ChantMode.SILENT.timing(rank).chantTicks();
            for (double lag : new double[] {3.75, params.rainStart() - release / 2, params.rainStart()}) {
                var preview = plan.forming(release + lag, duration, 0);
                var first = plan.activationFrame(release + lag, duration, lag, -1, 0);
                String label = rank + " confirmation " + lag + " ticks late";
                assertEquals(preview, first.cloud(), label);
                assertEquals(0, first.activation(), label);
                assertEquals(plan.formingRain(release + lag, duration, 0), first.condensation(), label);
                var mid = plan.activationFrame(release + lag + 1.0, duration, lag + 1.0, -1, 1);
                assertTrue(mid.cloud().spread() > preview.spread() && mid.cloud().spread() < 1, label);
                var end = plan.activationFrame(2 * release + lag, duration, release + lag, -1, release);
                assertEquals(plan.active(release + lag, -1), end.cloud(), label);
                assertEquals(1, end.activation(), label);
            }
        }
    }

    @Test void automaticCastsGrowBetweenTicksAndLateObserversSeeTheEstablishedStorm() {
        for (var params : List.of(StormParams.DEFAULT, StormParams.LIGHTNING)) {
            var plan = new StormPlan(4514, params);
            var rank = params == StormParams.DEFAULT ? Spell.Rank.SAINT : Spell.Rank.KING;
            for (var mode : ChantMode.values()) {
                int duration = mode.timing(rank).chantTicks();
                double previous = plan.forming(0, duration, 0).spread();
                for (int i = 1; i <= duration * 4; i++) {
                    double spread = plan.forming(i / 4.0, duration, 0).spread();
                    assertTrue(spread > previous && spread - previous < .04, rank + " " + mode);
                    previous = spread;
                }
                assertEquals(plan.active(0, -1), plan.activationFrame(duration, duration, 0, -1, 0).cloud());
                for (int age : new int[]{params.rainStart(), params.finale(), params.clearEnd()}) {
                    var frame = plan.activationFrame(duration + age, duration, age, -1, age);
                    assertEquals(plan.active(age, -1), frame.cloud());
                    assertEquals(0, frame.condensation());
                }
            }
            assertEquals(plan.active(0, -1), plan.activationFrame(0, 0, 0, -1, 0).cloud());
        }
    }
}

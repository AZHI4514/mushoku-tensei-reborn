package com.azhi.mushoku.magic.core.storm;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StormPlanTest {
    final StormParams p = StormParams.DEFAULT;

    @Test void rainExposureTracksOnlyTheFallingCurtainInBothStorms() {
        for (var profile : new StormParams[]{StormParams.DEFAULT, StormParams.LIGHTNING}) {
            var plan = new StormPlan(4514, profile);
            int first = profile.rainStart() + 1;
            int end = profile.clearEnd();
            double radius = profile.radius();
            assertFalse(plan.rainsAt(-1, -1, 0, 0));
            assertFalse(plan.rainsAt(first - 1, -1, 0, 0));
            assertTrue(plan.rainsAt(first, -1, -radius + 0.01, 0));
            assertFalse(plan.rainsAt(first, -1, 0, radius));
            assertFalse(plan.rainsAt(first, -1, radius * 0.8, -radius * 0.8));
            assertTrue(plan.rainsAt(end - 1, -1, 0, 0));
            assertFalse(plan.rainsAt(end, -1, 0, 0));
            int retiredEnd = first + plan.retireTicks();
            assertTrue(plan.rainsAt(retiredEnd - 1, first, 0, 0));
            assertFalse(plan.rainsAt(retiredEnd, first, 0, 0));
        }
    }

    @Test void eachStormHasOneStrikeAndUninterruptedRainUntilClearance() {
        for (var profile : new StormParams[]{StormParams.DEFAULT, StormParams.LIGHTNING}) {
            var plan = new StormPlan(42, profile);
            int end = profile.clearEnd();
            int strike = profile == StormParams.DEFAULT ? 560 : 80;
            int hits = 0;
            for (int t = 0; t <= end; t++) {
                hits += plan.at(t).size();
                if (t > profile.rainStart() && t < end) {
                    assertTrue(plan.rainsAt(t, -1, 1, 1), "Rain stopped at tick " + t + " before " + end);
                    assertTrue(plan.spread(t) > 0, "Cloud gone before rain at tick " + t);
                }
            }
            assertEquals(1, hits);
            assertEquals(1, plan.at(strike).size());
            if (profile == StormParams.DEFAULT) assertEquals(0, plan.convergence(strike + 20));
            assertEquals(1, plan.spread(end - profile.fadeTicks()));
            assertEquals(1, plan.rain(end - profile.fadeTicks()));
            assertEquals(0, plan.rain(end));
            assertEquals(0, plan.spread(end));
        }
    }

    @Test void observersCanLookBackAtRainBeyondTheCloudFootprint() {
        var plan = new StormPlan(4514, p);
        double edge = p.radius();
        assertEquals(1, plan.visibility(edge - 1));
        assertEquals(1, plan.visibility(edge));
        assertEquals(1, plan.visibility(edge + 1), 0.0001);
        assertTrue(plan.visibility(edge + 128) > 0);
        assertTrue(plan.visibility(edge + 128) < plan.visibility(edge + 1));
        assertEquals(0, plan.visibility(edge * 2.2));
        assertEquals(edge, plan.active(200, -1).radius(p));
        assertEquals(1, plan.rain(200));
    }

    @Test void windAndVapourGrowWithTheDeckBeforeRainAndStrikes() {
        var plan = new StormPlan(4514, p);
        var start = plan.forming(0, 400, 0);
        assertEquals(30.72, start.radius(p), 1e-9);
        assertTrue(start.windStrength() > 0);
        var half = plan.forming(200, 400, 0);
        assertEquals(143.36, half.radius(p), 1e-9);
        assertTrue(half.windStrength() > start.windStrength());
        assertTrue(plan.forming(200.5, 400, 0).radius(p) > half.radius(p));
        assertEquals(plan.forming(400, 400, 0), plan.active(0, -1));
        for (int age = 0; age <= p.rainStart(); age++) {
            var cloud = plan.active(age, -1);
            assertEquals(p.radius(), cloud.radius(p));
            assertEquals(1, cloud.windStrength());
            assertEquals(0, plan.rain(age));
            assertTrue(plan.at(age).isEmpty());
        }
        assertTrue(plan.rain(81) > 0);
        assertTrue(plan.at(p.finale() - 1).isEmpty());
        assertFalse(plan.at(p.finale()).isEmpty());
    }

    @Test void windAndVapourRecedeFromTheInterruptedFootprint() {
        var plan = new StormPlan(4514, p);
        var interrupted = plan.forming(200, 400, 0);
        var fading = plan.forming(200, 400, 60);
        assertEquals(interrupted.radius(p) / 2, fading.radius(p), 1e-9);
        assertTrue(fading.windStrength() > 0 && fading.windStrength() < interrupted.windStrength());
        var gone = plan.forming(200, 400, p.cancelTicks());
        assertEquals(0, gone.radius(p));
        assertEquals(0, gone.windStrength());
        assertEquals(0, plan.rain(-1));
        assertTrue(plan.at(-1).isEmpty());
    }

    @Test void rainFallsAtConstantSpeedAcrossGusts() {
        var plan = new StormPlan(4514, p);
        for (int age : new int[]{-1, 0, 80, 960, 1200})
            assertEquals(0, plan.rain(age));
        assertEquals(0.5, plan.rain(100));
        assertEquals(0, plan.rainFall(80));
        for (int age = 80; age < 960; age++)
            assertEquals(0.4, plan.rainFall(age + 0.5) - plan.rainFall(age), 1e-9);
    }

    @Test void formingCondensationIsSmallAndFadesOnCancel() {
        var plan = new StormPlan(4514, p);
        double first = plan.formingRain(0, 400, 0);
        double middle = plan.formingRain(200, 400, 0);
        double end = plan.formingRain(400, 400, 0);
        assertTrue(first > 0 && first < 0.03);
        assertTrue(first < middle && middle < end);
        assertTrue(plan.formingRain(200, 400, p.cancelTicks()) < 1e-9);
        assertEquals(0, plan.rain(0));
        assertEquals(0, plan.rain(p.rainStart()));
    }

    @Test void vapourExpandsContinuouslyBeforeLeavesCanLift() {
        var plan = new StormPlan(4514, p);
        var previous = plan.forming(0, 400, 0);
        assertTrue(previous.windStrength() > 0);
        for (int tick = 1; tick <= 400; tick++) {
            var cloud = plan.forming(tick, 400, 0);
            assertTrue(cloud.radius(p) > previous.radius(p));
            assertTrue(cloud.windStrength() > previous.windStrength());
            assertEquals(0, plan.gust(tick - 400.5));
            previous = cloud;
        }
        assertEquals(previous, plan.active(0, -1));
        assertEquals(0, plan.active(p.clearEnd(), -1).windStrength());
        assertEquals(0, plan.active(200 + plan.retireTicks(), 200).windStrength());
    }

    @Test void completedStormLiftsLeavesBeforeRainStarts() {
        var plan = new StormPlan(4514, p);
        assertEquals(0, plan.gust(-0.01));
        assertEquals(1, plan.gust(0));
        assertEquals(1, plan.gust(p.rainStart() - 1));
        assertEquals(1, plan.gust(p.finale()));
        assertEquals(0.5, plan.gust(p.clearEnd() - p.fadeTicks() / 2.0));
        assertEquals(0, plan.gust(p.clearEnd()));
    }

    @Test void groundFlowTranslatesWithoutTurningWithTheDeck() {
        assertEquals(0, StormWind.heading(0));
        assertEquals(Math.PI / 2, StormWind.heading(1024));
        for (long seed : new long[]{0, 4514, -1, 2048}) {
            double heading = StormWind.heading(seed);
            assertEquals(heading, StormWind.heading(seed + 4096));
            var previous = StormWind.at(seed, 399);
            for (int tick = 400; tick <= 400 + p.clearEnd(); tick++) {
                var wind = StormWind.at(seed, tick);
                assertEquals(heading, wind.windTurn() - wind.travel() / 80, 1e-9);
                assertTrue(wind.travel() > previous.travel());
                previous = wind;
            }
        }
    }

    @Test void gustsAndBothVapourLayersKeepTheDeckDirectionAcrossActivation() {
        for (long seed : new long[]{0, 4514, -1, 2048}) {
            for (int tick = 0; tick <= 400 + p.clearEnd(); tick++) {
                var wind = StormWind.at(seed, tick);
                var next = StormWind.at(seed, tick + .001);
                assertEquals(tick / 20.0 * .041, wind.deckTurn(), 1e-9);
                assertTrue(next.deckTurn() > wind.deckTurn());
                assertTrue(next.billowTurn() > wind.billowTurn());
                assertTrue(next.trailTurn() > wind.trailTurn());
                assertTrue(next.windTurn() > wind.windTurn());
                assertEquals(wind.speed(), (next.travel() - wind.travel()) * 20000, .001);
                assertEquals(wind.speed(), (next.windTurn() - wind.windTurn()) * 20000 * 80, .001);
            }
        }
    }

    @Test void sameSeedSamePlanDifferentSeedDifferentPlan() {
        assertEquals(StormPlan.bolts(4514, p), StormPlan.bolts(4514, p));
        assertNotEquals(StormPlan.bolts(4514, p), StormPlan.bolts(4515, p));
    }

    @Test void settledParameters() {
        assertEquals(256, p.radius());
        assertEquals(128, p.range());
        assertEquals(11, p.wallRadius());
        assertEquals(80, p.rainStart());
        assertEquals(560, p.finale());
        assertEquals(38f, p.damage());
        assertEquals(6, p.finaleRadius());
        assertEquals(960, p.clearEnd());
        assertEquals(1, p.totalBolts());
    }

    @Test void lightningUsesTheKingRankProfile() {
        var lightning = StormParams.LIGHTNING;
        assertEquals(96, lightning.radius());
        assertEquals(100, lightning.cancelTicks());
        assertEquals(24, lightning.rainStart());
        assertEquals(60, lightning.convergeEnd());
        assertEquals(80, lightning.finale());
        assertEquals(60, lightning.fadeTicks());
        assertEquals(140, lightning.clearEnd());
        assertEquals(60f, lightning.damage());
        assertEquals(12, lightning.finaleRadius());
        assertEquals(24, lightning.explosionRadius());
        var plan = new StormPlan(4514, lightning);
        assertEquals(1, plan.at(lightning.finale()).size());
        assertTrue(plan.at(lightning.finale() - 1).isEmpty());
        assertTrue(plan.rain(lightning.rainStart() + 1) > 0);
        assertEquals(0, plan.rain(lightning.clearEnd()));
    }

    @Test void lightningFadesImmediatelyAfterTheBoltAndClearsInThreeSeconds() {
        var plan = new StormPlan(4514, StormParams.LIGHTNING);
        assertEquals(1, plan.spread(80));
        assertEquals(1, plan.rain(80));
        double previous = 1;
        for (int tick = 81; tick < 140; tick++) {
            var cloud = plan.active(tick, -1);
            assertTrue(cloud.spread() > 0 && cloud.spread() < previous,
                    "Lightning must fade on every tick after impact, failed at S+" + tick);
            assertEquals(cloud.spread(), cloud.opacity());
            assertEquals(cloud.spread(), plan.rain(tick));
            assertEquals(cloud.spread(), plan.gust(tick));
            assertEquals(0.7 * cloud.spread(), cloud.darkness(), 1e-9);
            assertTrue(plan.rainsAt(tick, -1, 0, 0));
            previous = cloud.spread();
        }
        assertEquals(0.5, plan.rain(110));
        assertEquals(new StormPlan.Cloud(0, 0, 0, 0), plan.active(140, -1));
        assertEquals(0, plan.rain(140));
        assertFalse(plan.rainsAt(140, -1, 0, 0));
        assertEquals(1, plan.scorch(60, 140));
        assertEquals(0.5, plan.scorch(140, 220));
        assertEquals(0, plan.scorch(220, 300));
    }

    @Test void onlyTheFinaleLightningIsScheduled() {
        for (long seed : new long[]{0, 4514, -1, Long.MAX_VALUE}) {
            var plan = new StormPlan(seed, p);
            var finale = plan.finale();
            assertEquals(1, plan.bolts().size());
            assertEquals(Bolt.Kind.FINALE, finale.kind());
            assertEquals(p.finale(), finale.tick());
            assertEquals(0, finale.distance());
            assertEquals(0, finale.restrikes());
            assertEquals(1, plan.at(p.finale()).size());
            assertTrue(plan.visible(p.finale() - 0.01, 12).isEmpty());
        }
    }

    @Test void convergenceIsSilentUntilTheImpactAndShakeDecays() {
        var plan = new StormPlan(4514, p);
        assertEquals(0, plan.convergence(p.convergeEnd()));
        assertEquals(0.5, plan.convergence(550));
        assertEquals(1, plan.convergence(p.finale()));
        assertEquals(0, plan.shake(p.finale() - 0.01, 0));
        assertTrue(plan.shake(p.finale(), 0) > plan.shake(p.finale() + 5, 0));
        assertTrue(plan.shake(p.finale() + 5, 0) > plan.shake(p.finale() + 5, p.range()));
        assertTrue(plan.shake(p.finale() + 5, p.range()) > 0);
        assertEquals(0, plan.shake(p.finale() + 20, 0));
        assertEquals(0, plan.shake(p.finale(), 150));
    }

    @Test void curvesStayInRangeAndEndAtZero() {
        var plan = new StormPlan(4514, p);
        for (int age = -10; age < 1400; age++) {
            for (double v : new double[] {plan.spread(age), plan.active(age, -1).wallDrop(), plan.rain(age), plan.darkness(age), plan.dissolve(age)})
                assertTrue(v >= 0 && v <= 1, "age " + age + " value " + v);
        }
        assertEquals(1, plan.spread(0));
        assertEquals(1, plan.spread(120), 1e-9);
        assertEquals(0, plan.rain(79));
        assertTrue(plan.rain(200) > 0.99);
        assertTrue(plan.darkness(550) > plan.darkness(500), "hush is not darker");
        assertEquals(1, plan.spread(560), 1e-9);
        for (int age : new int[] {960, 1200, 2000}) {
            assertEquals(0, plan.spread(age));
            assertEquals(0, plan.active(age, -1).wallDrop());
            assertEquals(0, plan.rain(age));
            assertEquals(0, plan.darkness(age));
        }
        assertEquals(1, plan.dissolve(960), 1e-9);
        assertTrue(plan.scorch(10, 700) > 0.9);
        assertEquals(0, plan.scorch(10, 1280));
    }

    @Test void formingCloudContinuesIntoTheStormOrFadesFromItsActualSize() {
        var plan = new StormPlan(4514, p);
        assertEquals(120, p.cancelTicks());
        assertTrue(plan.forming(0, 400, 0).spread() > 0);
        assertEquals(plan.active(0, -1), plan.forming(400, 400, 0));
        assertEquals(plan.forming(399, 400, 0).spread(), plan.spread(0), 0.0001);
        for (int stop : new int[]{1, 200, 399}) {
            var last = plan.forming(stop, 400, 0);
            for (int x = 1; x <= 120; x++) {
                var now = plan.forming(stop, 400, x);
                assertTrue(now.spread() <= last.spread() && now.wallDrop() <= last.wallDrop());
                assertTrue(now.opacity() <= last.opacity() && now.darkness() <= last.darkness());
                last = now;
            }
            assertEquals(new StormPlan.Cloud(0, 0, 0, 0), last);
        }
        assertEquals(0, plan.rain(-1));
        assertEquals(0, plan.rain(80));
        assertEquals(p.finale(), plan.bolts().getFirst().tick());
    }

    @Test void damageReach() {
        var plan = new StormPlan(1, p);
        var other = new Bolt(100, 0, 0, Bolt.Kind.FLURRY, 0, 0);
        var finale = new Bolt(p.finale(), 0, 0, Bolt.Kind.FINALE, 0, 0);
        assertFalse(plan.reaches(other, 0));
        assertTrue(plan.reaches(finale, p.finaleRadius()));
        assertFalse(plan.reaches(finale, p.finaleRadius() + .01));
    }

    @Test void atAndVisible() {
        var plan = new StormPlan(4514, p);
        assertEquals(1, java.util.stream.IntStream.range(0, p.clearEnd()).map(t -> plan.at(t).size()).sum());
        assertEquals(1, plan.at(p.finale()).size());
        assertEquals(1, plan.visible(p.finale() + 1, 12).size());
        assertTrue(plan.visible(5, 12).isEmpty());
    }
}

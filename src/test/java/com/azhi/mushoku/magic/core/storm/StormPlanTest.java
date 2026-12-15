package com.azhi.mushoku.magic.core.storm;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StormPlanTest {
    final StormParams p = StormParams.DEFAULT;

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
        assertFalse(plan.at(100).isEmpty());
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
        for (int age : new int[]{-1, 0, 80, 660, 680})
            assertEquals(0, plan.rain(age));
        assertEquals(0.5, plan.rain(100));
        assertEquals(0, plan.rainFall(80));
        for (int age = 80; age < 660; age++)
            assertEquals(0.4, plan.rainFall(age + 0.5) - plan.rainFall(age), 1e-9);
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
        assertEquals(128, p.targetRadius());
        assertEquals(128, p.range());
        assertEquals(11, p.wallRadius());
        assertEquals(100, p.flurryStart());
        assertEquals(560, p.finale());
        assertEquals(40f, p.damage());
        assertEquals(680, p.clearEnd());
        assertEquals(61, p.totalBolts());
    }

    @Test void flurryAndWavesAreCountedOrderedAndInsideTheDeck() {
        for (long seed : new long[] {1, 4514, -77, Long.MAX_VALUE}) {
            var bolts = StormPlan.bolts(seed, p);
            assertEquals(61, bolts.size());
            for (int i = 1; i < bolts.size(); i++) assertTrue(bolts.get(i - 1).tick() <= bolts.get(i).tick());
            assertEquals(12, count(bolts, Bolt.Kind.FLURRY));
            assertEquals(30, count(bolts, Bolt.Kind.WAVE));
            assertEquals(10, count(bolts, Bolt.Kind.CONVERGE));
            assertEquals(8, count(bolts, Bolt.Kind.RING));
            assertEquals(1, count(bolts, Bolt.Kind.FINALE));
            for (var bolt : bolts) {
                assertTrue(bolt.distance() <= p.targetRadius(), "outside the target area: " + bolt);
                assertTrue(bolt.restrikes() >= 0 && bolt.restrikes() <= 3);
            }
            bolts.stream().filter(b -> b.kind() == Bolt.Kind.FLURRY)
                    .forEach(b -> assertTrue(b.tick() >= p.flurryStart() && b.tick() < p.flurryEnd()));
            bolts.stream().filter(b -> b.kind() == Bolt.Kind.WAVE)
                    .forEach(b -> assertTrue(b.tick() >= p.flurryEnd() && b.tick() < p.waveEnd()));
        }
    }

    @Test void flurryGapsShrink() {
        int[] ticks = StormPlan.accelerating(12, 100, 300);
        assertEquals(100, ticks[0]);
        assertTrue(ticks[11] < 300);
        int first = ticks[1] - ticks[0], last = ticks[11] - ticks[10];
        assertTrue(first >= 3 * last, first + " vs " + last);
    }

    @Test void wavesStrikeTwoToFourAtOnce() {
        var waves = StormPlan.bolts(4514, p).stream().filter(b -> b.kind() == Bolt.Kind.WAVE).toList();
        // Bolts of one batch land within three ticks of each other.
        int batches = 1;
        for (int i = 1; i < waves.size(); i++) if (waves.get(i).tick() - waves.get(i - 1).tick() > 2) batches++;
        assertTrue(batches >= 30 / 4 && batches <= 30 / 2, "batches " + batches);
    }

    @Test void convergenceDrawsInThenHushThenTheThunderclap() {
        for (long seed : new long[] {3, 4514, 99999}) {
            var bolts = StormPlan.bolts(seed, p);
            var converge = bolts.stream().filter(b -> b.kind() == Bolt.Kind.CONVERGE).toList();
            assertTrue(converge.getFirst().distance() > 5 * converge.getLast().distance());
            for (int i = 1; i < converge.size(); i++)
                assertTrue(converge.get(i).distance() < converge.get(i - 1).distance() * 1.25, "not drawing in");
            converge.forEach(b -> assertTrue(b.tick() >= p.waveEnd() && b.tick() < p.convergeEnd()));
            assertTrue(bolts.stream().noneMatch(b -> b.tick() >= p.convergeEnd() && b.tick() < p.finale()), "hush has bolts");
            var finale = bolts.stream().filter(b -> b.kind() == Bolt.Kind.FINALE).findFirst().orElseThrow();
            assertEquals(p.finale(), finale.tick());
            assertEquals(0, finale.dx());
            assertEquals(0, finale.dz());
            var ring = bolts.stream().filter(b -> b.kind() == Bolt.Kind.RING).toList();
            double[] angles = ring.stream().mapToDouble(b -> Math.atan2(b.dz(), b.dx())).sorted().toArray();
            for (int i = 0; i < angles.length; i++) {
                double gap = (i + 1 < angles.length ? angles[i + 1] : angles[0] + 2 * Math.PI) - angles[i];
                assertEquals(2 * Math.PI / 8, gap, 1e-9);
            }
            ring.forEach(b -> {
                assertEquals(p.finale(), b.tick());
                assertEquals(p.wallRadius(), b.distance(), 1e-9);
            });
        }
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
        for (int age : new int[] {680, 700, 2000}) {
            assertEquals(0, plan.spread(age));
            assertEquals(0, plan.active(age, -1).wallDrop());
            assertEquals(0, plan.rain(age));
            assertEquals(0, plan.darkness(age));
        }
        assertEquals(1, plan.dissolve(680), 1e-9);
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
        assertEquals(100, plan.bolts().getFirst().tick());
    }

    @Test void damageReach() {
        var plan = new StormPlan(1, p);
        var flurry = new Bolt(100, 0, 0, Bolt.Kind.FLURRY, 0, 0);
        var finale = new Bolt(560, 0, 0, Bolt.Kind.FINALE, 0, 0);
        assertTrue(plan.reaches(flurry, 0));
        assertTrue(plan.reaches(flurry, 1.5));
        assertFalse(plan.reaches(flurry, 1.51));
        assertTrue(plan.reaches(finale, 4));
        assertFalse(plan.reaches(finale, 4.01));
    }

    @Test void atAndVisible() {
        var plan = new StormPlan(4514, p);
        assertEquals(61, IntStream.range(0, 700).map(t -> plan.at(t).size()).sum());
        assertEquals(9, plan.at(560).size());
        assertTrue(plan.visible(561, 12).size() >= 9);
        assertTrue(plan.visible(5, 12).isEmpty());
    }

    private static long count(List<Bolt> bolts, Bolt.Kind kind) {
        return bolts.stream().filter(b -> b.kind() == kind).count();
    }
}

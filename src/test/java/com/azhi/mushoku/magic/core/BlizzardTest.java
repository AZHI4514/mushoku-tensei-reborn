package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlizzardTest {
    @Test void everyPieceOfTheShellIsSweptButNothingOutsideItIsHit() {
        assertFalse(Blizzard.reaches(0, 0));
        assertFalse(Blizzard.reaches(1, .751));
        assertTrue(Blizzard.reaches(1, .75));
        assertFalse(Blizzard.reaches(15, 12));
        assertTrue(Blizzard.reaches(16, 12));
        assertTrue(Blizzard.reaches(20, 12));
        assertFalse(Blizzard.reaches(20, 12.00001));
        assertFalse(Blizzard.reaches(21, 12));
        for (int n = 0; n <= 1200; n++) {
            int passes = 0;
            for (int t = 1; t <= Blizzard.END; t++) {
                if (Blizzard.reaches(t, n / 100.0)) passes++;
            }
            assertTrue(passes >= 1 && passes <= Blizzard.STAGGER + 2);
        }
    }

    @Test void shardsCoverEveryHeadingAndReachTheGroundAndSky() {
        for (double angle : new double[]{0, 1.31, -82222.3}) {
            int[] sectors = new int[16];
            int sky = 0, floor = 0;
            double longest = 0, shortest = Double.MAX_VALUE;
            for (int i = 0; i < Blizzard.SHARDS; i++) {
                var s = Blizzard.shard(i, angle);
                assertEquals(1, s.x() * s.x() + s.y() * s.y() + s.z() * s.z(), 1e-10);
                assertTrue(s.delay() >= 0 && s.delay() <= Blizzard.STAGGER);
                assertTrue(s.length() > 0);
                longest = Math.max(longest, s.length());
                shortest = Math.min(shortest, s.length());
                if (Math.abs(s.y()) < .14)
                    sectors[(int) ((Math.atan2(s.z(), s.x()) + Math.PI) * 8 / Math.PI) % 16]++;
                if (s.y() > .9) sky++;
                if (s.y() < -.9) floor++;
                for (int tick = 1; tick <= Blizzard.END; tick++) {
                    if (tick >= s.delay() && tick <= s.delay() + Blizzard.FLIGHT)
                        assertTrue(Blizzard.reaches(tick, Blizzard.radius(tick - s.delay())));
                }
            }
            for (int count : sectors) assertTrue(count >= 2);
            assertTrue(sky > 0 && floor > 0 && longest > 3 * shortest);
        }
    }

    @Test void threeGrowthStagesAndFinalSweepAreContinuous() {
        assertEquals(0, Blizzard.growth(0));
        assertEquals(.3, Blizzard.growth(.16), 1e-8);
        assertEquals(.7, Blizzard.growth(.5), 1e-8);
        assertEquals(1, Blizzard.growth(1), 1e-8);
        for (int n = 1; n <= 240; n++) {
            assertTrue(Blizzard.growth(n / 240.0) >= Blizzard.growth((n - 1) / 240.0));
        }
        var start = CastingPose.blizzard(0, 240);
        var holding = CastingPose.blizzard(210, 240);
        var release = CastingPose.blizzard(240, 240);
        assertEquals(0, start.lift());
        assertTrue(holding.coil() > .5 && holding.reach() == 0);
        assertEquals(1, release.reach(), 1e-8);
        assertEquals(0, release.coil(), 1e-8);
    }
}

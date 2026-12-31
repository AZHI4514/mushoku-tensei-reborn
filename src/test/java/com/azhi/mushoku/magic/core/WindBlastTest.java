package com.azhi.mushoku.magic.core;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class WindBlastTest {
    @Test void riseUsesNormalGravity() {
        double height = 0;
        for (double v = WindBlast.speed(1, true); v > 0; v = (v - .08) * .98) height += v;
        assertEquals(8, height, .1);
        assertEquals(WindBlast.speed(1, true), WindBlast.speed(1, false));
    }

    @Test void speedIsFiniteForEveryPitchAndFitsTheVelocityPacket() {
        for (boolean ground : new boolean[]{false, true}) {
            for (int angle = -90; angle <= 90; angle++) {
                double y = Math.sin(Math.toRadians(angle));
                double speed = WindBlast.speed(y, ground);
                assertTrue(speed > 0 && speed <= 3.9);
                assertTrue(speed * Math.abs(y) <= 1.19, "diagonal rose above vertical at " + angle);
            }
        }
    }

    @Test void dropIsOnlyThePartBelowTheLaunchAndNeverIncreases() {
        assertEquals(0, WindBlast.remainingFall(68, 68, 8));
        assertEquals(0, WindBlast.remainingFall(68, 70, 6));
        assertEquals(6, WindBlast.remainingFall(68, 62, 14));
        assertEquals(6, WindBlast.remainingFall(68, 62, 7.2f));
        assertEquals(2.25f, WindBlast.remainingFall(-53.25, -55.5, 10.25f));
        assertEquals(1, WindBlast.remainingFall(68, 62, 1));
    }

    @Test void rankOverrideCannotTurnMobilityIntoABreakingAttack() {
        for (var rank : Spell.Rank.values()) {
            var spell = new Spell("test:mobility", "wind", Spell.School.WIND, rank,
                    12, 160, 10, "chant", Spell.WIND_BLAST);
            assertFalse(Confinement.breakingAttack(spell));
            assertEquals(0, Confinement.attackRange(spell));
        }
    }
}

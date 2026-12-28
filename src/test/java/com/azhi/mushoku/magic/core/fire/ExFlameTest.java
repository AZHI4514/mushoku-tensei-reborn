package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExFlameTest {
    @Test void compressionAndSwellFitAllThreeChants() {
        int i = 0;
        for (var mode : ChantMode.values()) {
            var timing = mode.timing(Spell.Rank.INTERMEDIATE);
            assertEquals(new int[]{160, 60, 6}[i], timing.chantTicks());
            assertEquals(new int[]{10, 10, 20}[i++], timing.recoveryTicks());
            int duration = timing.chantTicks();
            assertEquals(0, ExFlame.size(0));
            assertTrue(ExFlame.size(.34) > ExFlame.size(.49));
            assertEquals(1, ExFlame.size((duration - 1.0) / duration), 1e-9);
            for (int frame = 1; frame <= duration * 4; frame++) {
                double size = ExFlame.size(frame / (duration * 4.0));
                assertTrue(size > 0 && size <= 1);
            }
        }
    }

    @Test void roundLeadingEdgeCatchesPanesWithoutFalseCornerHits() {
        assertEquals(.5, ExFlame.contact(0, 0, 1.5, -.1, -.4, 1.75, .1, .4, 1.8), 1e-9);
        assertEquals(.6, ExFlame.contact(0, 0, 1.5, .8, -.4, 1.5, 1, .4, 1.6), 1e-8);
        assertEquals(Double.POSITIVE_INFINITY, ExFlame.contact(0, 0, 1.5, .8, .8, .4, 1, 1, .5));
        assertEquals(1, ExFlame.contact(-1.5, 0, 0, -3, -1, -1, -2.5, 1, 1), 1e-9);
        assertEquals(0, ExFlame.contact(0, 0, 0, -.1, 0, 0, .1, 1, 1));
        assertEquals(Double.POSITIVE_INFINITY, ExFlame.contact(0, 0, -1, -1, -1, 2, 1, 1, 3));
    }

    @Test void exactLimitAndNoMovementBeyondIt() {
        double travelled = 0;
        for (int tick = 0; tick < 32; tick++) travelled += ExFlame.step(travelled);
        assertEquals(48, travelled);
        assertEquals(.25, ExFlame.step(47.75));
        assertEquals(0, ExFlame.step(travelled));
    }
}

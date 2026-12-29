package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.core.ChantMode.*;
import static org.junit.jupiter.api.Assertions.*;

class ExodusWindowsTest {
    @Test void firePracticeAtTheBookGateDoesNotGrantInstantCasting() {
        var rank = Spell.Rank.ADVANCED;
        var reader = ChantPlan.forCaster(rank, new ChantMastery(50, 0, 0));
        assertEquals(FULL, reader.automatic());
        assertFalse(reader.canShorten() || reader.canSilence());
        var full = ChantPlan.forCaster(rank, new ChantMastery(THRESHOLD, 0, 0));
        var shorter = ChantPlan.forCaster(rank, new ChantMastery(THRESHOLD, THRESHOLD, 0));
        assertEquals(FULL, full.automatic());
        assertEquals(SHORTENED, shorter.automatic());
        assertEquals(new ChantMode.Timing(240, 20), FULL.timing(rank));
        assertEquals(new ChantMode.Timing(100, 20), SHORTENED.timing(rank));
        assertEquals(new ChantMode.Timing(8, 40), SILENT.timing(rank));
        for (int i = 0; i < 240; i++) {
            assertEquals(i >= 100 && i < 105 ? Optional.of(SHORTENED) : Optional.empty(), full.release(i));
            assertEquals(i >= 8 && i < 13 ? Optional.of(SILENT) : Optional.empty(), shorter.release(i));
        }
    }
}

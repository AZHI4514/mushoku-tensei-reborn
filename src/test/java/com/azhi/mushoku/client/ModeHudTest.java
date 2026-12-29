package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.SpellMode.*;
import static org.junit.jupiter.api.Assertions.*;

class ModeHudTest {
    @Test void rememberedBySpellAndResetWithTheLevel() {
        var choices = new ModeSelection();
        assertEquals(DEFAULT, choices.current(null));
        assertEquals(ATTACK, choices.current(Spell.FIREBALL));
        choices.toggle(Spell.FIREBALL);
        assertEquals(FIREWORKS, choices.current(Spell.FIREBALL));
        assertEquals(WALL, choices.current(Spell.FORTRESS));
        choices.toggle(Spell.FORTRESS);
        choices.toggle(Spell.EX_FLAME);
        assertEquals(DEFAULT, choices.current(Spell.EX_FLAME));
        assertEquals(FIREWORKS, choices.current(Spell.FIREBALL));
        choices.toggle(Spell.FIREBALL);
        assertEquals(ATTACK, choices.current(Spell.FIREBALL));
        assertEquals(FORTRESS, choices.current(Spell.FORTRESS));
        choices.toggle(Spell.FIREBALL);
        choices.reset();
        assertEquals(ATTACK, choices.current(Spell.FIREBALL));
        assertEquals(WALL, choices.current(Spell.FORTRESS));
    }

    @Test void onlyTheSelectedSpellAcceptsItsOwnModes() {
        for (var mode : SpellMode.values()) {
            assertEquals(mode == ATTACK || mode == FIREWORKS, mode.matches(Spell.FIREBALL));
            assertEquals(mode == WALL || mode == FORTRESS, mode.matches(Spell.FORTRESS));
            assertEquals(mode == DEFAULT, mode.matches(Spell.WATER));
            assertEquals(mode, mode.alternate().alternate());
        }
        assertEquals(WALL, earth(FortressPlan.Mode.WALL));
        assertEquals(FORTRESS, earth(FortressPlan.Mode.FORTRESS));
    }

    @Test void clearOfHotbarManaAndStatusEvenWithShieldAndLongBindings() {
        for (int w : new int[]{320, 321, 340, 360, 391, 480, 640, 1280})
            for (int reserved : new int[]{0, 24, 29})
                for (int label : new int[]{18, 40, 50})
                    for (int key : new int[]{6, 17, 18, 19, 28, 63, 109}) {
                        var mana = ManaGauge.layout(w, 240, reserved, 54, 30);
                        var plate = ModeLayout.layout(w, mana, label, key);
                        int left = plate.left(), right = left + plate.width();
                        assertTrue(left >= w / 2 + 94 && right <= w - 2);
                        assertEquals(mana.top() - 2, plate.top() + (plate.stacked() ? 34 : 22));
                        assertTrue(plate.keyY() >= 240 - 86 + 5,
                                () -> "Spell mode key overlaps the chant timer: " + plate + " at " + w + ", reserve=" + reserved);
                        assertTrue(plate.keyX() >= left + 2 && plate.keyX() + plate.keyWidth() <= right - 2);
                        assertTrue(plate.iconsX() >= left + 2 && plate.iconsX() + 37 <= right - 2);
                        assertTrue(plate.raisedKey() ? plate.keyY() + plate.keyHeight() <= plate.top()
                                : plate.keyX() >= plate.iconsX() + 37);
                        if (plate.stacked()) {
                            assertTrue(plate.labelY() >= plate.top() + 21 && plate.width() >= label + 14);
                        } else {
                            int x = plate.labelX() - label / 2;
                            assertTrue(x > plate.iconsX() + 37 && x + label < plate.keyX());
                        }
                    }
        assertFalse(ModeLayout.layout(480, ManaGauge.layout(480, 360, 0, 42, 24), 18, 19).stacked(),
                "An 18px label and 19px key should still fit on a single 85px plate");
    }

    @Test void defaultKeyUsesTheMeasuredVanillaFontWidth() {
        // The three glyphs in ALT advance by 6 GUI pixels each, including the last side bearing.
        var wide = ModeLayout.layout(480, ManaGauge.layout(480, 360, 0, 42, 24), 18, 18);
        assertFalse(wide.stacked(), "Vanilla ALT forces an extra row for a Chinese mode name");
        var narrow = ModeLayout.layout(320, ManaGauge.layout(320, 240, 29, 54, 30), 48, 18);
        assertTrue(narrow.stacked());
        assertFalse(narrow.raisedKey(), "Vanilla ALT should stay next to both icons at 320px");
    }
}

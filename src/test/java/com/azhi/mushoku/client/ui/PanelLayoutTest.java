package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.client.ui.PanelLayout.Row;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PanelLayoutTest {
    @Test void keepTheCurrentSpellNextToTheTabsEvenAtMaximumGuiScale() {
        // Measured at 1280×960, GUI 4×: a 308px folio, a 100px title and an 81px current spell.
        assertEquals(188, PanelLayout.currentStart(308, 100, 81));
        for (int width = 308; width <= 494; width++) {
            for (int title : new int[]{100, 145, 240}) {
                for (int current : new int[]{45, 81, 108, 152, 300}) {
                    int start = PanelLayout.currentStart(width, title, current);
                    int room = width - PanelLayout.MARGIN - start;
                    assertTrue(start >= 188, "current spell must clear both tabs");
                    assertTrue(room >= Math.min(108, current), "current spell disappeared at width " + width);
                    if (start > 188) {
                        assertTrue(start >= 188 + title + 8);
                        assertTrue(room >= current);
                    } else {
                        assertTrue(188 + title + 8 + current > width - PanelLayout.MARGIN);
                    }
                }
            }
        }
    }

    @Test void fitBothTabsAndTheLastSchoolUnderForcedUnicodeScaling() {
        assertEquals(1f, PanelLayout.scale(320, 240 + Row.SPACE));
        assertEquals(1f, PanelLayout.scale(640, 480));
        for (int width : new int[]{150, 160, 240, 300, 319, 320, 427, 640}) {
            for (int height : new int[]{100, 120, 200, 239, 240, 277, 278, 320, 480}) {
                float zoom = PanelLayout.scale(width, height);
                assertTrue(zoom > 0 && zoom <= 1);
                assertTrue(Math.round(width / zoom) >= 320 && Math.round(height / zoom) >= 240 + Row.SPACE);
                assertTrue(Math.round(320 * zoom) <= width && Math.round((240 + Row.SPACE) * zoom) <= height);
            }
        }
    }

    @Test void tenSlotsStayCenteredInOneRowAboveTheWholePage() {
        for (int width = 308; width <= 494; width++) {
            int top = 4 + Row.SPACE;
            var row = Row.above(6, top, width);
            assertTrue(row.left() >= 6 && row.top() >= 0 && row.top() + Row.HEIGHT < top);
            assertTrue(Math.abs(row.x(0) + row.x(9) + Row.SIZE - (12 + width)) <= 1);
            assertTrue(row.y() > row.top() && row.y() + Row.SIZE < row.top() + Row.HEIGHT);
            for (int i = 0; i < 10; i++) {
                assertTrue(row.x(i) > row.left() && row.x(i) + Row.SIZE < row.left() + Row.WIDTH);
                if (i > 0) assertTrue(row.x(i) > row.x(i - 1) + Row.SIZE, "overlap at slot " + i);
            }
        }
    }

    @Test void changingSchoolsOrReloadingTheCatalogCannotLeaveDetailsOnAnotherSpell() {
        var water = entry(Spell.WATER, Spell.School.WATER);
        var fire = entry(Spell.BURNING_PLACE, Spell.School.FIRE);
        var other = entry("test:other", Spell.School.FIRE);
        assertSame(fire, displayed(List.of(fire), water.id()));
        assertSame(fire, displayed(List.of(other, fire), fire.id()));
        assertSame(other, displayed(List.of(other), fire.id()));
        assertSame(water, displayed(List.of(water), null));
    }

    @Test void barFitsBesideTheViewAndAboveTheHotbar() {
        for (int height : new int[]{100, 120, 180, 216, 240, 320, 480, 1080}) {
            for (int count = 1; count <= 10; count++) {
                var bar = PanelLayout.bar(height, count);
                assertTrue(bar.size() >= 11 && bar.size() <= 24);
                for (int i = 0; i < count; i++) {
                    assertTrue(bar.x(i) >= 4 && bar.x(i) + bar.size() <= (height >= 240 ? 29 : 59));
                    assertTrue(bar.y(i) >= 0 && bar.y(i) + bar.size() <= height - 28);
                    for (int j = 0; j < i; j++) {
                        assertTrue(Math.abs(bar.x(i) - bar.x(j)) >= bar.size() + 5
                                || Math.abs(bar.y(i) - bar.y(j)) > bar.size());
                    }
                }
            }
        }
    }

    private static SpellView.Entry displayed(List<SpellView.Entry> spells, String id) {
        return spells.get(PanelLayout.pageIndex(spells, id));
    }

    private static SpellView.Entry entry(String id, Spell.School school) {
        return new SpellView.Entry(id, id, school, Spell.Rank.BEGINNER, 1, 100, 0, true);
    }
}

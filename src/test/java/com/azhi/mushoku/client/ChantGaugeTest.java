package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.core.ChantMode.*;
import static org.junit.jupiter.api.Assertions.*;

class ChantGaugeTest {
    private static final List<ChantMastery> STAGES = List.of(
            ChantMastery.EMPTY, new ChantMastery(THRESHOLD, 0, 0),
            new ChantMastery(THRESHOLD, THRESHOLD, 0), new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD));

    @Test void onlyShowTheSilentWindowAfterMasteringShortening() {
        for (var mastery : List.of(new ChantMastery(THRESHOLD, 0, 0), new ChantMastery(THRESHOLD, THRESHOLD - 1, 0),
                new ChantMastery(THRESHOLD, THRESHOLD - 1, THRESHOLD), new ChantMastery(THRESHOLD, THRESHOLD, 0))) {
            var plan = ChantPlan.forCaster(Spell.Rank.BEGINNER, mastery);
            var gauge = new ChantGauge(plan, plan.start(plan.automatic()));
            assertEquals(1, gauge.windows.size());
            var window = gauge.windows.getFirst();
            assertEquals(mastery.shortened() == THRESHOLD ? SILENT : SHORTENED, window.mode());
            assertEquals(mastery.shortened() == THRESHOLD ? 5 : 40, window.start());
        }
    }

    @Test void cursorAndReleaseWindowsMatchTheServerAtEveryRankAndStage() {
        for (var rank : Spell.Rank.values()) for (var stage : STAGES) {
            var plan = ChantPlan.forCaster(rank, stage);
            int duration = plan.start(plan.automatic());
            var gauge = new ChantGauge(plan, duration);
            int previous = -1;
            for (int i = 0; i < duration * 4; i++) {
                double elapsed = i / 4.0;
                int x = gauge.position(elapsed);
                assertTrue(x >= previous && x < ChantGauge.WIDTH);
                previous = x;
                var underCursor = gauge.windows.stream().filter(w -> x >= w.left() && x < w.right())
                        .map(ChantGauge.Window::mode).findFirst();
                assertEquals(plan.release((int) elapsed), underCursor);
            }
            for (var window : gauge.windows) {
                assertTrue(window.right() - window.left() >= 12);
                assertEquals(window.left(), gauge.position(window.start()));
                assertEquals(window.right(), gauge.position(window.end()));
            }
            assertEquals(ChantGauge.WIDTH, gauge.position(duration));
        }
    }

    @Test void paintKeepsOnlyAvailableBandsAndHighlightsExactlyFiveTicks() {
        for (var stage : STAGES) {
            var plan = ChantPlan.forCaster(Spell.Rank.BEGINNER, stage);
            var gauge = new ChantGauge(plan, plan.start(plan.automatic()));
            var colors = new HashSet<Integer>();
            ChantGauge.Pixels pixels = (x, y, right, bottom, from, to) -> {
                assertTrue(x < right && y < bottom);
                if (y == -2 && bottom == 3 && from != to) colors.add(to);
            };
            var layout = ChantGauge.layout(360, 59, 21);
            int unlit = gauge.paint(pixels, 0, 21, layout);
            for (ChantMode mode : ChantMode.values()) {
                boolean visible = mode == plan.automatic() || plan.open(mode, plan.start(mode));
                assertEquals(visible, colors.contains(ChantGauge.color(mode)));
            }
            for (var window : gauge.windows) {
                assertEquals(unlit, gauge.paint(pixels, window.start() - .01, 21, layout));
                assertNotEquals(unlit, gauge.paint(pixels, window.start(), 21, layout));
                assertNotEquals(unlit, gauge.paint(pixels, window.end() - .01, 21, layout));
                assertEquals(unlit, gauge.paint(pixels, window.end(), 21, layout));
            }
        }
    }

    @Test void timerShowsOnlySecondsAndDoesNotRoundDownEarly() {
        var gauge = new ChantGauge(ChantPlan.forCaster(Spell.Rank.BEGINNER, STAGES.getLast()), 5);
        assertEquals("0.25", gauge.countdown(0));
        assertEquals("0.20", gauge.countdown(1));
        assertEquals("0.01", gauge.countdown(4.999));
        assertEquals("0.00", gauge.countdown(5));
        assertEquals("0.00", gauge.countdown(6));
    }

    @Test void timerClearsTheReticleAndVanillaActionBar() {
        for (int h : new int[]{240, 270, 360, 540, 720, 1080}) {
            for (int status : new int[]{39, 49, 59, 69, 79, 99}) {
                var layout = ChantGauge.layout(h, status, 28);
                int y = layout.baseline();
                if (status <= 59) assertTrue(y - 20 > h / 2 + 13);
                assertTrue(y + 10 < h / 2 - 13 || y - 6 > h / 2 + 13);
                assertTrue(y + 10 < h - Math.max(68, status + 9) - 4);
                assertTrue(y + layout.timerY() - 4 > 0);
                assertTrue(layout.timerX() + 28 + 4 < (ChantGauge.WIDTH + 320) / 2);
            }
        }
    }
}

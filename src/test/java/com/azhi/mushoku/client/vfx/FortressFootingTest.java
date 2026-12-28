package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.client.vfx.FortressFooting.Body;
import com.azhi.mushoku.client.vfx.FortressFooting.Pillar;
import com.azhi.mushoku.client.vfx.FortressFooting.Support;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FortressFootingTest {
    private static final int Y = -60;
    private static final Column WALL = new Column(0, 0, 0, 5, 0, false);
    private static final FortressFooting.Occupied AIR = (x, y, z) -> false;

    private static Body pig(double height) {
        return new Body(.05, Y + height, 4.05, .95, Y + height + .9, 4.95);
    }

    private static FortressFooting footing(Column c) {
        return new FortressFooting(Y, List.of(new Pillar(0, 4, c)));
    }

    @Test void followsTheDrawnWallAndOuterRingBetweenTicks() {
        for (var mode : FortressPlan.Mode.values()) {
            var column = FortressPlan.columns(mode).stream()
                    .filter(c -> c.x() == 0 && c.z() == (mode == FortressPlan.Mode.WALL ? 0 : 4))
                    .findFirst().orElseThrow();
            var footing = footing(column);
            for (int duration : new int[]{8, 80}) {
                for (int i = 0; i <= duration * 4; i++) {
                    double progress = i / (duration * 4.0);
                    double top = column.top() + column.motion(progress).y();
                    assertEquals(top, footing.lift(pig(0), progress, false, c -> true, AIR), .001);
                }
            }
        }
    }

    @Test void completesEarlyThenBridgesVanillaInterpolationOnlyWithSupport() {
        var floor = footing(WALL);
        // The observer may see one tick of virtual support, then several ticks
        // of interpolated feet inside blocks that have already arrived.
        for (double height : new double[]{.9769, 1.2847, 2.5231, 3.7616, 3.9566, 5}) {
            assertEquals(5 - height, floor.lift(pig(height), 1, true, c -> true, AIR), 1e-6);
            assertEquals(5 - height, floor.lift(pig(height), 1, true, c -> true, (x, y, z) -> y < Y + 5), 1e-6);
            assertEquals(0, floor.lift(pig(height), 1, true, c -> false, AIR));
        }
        assertEquals(0, floor.lift(pig(5.8), 1, true, c -> true, AIR));
    }

    @Test void lateCompletionPacketCoversTheBlockUpdateAndLastInterpolatedFrame() {
        // Observer trace: completion at the end of tick 4633, still air at the start of 4635.
        var floor = footing(WALL);
        var pending = FortressFooting.afterCompletion(4635 - 4633);
        assertEquals(Support.VIRTUAL, pending);
        assertEquals(5, 3.154297 + floor.lift(pig(3.154297), 1, true, c -> pending == Support.VIRTUAL, AIR), 1e-6);
        assertEquals(Support.TERRAIN, FortressFooting.afterCompletion(4636 - 4633));
        // The mob has reached the top, but the rendered position still starts at the previous tick.
        var last = FortressFooting.afterCompletion(4640 - 4633);
        assertEquals(Support.TERRAIN, last);
        for (double height : new double[]{4.881603, 4.957970}) {
            assertEquals(5, height + floor.lift(pig(height), 1, true, c -> true, (x, y, z) -> y < Y + 5), 1e-6);
            assertEquals(0, floor.lift(pig(height), 1, true, c -> last == Support.VIRTUAL, AIR));
        }
        assertEquals(Support.EXPIRED, FortressFooting.afterCompletion(4641 - 4633));
    }

    @Test void neverLiftsThroughALowCeilingOrIntoAnOccupiedLanding() {
        var floor = footing(WALL);
        assertEquals(0, floor.lift(pig(0), 1, false, c -> true, (x, y, z) -> y == Y + 3));
        assertEquals(0, floor.lift(pig(2), 1, true, c -> true, (x, y, z) -> y == Y + 5));
        assertEquals(5, floor.lift(pig(0), 1, false, c -> true, (x, y, z) -> y == Y + 6));
    }

    @Test void ignoresArchesAdjacentCellsAndFeetBelowTheFittedBase() {
        var arch = new Column(0, 0, 5, 7, 1, true);
        assertEquals(0, footing(arch).lift(pig(5), 1, true, c -> true, AIR));
        assertEquals(0, footing(WALL.atGround(1)).lift(pig(0), 1, false, c -> true, AIR));
        var adjacent = new Body(-1, Y, 4, 0, Y + 2, 5);
        assertEquals(0, footing(WALL).lift(adjacent, 1, false, c -> true, AIR));
    }

    @Test void usesTheHighestSupportedCellAcrossTheWholeBody() {
        var flank = new Column(1, 0, -1, 3, .5, false);
        var floor = new FortressFooting(Y, List.of(new Pillar(-1, 4, flank), new Pillar(0, 4, WALL)));
        var body = new Body(-.5, Y, 4, .5, Y + 1.8, 5);
        assertEquals(5, floor.lift(body, 1, true, c -> true, AIR));
        assertEquals(3, floor.lift(body, 1, true, c -> c == flank, AIR));
        assertEquals(0, floor.lift(body, 1, false, c -> true, (x, y, z) -> x == -1 && y == Y + 6));
    }
}

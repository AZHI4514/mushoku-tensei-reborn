package com.azhi.mushoku.magic.core.storm;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoltShapeTest {
    final double[] root = {0, 90, 0}, foot = {5, 62, 3};

    @Test void channelRunsFromRootToFootAndIsRepeatable() {
        var a = BoltShape.of(root, foot, 42, 4);
        var b = BoltShape.of(root, foot, 42, 4);
        assertEquals(65, a.main().size());
        assertArrayEquals(root, a.main().getFirst());
        assertArrayEquals(foot, a.main().getLast());
        for (int i = 0; i < a.main().size(); i++) assertArrayEquals(a.main().get(i), b.main().get(i));
        assertEquals(4, a.forks().size());
        for (var fork : a.forks()) {
            assertTrue(fork.from() > 0 && fork.from() < a.main().size());
            assertArrayEquals(a.main().get(fork.from()), fork.points().getFirst());
            assertTrue(fork.points().getLast()[1] < fork.points().getFirst()[1], "fork must branch downwards");
        }
    }

    @Test void kinksStayNearTheStraightPath() {
        var shape = BoltShape.of(root, foot, 7, 3);
        for (var p : shape.main()) {
            double t = (root[1] - p[1]) / (root[1] - foot[1]);
            double x = root[0] + (foot[0] - root[0]) * t, z = root[2] + (foot[2] - root[2]) * t;
            assertTrue(Math.hypot(p[0] - x, p[2] - z) < 0.45 * 28.8, "kink too wide");
        }
    }

    @Test void strokesLeadThenFlashThenDecayAndRestrike() {
        var bolt = new Bolt(100, 0, 0, Bolt.Kind.WAVE, 99, 2);
        assertEquals(0, BoltShape.leader(bolt, 96));
        assertEquals(0.5, BoltShape.leader(bolt, 98.5), 1e-9);
        assertEquals(1, BoltShape.leader(bolt, 100));
        assertEquals(0, BoltShape.intensity(bolt, 99.9));
        assertEquals(1, BoltShape.intensity(bolt, 100), 1e-9);
        double[] restrikes = BoltShape.restrikes(bolt);
        assertEquals(2, restrikes.length);
        assertTrue(restrikes[0] >= 2.5 && restrikes[1] > restrikes[0]);
        double before = BoltShape.intensity(bolt, 100 + restrikes[0] - 0.01);
        double after = BoltShape.intensity(bolt, 100 + restrikes[0]);
        assertTrue(after > before, "re-strike must re-light the channel");
        assertTrue(BoltShape.intensity(bolt, 100 + BoltShape.lifetime(bolt)) < 0.02);
    }

    @Test void theThunderclapHolds() {
        var finale = new Bolt(560, 0, 0, Bolt.Kind.FINALE, 1, 3);
        assertEquals(1, BoltShape.intensity(finale, 569.9));
        assertTrue(BoltShape.intensity(finale, 575) < 0.2);
    }
}

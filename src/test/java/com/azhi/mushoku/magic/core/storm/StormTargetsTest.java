package com.azhi.mushoku.magic.core.storm;

import com.azhi.mushoku.magic.core.storm.StormTargets.Candidate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StormTargetsTest {
    private final UUID owner = new UUID(0, 0);
    private final Candidate near = new Candidate(new UUID(0, 1), 1, 0);
    private final Candidate far = new Candidate(new UUID(0, 2), -60, 0);
    private final Bolt bolt = new Bolt(100, 0, 0, Bolt.Kind.FLURRY, 4514, 0);

    @Test void checksExactHorizontalPositionBeforeRounding() {
        double radius = StormParams.DEFAULT.targetRadius();
        assertFalse(new Candidate(owner, 0, 0).eligible(owner, radius));
        assertTrue(new Candidate(near.id(), -64, 64).eligible(owner, radius));
        assertTrue(new Candidate(near.id(), -128, 0).eligible(owner, radius));
        assertFalse(new Candidate(near.id(), Math.nextUp(128.0), 0).eligible(owner, radius));
        assertFalse(new Candidate(near.id(), 91, 91).eligible(owner, radius));
    }

    @Test void balancesPerCloudAndRechecksMembershipOnEveryStrike() {
        var targets = new StormTargets();
        var both = List.of(near, far);
        assertEquals(near, targets.choose(bolt, both.reversed()).orElseThrow());
        targets.record(near);
        assertEquals(far, targets.choose(bolt, both).orElseThrow());
        assertEquals(near, targets.choose(bolt, List.of(near)).orElseThrow());
        assertTrue(targets.choose(bolt, List.of()).isEmpty());
        assertEquals(near, new StormTargets().choose(bolt, both).orElseThrow());
        targets.record(far);
        assertEquals(near, targets.choose(bolt, both).orElseThrow());
        var tie = new Candidate(far.id(), -1, 0);
        assertEquals(near, targets.choose(bolt, List.of(tie, near)).orElseThrow());
        assertEquals(near, targets.choose(bolt, List.of(near, tie)).orElseThrow());
    }

    @Test void allEightRingMembersRetargetButTheSimultaneousMainBoltNeverDoes() {
        var plan = new StormPlan(4514, StormParams.DEFAULT);
        var targets = new StormTargets();
        int chosen = 0, ring = 0;
        for (var next : plan.bolts()) {
            var choice = targets.choose(next, List.of(far));
            if (next.kind() == Bolt.Kind.FINALE) {
                assertTrue(choice.isEmpty());
                assertEquals(0, next.distance());
            } else {
                assertEquals(far, choice.orElseThrow());
                targets.record(far);
                chosen++;
                if (next.kind() == Bolt.Kind.RING) ring++;
            }
        }
        assertEquals(60, chosen);
        assertEquals(8, ring);
    }
}

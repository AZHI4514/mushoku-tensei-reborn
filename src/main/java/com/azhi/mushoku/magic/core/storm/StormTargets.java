package com.azhi.mushoku.magic.core.storm;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** One fairness ledger per storm. All positions are relative to its fixed centre, before block rounding. */
public final class StormTargets {
    public record Candidate(UUID id, double dx, double dz) {
        public boolean eligible(UUID owner, double radius) {
            return !id.equals(owner) && dx * dx + dz * dz <= radius * radius;
        }

        private double distanceSquared(Bolt bolt) {
            double x = dx - bolt.dx(), z = dz - bolt.dz();
            return x * x + z * z;
        }
    }

    private final Map<UUID, Integer> counts = new HashMap<>();

    public Optional<Candidate> choose(Bolt bolt, List<Candidate> eligible) {
        if (bolt.kind() == Bolt.Kind.FINALE) return Optional.empty();
        return eligible.stream().min(Comparator
                .comparingInt((Candidate c) -> counts.getOrDefault(c.id(), 0))
                .thenComparingDouble(c -> c.distanceSquared(bolt))
                .thenComparing(Candidate::id));
    }

    /** A failed spawn does not consume a target's turn. */
    public void record(Candidate target) {
        counts.merge(target.id(), 1, Integer::sum);
    }
}

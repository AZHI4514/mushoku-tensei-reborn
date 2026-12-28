package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import java.util.List;
import java.util.function.Predicate;

/** Visual support for a remote body whose vanilla position still trails the rising wall. */
record FortressFooting(int originY, List<Pillar> pillars) {
    static final int BLOCK_SYNC_TICKS = 2;
    // Three ticks for a mob update and three for vanilla position interpolation.
    static final int RIDER_SYNC_TICKS = 6;

    enum Support { VIRTUAL, TERRAIN, EXPIRED }

    static Support afterCompletion(long ticksSincePacket) {
        // A packet can arrive after the last draw of a tick. Allow two full ticks
        // for the blocks, then require real support through the last interpolated frame.
        long elapsed = ticksSincePacket - 1;
        if (elapsed < BLOCK_SYNC_TICKS) return Support.VIRTUAL;
        return elapsed <= RIDER_SYNC_TICKS ? Support.TERRAIN : Support.EXPIRED;
    }

    record Pillar(int x, int z, Column column) {}
    record Body(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {}
    @FunctionalInterface interface Occupied { boolean at(int x, int y, int z); }

    double lift(Body body, double progress, boolean completed, Predicate<Column> supported, Occupied world) {
        double floor = body.minY;
        for (var p : pillars) {
            // An arch closes over the interior. Only a ground column can carry a rider.
            var c = p.column;
            if (c.roof() || p.x >= body.maxX || p.x + 1 <= body.minX || p.z >= body.maxZ || p.z + 1 <= body.minZ
                    || body.minY < originY + c.bottom() - .001) continue;
            double top = originY + c.top() + c.motion(progress).y();
            if (top <= floor || !supported.test(c)) continue;
            floor = top;
        }
        double dy = floor - body.minY;
        if (dy <= .001) return 0;
        // Before placement check the whole sweep for a ceiling. After placement the
        // interpolated body can still be inside the real wall, so check above it.
        int start = (int) Math.floor((completed ? floor : body.minY) + 1e-6);
        for (int x = (int) Math.floor(body.minX); x < body.maxX; x++)
            for (int z = (int) Math.floor(body.minZ); z < body.maxZ; z++)
                for (int y = start; y < body.maxY + dy - 1e-6; y++)
                    if (world.at(x, y, z)) return 0;
        return dy;
    }
}

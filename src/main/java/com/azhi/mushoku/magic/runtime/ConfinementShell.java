package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Confinement;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tile the two caps and the entire annulus. Never put a solid block inside the ring. */
final class ConfinementShell {
    private static final double R = Confinement.RADIUS;
    private static final double STEP = .25, THICKNESS = .125;
    private final Long2ObjectMap<VoxelShape> cells = new Long2ObjectOpenHashMap<>();

    ConfinementShell(Vec3 origin) {
        double bottom = origin.y, top = bottom + Confinement.HEIGHT;
        for (double x = -R; x < R; x += STEP) {
            // Enclose the arc of each strip, including the vertical step at its neighbour.
            double near = Math.min(Math.abs(x), Math.abs(x + STEP));
            double far = near + STEP;
            double outer = Math.sqrt(R * R - near * near) + THICKNESS;
            double inner = Math.sqrt(R * R - far * far);
            double a = origin.x + x, b = a + STEP, z = origin.z;
            EarthCollision.add(cells, a, bottom, z - outer, b, top, z - inner);
            EarthCollision.add(cells, a, bottom, z + inner, b, top, z + outer);
            EarthCollision.add(cells, a, bottom - THICKNESS, z - outer, b, bottom, z + outer);
            EarthCollision.add(cells, a, top, z - outer, b, top + THICKNESS, z + outer);
        }
    }

    VoxelShape at(long pos) { return cells.get(pos); }
}

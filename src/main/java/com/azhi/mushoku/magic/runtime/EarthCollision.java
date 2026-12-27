package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Temporary, level-local collision only. No block edits or saved entities during the chant. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class EarthCollision {
    private static final List<EarthCollision> ACTIVE = new CopyOnWriteArrayList<>();
    private final Level level;
    private final EarthRise rise;
    private final AABB bounds;
    private final Set<AbstractArrow> arrows = new HashSet<>();
    private int age;
    private volatile Long2ObjectMap<VoxelShape> cells = new Long2ObjectOpenHashMap<>();

    public EarthCollision(Level level, EarthRise rise) {
        this.level = level;
        this.rise = rise;
        this.bounds = new AABB(rise.origin()).inflate(FortressPlan.RADIUS + 1, 8, FortressPlan.RADIUS + 1);
        ACTIVE.add(this);
    }

    public void close() {
        if (ACTIVE.remove(this)) checkArrows();
        arrows.clear();
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        ACTIVE.removeIf(wall -> wall.level == event.getLevel());
    }

    // Vanilla remembers the real block state (often air) on impact. It won't notice
    // a moving surface disappearing unless prompted to check its support again.
    @SubscribeEvent public static void impact(ProjectileImpactEvent event) {
        if (ACTIVE.isEmpty() || !(event.getProjectile() instanceof AbstractArrow arrow)
                || !(event.getRayTraceResult() instanceof BlockHitResult hit)) return;
        for (var wall : ACTIVE) {
            if (wall.level == arrow.level() && wall.cells.containsKey(hit.getBlockPos().asLong()))
                wall.arrows.add(arrow);
        }
    }

    private void checkArrows() {
        if (arrows.isEmpty()) return;
        arrows.removeIf(arrow -> {
            if (arrow.isRemoved() || arrow.level() != level) return true;
            // A zero piston move leaves position untouched and calls AbstractArrow.shouldFall().
            arrow.move(MoverType.PISTON, Vec3.ZERO);
            return false;
        });
    }

    public static VoxelShape at(Level level, BlockPos pos, VoxelShape original) {
        if (ACTIVE.isEmpty() || original == Shapes.block()) return original;
        long key = pos.asLong();
        VoxelShape result = original;
        for (var wall : ACTIVE) {
            if (wall.level != level) continue;
            var shape = wall.cells.get(key);
            if (shape == Shapes.block()) return shape;
            if (shape != null) result = result.isEmpty() ? shape : Shapes.or(result, shape);
        }
        return result;
    }

    /** Publish the entire frame together. Reuse the settled frame until the chant ends. */
    public void update(long elapsed) {
        int tick = (int) Math.clamp(elapsed, 0, rise.motionTicks());
        if (tick == age) return;
        age = tick;
        var next = new Long2ObjectOpenHashMap<VoxelShape>(cells.size() + 32);
        double progress = rise.progress(age);
        for (var c : rise.columns()) {
            var plate = rise.plate(c, progress);
            if (plate == null) continue;
            double x = plate.x(), z = plate.z(), size = plate.size();
            if (!c.roof()) {
                // A solid column is continuous. Never add collision under the fitted ground.
                double bottom = Math.max(plate.y(), rise.origin().getY()) + c.bottom();
                add(next, x, bottom, z, x + 1, plate.y() + c.top(), z + 1);
            } else {
                // The arch travels horizontally too. Its shrinking cubes can have gaps.
                for (int y = c.bottom(); y < c.top(); y++)
                    add(next, x, plate.y() + y, z, x + size, plate.y() + y + size, z + size);
            }
        }
        var previous = cells;
        cells = next;
        if (!previous.isEmpty()) liftStandingEntities(previous);
        checkArrows();
    }

    // Vanilla clips incoming movement, but a rising surface can also enter stationary
    // feet. Only carry entities that were already supported by this cast, never those
    // occupying its footprint before the first lift.
    private void liftStandingEntities(Long2ObjectMap<VoxelShape> previous) {
        for (var entity : level.getEntities((Entity) null, bounds, e -> e.onGround() && !e.noPhysics
                && !e.isPassenger() && e.isControlledByLocalInstance() && previous.containsKey(e.getOnPos().asLong()))) {
            var box = entity.getBoundingBox();
            var feet = new AABB(box.minX, box.minY, box.minZ, box.maxX, box.minY + 1, box.maxZ);
            // Sweep back down from above, as Block.pushEntitiesUp does. Keep the
            // normal piston displacement limit and don't move anyone into a ceiling.
            double lift = 1 + Shapes.collide(Direction.Axis.Y, box.move(0, 1, 0),
                    level.getBlockCollisions(entity, feet), -1);
            if (lift <= 1e-7 || !level.noCollision(entity, box.move(0, lift, 0))) continue;
            entity.move(MoverType.PISTON, new Vec3(0, lift, 0));
            entity.setOnGround(true);
        }
    }

    /** Split moving boxes at grid planes so vanilla finds the first occupied cell and face. */
    private static void add(Long2ObjectMap<VoxelShape> cells, double x0, double y0, double z0,
                            double x1, double y1, double z1) {
        for (int x = Mth.floor(x0); x < x1; x++)
            for (int y = Mth.floor(y0); y < y1; y++)
                for (int z = Mth.floor(z0); z < z1; z++) {
                    var shape = Shapes.box(Math.max(0, x0 - x), Math.max(0, y0 - y), Math.max(0, z0 - z),
                            Math.min(1, x1 - x), Math.min(1, y1 - y), Math.min(1, z1 - z));
                    if (!shape.isEmpty()) cells.merge(BlockPos.asLong(x, y, z), shape, Shapes::or);
                }
    }
}

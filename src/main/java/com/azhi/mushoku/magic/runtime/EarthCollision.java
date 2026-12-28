package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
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

    // Sweep the moving top through stationary feet, including loose items, projectiles
    // and entities entering mid-stroke. The previous frame stays published during
    // movement. Publishing first would leave the entity already inside a solid.
    boolean liftLance(int tick, Entity caster) {
        double progress = rise.progress(tick);
        var columns = new ArrayList<AABB>(rise.columns().size());
        var next = new Long2ObjectOpenHashMap<VoxelShape>(cells.size() + rise.columns().size());
        AABB space = new AABB(rise.origin());
        for (var c : rise.columns()) {
            var box = rise.lanceBox(c, progress);
            columns.add(box);
            space = space.minmax(box);
            add(next, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        }
        var riders = level.getEntities((Entity) null, space, e -> !e.isSpectator() && !e.isPassenger());
        // Fake players and players changing tracking state may not be in the level index.
        if (caster != null && !caster.isPassenger() && space.intersects(caster.getBoundingBox())
                && !riders.contains(caster)) riders.add(caster);
        // A body straddling two tiers moves once, to the higher one. Check every
        // rider's headroom before moving anyone or publishing the new collision.
        record Ride(Entity entity, double floor) {}
        var moves = new ArrayList<Ride>(riders.size());
        for (var e : riders) {
            var body = e.getBoundingBox();
            double floor = body.minY;
            for (var column : columns) {
                if (column.intersects(body)) floor = Math.max(floor, column.maxY);
            }
            double dy = floor - body.minY;
            if (dy <= 1e-7) continue;
            if (!level.isClientSide) {
                if (!headroom(e, dy)) return false;
                for (var passenger : e.getIndirectPassengers()) if (!headroom(passenger, dy)) return false;
            }
            moves.add(new Ride(e, floor));
        }
        for (var move : moves) {
            var e = move.entity();
            double floor = move.floor();
            double dy = floor - e.getBoundingBox().minY;
            if (level.isClientSide && !e.isControlledByLocalInstance()) {
                // Remote interpolation can lag the platform by several ticks.
                // Clamp the displayed feet without changing network velocity.
                e.setPos(e.getX(), e.getY() + dy, e.getZ());
                continue;
            }
            // A snapshot arriving between ticks can leave less than vanilla's
            // movement epsilon to go. Finish that last fraction without stalling.
            if (dy < .00032) e.setPos(e.getX(), e.getY() + dy, e.getZ());
            else e.move(MoverType.SHULKER_BOX, new Vec3(0, dy, 0));
            if (!level.isClientSide && e.getBoundingBox().minY < floor - 1e-6) return false;
            // ServerGamePacketListenerImpl restores its saved position after
            // PlayerTick.Post. Preserve the displacement applied by this platform.
            if (e instanceof ServerPlayer player && player.connection != null) player.connection.resetPosition();
            if (e.getDeltaMovement().y <= 0) {
                e.resetFallDistance();
                e.setOnGround(true);
            }
        }
        cells = next;
        checkArrows();
        return true;
    }

    private boolean headroom(Entity e, double dy) {
        var b = e.getBoundingBox();
        if (dy <= 1e-7) return true;
        var sweep = new AABB(b.minX, b.maxY, b.minZ, b.maxX, b.maxY + dy, b.maxZ);
        return !level.getBlockCollisions(e, sweep).iterator().hasNext();
    }

    /** A delayed server position can arrive between client ticks. Use only the
     * already published plates, never advance the lift or pull a jumper down. */
    public void supportLanceRider(Entity rider) {
        if (!rise.lance() || rider.level() != level || rider.noPhysics || rider.isPassenger()
                || rider.isSpectator() || !bounds.intersects(rider.getBoundingBox())) return;
        double dy = columnLift(cells, rider.getBoundingBox());
        if (dy > 1e-7 && headroom(rider, dy)) {
            rider.setPos(rider.getX(), rider.getY() + dy, rider.getZ());
            rider.resetFallDistance();
        }
    }

    /** Publish the entire frame together. Reuse the settled frame until the chant ends. */
    public void update(long elapsed) {
        int tick = (int) Math.clamp(elapsed, 0, rise.motionTicks());
        if (tick == age || (rise.lance() && tick < age)) return;
        boolean accelerated = rise.motionTicks() < EarthRise.MOTION_TICKS || tick > age + 1;
        age = tick;
        if (rise.lance()) {
            liftLance(tick, null);
            return;
        }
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
        // As with the lance, sweep against the old world before publishing the new solid.
        liftFortressEntities(next, accelerated);
        cells = next;
        checkArrows();
    }

    private void liftFortressEntities(Long2ObjectMap<VoxelShape> next, boolean accelerated) {
        for (var entity : level.getEntities((Entity) null, bounds,
                e -> !e.noPhysics && !e.isPassenger() && (!level.isClientSide || e.isControlledByLocalInstance()))) {
            var box = entity.getBoundingBox();
            double lift = columnLift(next, box);
            if (lift <= 1e-7 || !level.noCollision(entity, box.move(0, lift, 0))
                    || entity.getPassengersAndSelf().anyMatch(rider -> !headroom(rider, lift))) continue;
            // Vanilla caps pistons at 0.51 blocks per game tick. A silent wall can
            // travel several blocks in one tick, so use the lance's swept move.
            entity.move(accelerated ? MoverType.SHULKER_BOX : MoverType.PISTON, new Vec3(0, lift, 0));
            if (entity instanceof ServerPlayer player && player.connection != null) player.connection.resetPosition();
            entity.setOnGround(true);
        }
    }

    /** Follow only the new plates touching the rider, never an unrelated ceiling. */
    private static double columnLift(Long2ObjectMap<VoxelShape> next, AABB box) {
        double lift = 0;
        for (int y = Mth.floor(box.minY); y < box.maxY + lift; y++)
            for (int x = Mth.floor(box.minX); x < box.maxX; x++)
                for (int z = Mth.floor(box.minZ); z < box.maxZ; z++) {
                    var cell = next.get(BlockPos.asLong(x, y, z));
                    if (cell == null) continue;
                    for (var part : cell.toAabbs()) {
                        if (part.move(x, y, z).intersects(box.move(0, lift, 0)))
                            lift = y + part.maxY - box.minY;
                    }
                }
        return lift;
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

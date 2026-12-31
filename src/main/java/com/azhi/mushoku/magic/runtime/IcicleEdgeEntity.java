package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry;
import com.azhi.mushoku.magic.core.IcicleEdge;
import com.azhi.mushoku.magic.core.IcicleEdge.Sweep;
import com.azhi.mushoku.registry.ModEntities;
import java.util.Comparator;
import java.util.HashSet;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The server advances a single five-block front. The client spins its mesh independently of packet rate. */
public final class IcicleEdgeEntity extends SpellProjectile {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private static final EntityDataAccessor<Float> YAW =
            SynchedEntityData.defineId(IcicleEdgeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TRAVEL =
            SynchedEntityData.defineId(IcicleEdgeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> STOPPED =
            SynchedEntityData.defineId(IcicleEdgeEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> PITCH =
            SynchedEntityData.defineId(IcicleEdgeEntity.class, EntityDataSerializers.FLOAT);
    private static final double EPS = 1e-7;
    private final Set<UUID> struck = new HashSet<>();
    private long fired;
    private double travelled;

    public IcicleEdgeEntity(EntityType<? extends IcicleEdgeEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(YAW, 0f).define(TRAVEL, 0f).define(STOPPED, -1L).define(PITCH, 0f);
    }

    public CastGeometry.Aim aim() { return CastGeometry.look(entityData.get(YAW), entityData.get(PITCH)); }
    public double distance() { return entityData.get(TRAVEL); }
    public long stopped() { return entityData.get(STOPPED); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var edge = new IcicleEdgeEntity(ModEntities.ICICLE_EDGE.get(), level);
        edge.attackFrom(caster);
        edge.setPos(caster.getEyePosition());
        edge.entityData.set(YAW, caster.getYRot());
        edge.entityData.set(PITCH, caster.getXRot());
        edge.fired = level.getGameTime();
        if (!level.addFreshEntity(edge)) return false;
        level.playSound(null, edge.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1, 1.3f);
        level.playSound(null, edge.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .75f, 1.6f);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (stopped() >= 0) {
            if (now - stopped() >= IcicleEdge.SHATTER_TICKS) discard();
        } else if (!(getOwner() instanceof ServerPlayer owner) || owner.level() != level
                || !owner.isAlive() || owner.isSpectator()) {
            discard();
        } else if (now > fired) {
            advance(level, owner);
        }
    }

    private double contact(Sweep sweep, AABB box) {
        return sweep.contact(box.minX - getX(), box.minY - getY(), box.minZ - getZ(),
                box.maxX - getX(), box.maxY - getY(), box.maxZ - getZ());
    }

    private void advance(ServerLevel level, ServerPlayer owner) {
        var aim = aim();
        var sweep = new Sweep(aim, Math.min(IcicleEdge.SPEED, IcicleEdge.RANGE - travelled));
        var f = aim.forward();
        var forward = new Vec3(f.x(), f.y(), f.z());
        var bounds = new AABB(position(), position().add(forward.scale(sweep.step()))).inflate(
                Math.abs(aim.right().x()) * IcicleEdge.WIDTH * .5 + EPS, EPS,
                Math.abs(aim.right().z()) * IcicleEdge.WIDTH * .5 + EPS);
        double stop = cut(level, owner, sweep, bounds);
        var damage = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(WATER), this, owner);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == owner || !target.isAlive() || !target.isPickable() || target.isSpectator()
                    || target instanceof ArmorStand || owner.isAlliedTo(target)
                    || target instanceof Player p && (p.isCreative() || !owner.canHarmPlayer(p))) continue;
            if (contact(sweep, target.getBoundingBox()) < stop - EPS && struck.add(target.getUUID()))
                target.hurt(damage, IcicleEdge.DAMAGE);
        }
        double step = Math.min(stop, sweep.step());
        setPos(position().add(forward.scale(step)));
        travelled += step;
        entityData.set(TRAVEL, (float) travelled);
        if (stop != IcicleEdge.MISS || travelled >= IcicleEdge.RANGE - EPS) {
            entityData.set(STOPPED, level.getGameTime());
            level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .9f, 1.28f);
        }
    }

    private record Cut(double distance, BlockPos pos, BlockState state) {}

    private double contact(ServerLevel level, Sweep sweep, CollisionContext context, BlockPos pos, BlockState state) {
        if (state.isAir() || state == state.getFluidState().createLegacyBlock()) return IcicleEdge.MISS;
        var shape = state.getCollisionShape(level, pos, context);
        // A torch, for example, has an outline but no solid collision shape.
        if (shape.isEmpty()) shape = state.getShape(level, pos, context);
        double distance = IcicleEdge.MISS;
        for (var box : shape.toAabbs()) distance = Math.min(distance, contact(sweep, box.move(pos)));
        return distance;
    }

    private double cut(ServerLevel level, ServerPlayer owner, Sweep sweep, AABB bounds) {
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max)) return 0;
        var context = CollisionContext.of(this);
        var cuts = new PriorityQueue<>(Comparator.comparingDouble(Cut::distance).thenComparing(Cut::pos));
        double stop = IcicleEdge.MISS;
        // Find the earliest obstruction across the entire width before allowing any removals.
        for (var cursor : BlockPos.betweenClosed(min, max)) {
            var pos = cursor.immutable();
            var magic = ConfinementData.collision(level, pos, context, EarthCollision.at(level, pos, Shapes.empty()));
            for (var box : magic.toAabbs()) stop = Math.min(stop, contact(sweep, box.move(pos)));
            var state = level.getBlockState(pos);
            double distance = contact(level, sweep, context, pos, state);
            if (distance == IcicleEdge.MISS) continue;
            if (!canCut(level, owner, pos, state)) stop = Math.min(stop, distance);
            else cuts.add(new Cut(distance, pos, state));
        }
        while (!cuts.isEmpty()) {
            var hit = cuts.remove();
            if (hit.distance >= stop - EPS) break;
            var current = level.getBlockState(hit.pos);
            if (current != hit.state) {
                // Breaking a neighbour can detach a torch or reshape a connected pane.
                // Re-sort its actual contact, but never approve a replacement block.
                if (current.isAir() || current == current.getFluidState().createLegacyBlock()) continue;
                if (!current.is(hit.state.getBlock()) || !canCut(level, owner, hit.pos, current)) return hit.distance;
                double distance = contact(level, sweep, context, hit.pos, current);
                if (distance < stop) cuts.add(new Cut(distance, hit.pos, current));
                continue;
            }
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, hit.pos, hit.state, owner)).isCanceled()
                    || level.getBlockState(hit.pos) != hit.state
                    || !canCut(level, owner, hit.pos, hit.state)
                    || !level.destroyBlock(hit.pos, true, owner)) return hit.distance;
        }
        return stop;
    }

    private static boolean canCut(ServerLevel level, ServerPlayer owner, BlockPos pos, BlockState state) {
        // Apply survival empty-hand rules even to a creative caster holding a pickaxe.
        // Level.destroyBlock uses the empty tool for loot, including glass with no drops.
        return !state.hasBlockEntity() && !state.requiresCorrectToolForDrops() && state.getDestroySpeed(level, pos) >= 0
                && owner.mayBuild() && owner.mayInteract(level, pos) && level.getWorldBorder().isWithinBounds(pos)
                && !level.captureBlockSnapshots && !level.restoringBlockSnapshots;
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}

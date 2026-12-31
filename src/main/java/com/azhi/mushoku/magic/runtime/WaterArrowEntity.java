package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.WaterArrow;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The tracked point is the leading tip. The shaft and spray are purely visual. */
public final class WaterArrowEntity extends SpellProjectile {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private Vec3 palm;
    private Vec3 direction;
    private int age;

    public WaterArrowEntity(EntityType<? extends WaterArrowEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    static boolean launch(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        var arrow = new WaterArrowEntity(ModEntities.WATER_ARROW.get(), level);
        arrow.attackFrom(caster);
        Vec3 eye = caster.getEyePosition();
        Vec3 forward = caster.getLookAngle().normalize();
        arrow.palm = CastAnchor.hand(caster, 1, 1);
        // The sight ray only selects an aim point. The real path starts at the hand,
        // including a check for a thin obstruction between the eyes and the palm.
        HitResult blocked = arrow.trace(level, eye, arrow.palm, caster);
        Vec3 aim = arrow.trace(level, eye, eye.add(forward.scale(WaterArrow.RANGE)), caster).getLocation();
        Vec3 offset = aim.subtract(arrow.palm);
        arrow.direction = offset.dot(forward) > 0 ? offset.normalize() : forward;
        arrow.setPos(arrow.palm);
        arrow.setDeltaMovement(arrow.direction.scale(WaterArrow.SPEED));
        if (!level.addFreshEntity(arrow)) return false;
        level.playSound(null, arrow.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, .45f, 1.9f);
        if (blocked.getType() != HitResult.Type.MISS) arrow.impact(level, caster, blocked);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        if (palm == null || !(getOwner() instanceof ServerPlayer caster) || caster.isRemoved() || caster.level() != level) {
            discard();
            return;
        }
        double distance = WaterArrow.distance(++age);
        Vec3 end = palm.add(direction.scale(distance));
        HitResult hit = trace(level, position(), end, caster);
        if (hit.getType() != HitResult.Type.MISS) impact(level, caster, hit);
        else {
            setPos(end);
            if (distance >= WaterArrow.RANGE) discard();
        }
    }

    private static boolean fire(BlockState state) {
        return state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE);
    }

    private HitResult trace(ServerLevel level, Vec3 start, Vec3 end, Entity caster) {
        // Vanilla shape clips exclude the final endpoint. Include that face without
        // extending the actual range or inflating panes and entity hitboxes.
        Vec3 beyond = end.add(end.subtract(start).normalize().scale(1e-7));
        var block = level.clip(new ClipContext(start, beyond, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this) {
            @Override public VoxelShape getBlockShape(BlockState state, BlockGetter world, BlockPos pos) {
                return fire(state) ? Shapes.block() : super.getBlockShape(state, world, pos);
            }
        });
        if (block.getType() == HitResult.Type.MISS || block.getLocation().distanceToSqr(start) > start.distanceToSqr(end) + 1e-10)
            block = BlockHitResult.miss(end, block.getDirection(), BlockPos.containing(end));
        return firstContact(level, start, end, caster, block);
    }

    private void impact(ServerLevel level, ServerPlayer caster, HitResult hit) {
        setPos(hit.getLocation());
        int edits = 0;
        long nanos = 0;
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target
                && target.isAlive() && !target.isSpectator() && !(target instanceof ArmorStand)) {
            if (target.isOnFire()) target.clearFire();
            if (!caster.isAlliedTo(target) && (!(target instanceof Player player)
                    || (!player.isCreative() && caster.canHarmPlayer(player)))) {
                var water = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER);
                target.hurt(new DamageSource(water, this, caster, palm), WaterArrow.DAMAGE);
            }
        } else if (hit instanceof BlockHitResult block && fire(level.getBlockState(block.getBlockPos()))) {
            long started = System.nanoTime();
            if (level.removeBlock(block.getBlockPos(), false)) edits = 1;
            nanos = System.nanoTime() - started;
        }
        WaterImpact.send(level, this, hit, edits, nanos);
        discard();
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}

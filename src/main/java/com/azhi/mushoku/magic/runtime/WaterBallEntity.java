package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.WaterBallFlight;
import com.azhi.mushoku.magic.core.CastGeometry;
import com.azhi.mushoku.registry.ModEntities;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class WaterBallEntity extends Projectile implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.water_ball.idle");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private double travelled;
    private Vec3 flightOrigin;
    private int age;

    public WaterBallEntity(EntityType<? extends WaterBallEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "flight", 0, state -> state.setAndContinue(IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        // Projectile restores its owner; the renderer also needs the initial flight vector.
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    static boolean launch(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        var ball = new WaterBallEntity(ModEntities.WATER_BALL.get(), level);
        Vec3 forward = caster.getLookAngle();
        Vec3 eye = caster.getEyePosition();
        Vec3 hand = CastAnchor.hand(caster, 1, 1);
        Vec3 end = eye.add(forward.scale(WaterBallFlight.RANGE));
        Vec3 target = ball.nearestHit(level, eye, end, caster).getLocation();
        var direction = CastGeometry.aim(CastAnchor.vector(forward), CastAnchor.vector(target.subtract(hand)),
                eye.distanceTo(target));
        var obstruction = level.clip(waterRay(eye, hand, caster));
        ball.setOwner(caster);
        ball.setPos(obstruction.getLocation());
        ball.setDeltaMovement(new Vec3(direction.x(), direction.y(), direction.z()).scale(WaterBallFlight.SPEED));
        if (!level.addFreshEntity(ball)) return false;
        if (obstruction.getType() == HitResult.Type.BLOCK) ball.impact(level, obstruction);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (WaterBallFlight.expired(++age)) {
            discard();
            return;
        }

        double step = WaterBallFlight.nextStep(travelled);
        Vec3 start = position();
        Vec3 direction = getDeltaMovement().normalize();
        if (flightOrigin == null) flightOrigin = start.subtract(direction.scale(travelled));
        double nextDistance = direction == Vec3.ZERO ? travelled : travelled + step;
        // Measure from the launch point so rounding 26 intermediate positions cannot shorten the last ray.
        Vec3 end = direction == Vec3.ZERO ? start : flightOrigin.add(direction.scale(nextDistance));
        HitResult hit = nearestHit(level, start, end, getOwner());
        if (hit.getType() != HitResult.Type.MISS) {
            impact(level, hit);
            return;
        }

        setPos(end);
        travelled = nextDistance;
        if (WaterBallFlight.remainingDistance(travelled) == 0) discard();
    }

    private static BlockState quenched(BlockState state) {
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) return Blocks.AIR.defaultBlockState();
        if (state.is(Blocks.LAVA) && state.getFluidState().isSource()) return Blocks.OBSIDIAN.defaultBlockState();
        return null;
    }

    // These two targets lack solid collision. Keep ordinary water and flowing lava transparent.
    private static ClipContext waterRay(Vec3 start, Vec3 end, Entity source) {
        return new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source) {
            @Override public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
                if (quenched(state) == null) return super.getBlockShape(state, level, pos);
                return state.is(Blocks.LAVA) ? state.getFluidState().getShape(level, pos) : Shapes.block();
            }
        };
    }

    private HitResult nearestHit(ServerLevel level, Vec3 start, Vec3 end, Entity excluded) {
        HitResult nearest = level.clip(waterRay(start, end, this));
        double limit = nearest.getType() == HitResult.Type.MISS
                ? Double.POSITIVE_INFINITY : start.distanceToSqr(nearest.getLocation());
        // Pad only the broad phase so targets touching the endpoint are considered.
        AABB candidates = new AABB(start, end).inflate(1.0E-7);
        for (Entity target : level.getEntities(this, candidates, e -> e != excluded && canHitEntity(e))) {
            AABB box = target.getBoundingBox();
            Vec3 point = box.contains(start) ? start : box.clip(start, end).orElse(null);
            if (point == null && box.distanceToSqr(end) == 0) point = end;
            if (point == null) continue;
            double distance = start.distanceToSqr(point);
            if (distance < limit) {
                nearest = new EntityHitResult(target, point);
                limit = distance;
            }
        }
        return nearest;
    }

    private void impact(ServerLevel level, HitResult hit) {
        int edits = 0;
        long editNanos = 0;
        if (hit instanceof EntityHitResult entityHit) onHitEntity(entityHit);
        else if (hit instanceof BlockHitResult block && !level.dimension().equals(Level.NETHER)) {
            var pos = block.getBlockPos();
            var replacement = quenched(level.getBlockState(pos));
            if (replacement != null) {
                long started = System.nanoTime();
                if (level.setBlockAndUpdate(pos, replacement)) edits = 1;
                editNanos = System.nanoTime() - started;
            }
        }
        WaterImpact.send(level, this, hit, edits, editNanos);
        discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        var holder = registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER);
        hit.getEntity().hurt(new DamageSource(holder, this, getOwner()), WaterBallFlight.DAMAGE);
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("Travelled", travelled);
        tag.putInt("FlightAge", age);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        travelled = tag.getDouble("Travelled");
        age = tag.getInt("FlightAge");
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}
}

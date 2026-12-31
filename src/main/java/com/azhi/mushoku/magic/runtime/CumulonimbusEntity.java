package com.azhi.mushoku.magic.runtime;

import static com.azhi.mushoku.magic.runtime.StormView.UNSET;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.StormGeometry;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.magic.runtime.StormStrikes.Strike;
import com.azhi.mushoku.registry.ModEntities;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One fixed, unsaved cloud. Only a successful chant starts its independent strike clock. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class CumulonimbusEntity extends Entity implements IEntityWithComplexSpawn {
    /** Marks vanilla lightning summoned by a cumulonimbus so the caster can be spared from it. */
    public static final String BOLT_TAG = Mushoku.MOD_ID + ".cumulonimbus";
    /** Spell damage lands this many ticks after the vanilla bolt, so the bolt's own effects (mob changes) happen first. */
    public static final int DAMAGE_DELAY = 2;
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private static final EntityDataAccessor<Integer> RETIRED_AT =
            SynchedEntityData.defineId(CumulonimbusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACTIVATED =
            SynchedEntityData.defineId(CumulonimbusEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> CANCELLED =
            SynchedEntityData.defineId(CumulonimbusEntity.class, EntityDataSerializers.LONG);
    private static final Set<CumulonimbusEntity> VISIBLE = new LinkedHashSet<>();

    private StormPlan plan;
    private long seed;
    private long born;
    private int chantTicks;
    private Strike strike;
    private int damageAt = -1;
    private double base, wall, top;
    /** The exact surface column selected when the chant begins. */
    private BlockPos lockedFoot;
    private UUID owner;
    /** The caster object at cast time; used when that player is not (or no longer) in the player list. */
    private java.lang.ref.WeakReference<ServerPlayer> casterRef = new java.lang.ref.WeakReference<>(null);
    private int ownerId = -1;
    private LightningBolt spawned;
    private StormView.Kind kind;

    public CumulonimbusEntity(EntityType<? extends CumulonimbusEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static CumulonimbusEntity begin(ServerPlayer caster, int chantTicks) {
        return createCloud(caster, aim(caster), caster.serverLevel().random.nextLong(), chantTicks, StormView.Kind.CUMULONIMBUS);
    }

    static CumulonimbusEntity beginSquall(ServerPlayer caster, int chantTicks) {
        return createCloud(caster, aim(caster, StormParams.SQUALL), caster.serverLevel().random.nextLong(),
                chantTicks, StormView.Kind.SQUALL);
    }

    static CumulonimbusEntity beginLightning(ServerPlayer caster, int chantTicks) {
        return createCloud(caster, aim(caster, StormParams.LIGHTNING), caster.serverLevel().random.nextLong(),
                chantTicks, StormView.Kind.LIGHTNING);
    }

    /** Spawns a cloud centred over {@code target}'s column. Visible to tests and the capture command. */
    public static CumulonimbusEntity summon(ServerPlayer caster, Vec3 target, long seed) {
        var storm = createCloud(caster, target, seed, 0, StormView.Kind.CUMULONIMBUS);
        return storm != null && storm.activate(caster) ? storm : null;
    }

    /** Test and capture entry point for the compact king-rank Lightning profile. */
    public static CumulonimbusEntity summonLightning(ServerPlayer caster, Vec3 target, long seed) {
        var storm = createCloud(caster, target, seed, 0, StormView.Kind.LIGHTNING);
        return storm != null && storm.activate(caster) ? storm : null;
    }

    private static CumulonimbusEntity createCloud(ServerPlayer caster, Vec3 target, long seed, int chantTicks,
                                                  StormView.Kind kind) {
        var level = caster.serverLevel();
        var p = kind.params;
        int x = Mth.floor(target.x), z = Mth.floor(target.z);
        var foot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
        double ground = foot.getY();
        double highest = ground;
        int step = 4, r = (int) Math.ceil(p.radius());
        for (int dx = -r; dx <= r; dx += step)
            for (int dz = -r; dz <= r; dz += step)
                if (dx * dx + dz * dz <= r * r && level.hasChunkAt(new BlockPos(x + dx, 0, z + dz)))
                    highest = Math.max(highest, surface(level, x + dx, z + dz));
        var h = StormGeometry.heights(ground, highest, level.getMaxBuildHeight(), level.dimension() == Level.OVERWORLD, p);
        var storm = new CumulonimbusEntity(ModEntities.CUMULONIMBUS.get(), level);
        storm.setPos(x + 0.5, h.base(), z + 0.5);
        storm.lockedFoot = foot;
        storm.base = h.base();
        storm.wall = h.wall();
        storm.top = h.top();
        storm.seed = seed;
        storm.born = level.getGameTime();
        storm.chantTicks = chantTicks;
        storm.owner = caster.getUUID();
        storm.ownerId = caster.getId();
        storm.kind = kind;
        storm.casterRef = new java.lang.ref.WeakReference<>(caster);
        storm.plan = new StormPlan(seed, p);
        if (!level.addFreshEntity(storm)) return null;
        VISIBLE.add(storm);
        storm.broadcast(storm.view());
        return storm;
    }

    boolean activate(ServerPlayer player) {
        if (isRemoved() || player.level() != level() || !owner.equals(player.getUUID()) || active() || cancelled()) return false;
        entityData.set(ACTIVATED, level().getGameTime());
        broadcast(view());
        return true;
    }

    void cancelFormation() {
        if (active() || cancelled() || !VISIBLE.contains(this)) return;
        entityData.set(CANCELLED, level().getGameTime());
        broadcast(view());
    }

    /** First block along the look within range, else the range end; the storm stands over that column. */
    static Vec3 aim(ServerPlayer caster) {
        return aim(caster, StormParams.DEFAULT);
    }

    private static Vec3 aim(ServerPlayer caster, StormParams params) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        double[] end = StormGeometry.rangeEnd(new double[] {eye.x, eye.y, eye.z}, new double[] {look.x, look.y, look.z},
                params.range());
        var hit = caster.level().clip(new ClipContext(eye, new Vec3(end[0], end[1], end[2]),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)));
        return hit.getType() == HitResult.Type.MISS ? new Vec3(end[0], end[1], end[2]) : Vec3.atBottomCenterOf(hit.getBlockPos());
    }

    private static double surface(Level level, int x, int z) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z)).getY();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RETIRED_AT, -1);
        builder.define(ACTIVATED, UNSET);
        builder.define(CANCELLED, UNSET);
    }

    public StormPlan plan() { return plan; }
    public long seed() { return seed; }
    public BlockPos foot() { return lockedFoot; }
    public double ground() { return lockedFoot.getY(); }
    public double base() { return base; }
    public double wall() { return wall; }
    public double top() { return top; }
    public int ownerId() { return ownerId; }
    public UUID owner() { return owner; }
    public int retiredAt() { return entityData.get(RETIRED_AT); }

    /** Vanilla lightning this cloud has spawned so far. */
    public int boltsSpawned() { return spawned == null ? 0 : 1; }

    /** Blocks the vanilla lightning set on fire (the only block changes; the mod itself writes none). */
    public int blocksSetOnFire() { return spawned == null ? 0 : spawned.getBlocksSetOnFire(); }

    public boolean active() { return entityData.get(ACTIVATED) != UNSET; }
    public boolean cancelled() { return entityData.get(CANCELLED) != UNSET; }
    public long born() { return born; }
    public long cancelledAt() { return entityData.get(CANCELLED); }
    public int ageTicks() { return active() ? (int)(level().getGameTime() - entityData.get(ACTIVATED)) : -1; }
    public double age(float partial) { return active() ? ageTicks() + (double)partial : -1; }

    public StormPlan.Cloud cloud(float partial) {
        return view().cloud(plan, level().getGameTime(), partial);
    }

    public List<Strike> strikes() { return strike == null ? List.of() : List.of(strike); }

    /** Stops striking now and breaks up over the normal clearing time. */
    public void retire() {
        if (retiredAt() >= 0 || !plan.params().rainOnly() && ageTicks() >= plan.params().finale()) return;
        entityData.set(RETIRED_AT, ageTicks());
        broadcast(view());
    }

    private int endTick() {
        int retired = retiredAt();
        return retired < 0 ? plan.params().clearEnd() : Math.min(plan.params().clearEnd(), retired + plan.retireTicks());
    }

    private long expiresAt() {
        if (active()) return entityData.get(ACTIVATED) + endTick();
        return (cancelled() ? cancelledAt() : born + chantTicks) + plan.params().cancelTicks();
    }

    private StormView view() {
        long end = isRemoved() && getRemovalReason().shouldDestroy() ? level().getGameTime() : expiresAt();
        return new StormView(level().dimension().location(), getUUID(), lockedFoot, base, wall, top, seed, born,
                chantTicks, kind, entityData.get(ACTIVATED), cancelledAt(), retiredAt(), end, strikes());
    }

    private void broadcast(CustomPacketPayload packet) {
        if (!(level() instanceof ServerLevel level)) return;
        for (var viewer : level.players()) {
            double distance = Math.hypot(viewer.getX() - getX(), viewer.getZ() - getZ());
            if (plan.visibility(distance) > 0) PacketDistributor.sendToPlayer(viewer, packet);
        }
    }

    /** VISIBLE also covers rain at the edge when the cloud's own chunk is no longer ticking. */
    static StormRain.Exposure exposure(LivingEntity target) {
        var result = StormRain.Exposure.DRY;
        if (VISIBLE.isEmpty()) return result;
        var level = target.level();
        var box = target.getBoundingBox();
        int surface = Integer.MIN_VALUE;
        for (var storm : VISIBLE) {
            if (storm.level() != level || box.minY >= storm.base) continue;
            if (!storm.plan.rainsAt(storm.ageTicks(), storm.retiredAt(),
                    target.getX() - storm.getX(), target.getZ() - storm.getZ())) continue;
            if (surface == Integer.MIN_VALUE) {
                var pos = target.blockPosition();
                if (!level.hasChunkAt(pos)) return result;
                surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
            }
            if (surface >= Math.min(box.maxY, storm.base)) continue;
            // A thunderstorm may have been added first. Only Squall puts out fires.
            if (storm.kind == StormView.Kind.SQUALL) return StormRain.Exposure.SQUALL;
            result = StormRain.Exposure.THUNDERSTORM;
        }
        return result;
    }

    @SubscribeEvent public static void refreshViews(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || VISIBLE.isEmpty() || !level.tickRateManager().runsNormally()) return;
        long now = level.getGameTime();
        // A fire protection listener can add or remove a cloud during this pass.
        for (var storm : List.copyOf(VISIBLE)) {
            if (storm.level() != level || !VISIBLE.contains(storm)) continue;
            if (now >= storm.expiresAt()) {
                VISIBLE.remove(storm);
                continue;
            }
            if (now > storm.born && (now - storm.born) % 20 == 0) storm.broadcast(storm.view());
            if (storm.kind == StormView.Kind.SQUALL && storm.plan.rain(storm.ageTicks()) > 0)
                SquallFire.extinguish(level, storm.caster(level), storm.lockedFoot, storm.base);
        }
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (plan == null) { // Created without a caster, e.g. by /summon: nothing to play.
            discard();
            return;
        }
        if (!active()) {
            if (cancelled() && level.getGameTime() - cancelledAt() >= plan.params().cancelTicks()) discard();
            return;
        }
        int age = ageTicks();
        if (retiredAt() < 0 && strike == null && !plan.at(age).isEmpty()) strike(level, age);
        if (damageAt >= 0 && age >= damageAt) {
            damageAt = -1;
            damage(level);
        }
        if (age >= endTick()) discard();
    }

    private void strike(ServerLevel level, int age) {
        if (!level.isLoaded(lockedFoot)) return;
        var lightning = EntityType.LIGHTNING_BOLT.create(level);
        if (lightning == null) return;
        lightning.moveTo(Vec3.atBottomCenterOf(lockedFoot));
        lightning.addTag(BOLT_TAG);
        lightning.addTag(BOLT_TAG + "." + owner);
        var caster = caster(level);
        if (caster != null) lightning.setCause(caster);
        if (!level.addFreshEntity(lightning)) return;
        spawned = lightning;
        strike = new Strike(0, lockedFoot, lightning.getUUID());
        damageAt = age + DAMAGE_DELAY;
        broadcast(new StormStrikes(level.dimension().location(), getUUID(), age, strikes()));
    }

    private void damage(ServerLevel level) {
        if (!level.isLoaded(lockedFoot)) return;
        double reach = plan.params().finaleRadius();
        Vec3 at = Vec3.atBottomCenterOf(lockedFoot);
        var box = new AABB(at.x - reach, at.y - 3, at.z - reach, at.x + reach, at.y + 6, at.z + reach);
        Entity cause = caster(level);
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER),
                null, cause);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (target.getUUID().equals(owner)) continue;
            if (!plan.reaches(plan.finale(), Math.hypot(target.getX() - at.x, target.getZ() - at.z))) continue;
            target.hurt(source, plan.params().damage());
        }
        // Lightning's terrain burst is server-authoritative. The calculator destroys blocks while
        // suppressing vanilla entity damage and knockback, so the water hit above remains the only
        // spell damage and cannot be doubled by the explosion.
        if (kind == StormView.Kind.LIGHTNING) {
            var calculator = new SimpleExplosionDamageCalculator(true, false, Optional.empty(), Optional.empty());
            level.explode(caster(level), source, calculator, at, (float) plan.params().explosionRadius(), false,
                    Level.ExplosionInteraction.BLOCK);
        }
    }

    private ServerPlayer caster(ServerLevel level) {
        if (owner == null) return null;
        var online = level.getServer().getPlayerList().getPlayer(owner);
        if (online != null) return online.level() == level ? online : null;
        var original = casterRef.get();
        return original != null && original.level() == level && !original.isRemoved() && !original.hasDisconnected() ? original : null;
    }

    /** The caster is never struck by their own storm's vanilla lightning. */
    @SubscribeEvent
    public static void spareCaster(EntityStruckByLightningEvent event) {
        var lightning = event.getLightning();
        if (lightning.getTags().contains(BOLT_TAG) && (lightning.getCause() == event.getEntity()
                || lightning.getTags().contains(BOLT_TAG + "." + event.getEntity().getUUID()))) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { VISIBLE.clear(); }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) VISIBLE.removeIf(storm -> storm.level() == level);
    }

    @Override public void remove(RemovalReason reason) {
        super.remove(reason);
        if (level() instanceof ServerLevel && reason.shouldDestroy() && VISIBLE.remove(this)
                && level().getGameTime() < expiresAt()) broadcast(view());
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        buf.writeLong(seed);
        buf.writeLong(born);
        buf.writeDouble(ground());
        buf.writeDouble(base);
        buf.writeDouble(wall);
        buf.writeDouble(top);
        buf.writeVarInt(ownerId);
        buf.writeVarInt(chantTicks);
        buf.writeEnum(kind);
        buf.writeCollection(strikes(), (out, hit) -> hit.write(out));
    }

    @Override public void readSpawnData(RegistryFriendlyByteBuf buf) {
        seed = buf.readLong();
        born = buf.readLong();
        lockedFoot = BlockPos.containing(getX(), buf.readDouble(), getZ());
        base = buf.readDouble();
        wall = buf.readDouble();
        top = buf.readDouble();
        ownerId = buf.readVarInt();
        chantTicks = buf.readVarInt();
        kind = buf.readEnum(StormView.Kind.class);
        for (var hit : buf.readList(Strike::read)) {
            if (!kind.params.rainOnly() && hit.index() == 0 && lockedFoot.equals(hit.foot())) strike = hit;
        }
        plan = new StormPlan(seed, kind.params);
    }
}

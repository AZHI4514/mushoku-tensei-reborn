package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.Bolt;
import com.azhi.mushoku.magic.core.storm.StormGeometry;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.registry.ModEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The cloud of 豪雷积雨云. Never saved: it plays its 34-second timeline and removes itself. Every client replays the
 * same {@link StormPlan} from the seed in the spawn data; the server only settles the strikes.
 */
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
    /** The newest cloud of each caster, so a new cast can replace the old one. */
    private static final Map<UUID, CumulonimbusEntity> NEWEST = new HashMap<>();

    private StormPlan plan;
    private long seed;
    private long born;
    private double ground, base, wall, top;
    private UUID owner;
    /** The caster object at cast time; used when that player is not (or no longer) in the player list. */
    private java.lang.ref.WeakReference<ServerPlayer> casterRef = new java.lang.ref.WeakReference<>(null);
    private int ownerId = -1;
    private final java.util.List<LightningBolt> spawned = new java.util.ArrayList<>();

    public CumulonimbusEntity(EntityType<? extends CumulonimbusEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** The spell effect {@code mushoku_tensei_reborn:cumulonimbus}. */
    static boolean summon(ServerPlayer caster) {
        return summon(caster, aim(caster), caster.serverLevel().random.nextLong()) != null;
    }

    /** Spawns a cloud centred over {@code target}'s column. Visible to tests and the capture command. */
    public static CumulonimbusEntity summon(ServerPlayer caster, Vec3 target, long seed) {
        var level = caster.serverLevel();
        var p = StormParams.DEFAULT;
        int x = Mth.floor(target.x), z = Mth.floor(target.z);
        double ground = surface(level, x, z);
        double highest = ground;
        int step = 4, r = (int) Math.ceil(p.radius());
        for (int dx = -r; dx <= r; dx += step)
            for (int dz = -r; dz <= r; dz += step)
                if (dx * dx + dz * dz <= r * r && level.hasChunkAt(new BlockPos(x + dx, 0, z + dz)))
                    highest = Math.max(highest, surface(level, x + dx, z + dz));
        var h = StormGeometry.heights(ground, highest, level.getMaxBuildHeight(), p);
        var storm = new CumulonimbusEntity(ModEntities.CUMULONIMBUS.get(), level);
        storm.setPos(x + 0.5, h.base(), z + 0.5);
        storm.ground = ground;
        storm.base = h.base();
        storm.wall = h.wall();
        storm.top = h.top();
        storm.seed = seed;
        storm.born = level.getGameTime();
        storm.owner = caster.getUUID();
        storm.ownerId = caster.getId();
        storm.casterRef = new java.lang.ref.WeakReference<>(caster);
        storm.plan = new StormPlan(seed, p);
        var previous = NEWEST.get(caster.getUUID());
        if (!level.addFreshEntity(storm)) return null;
        if (previous != null && !previous.isRemoved()) previous.retire();
        NEWEST.put(caster.getUUID(), storm);
        return storm;
    }

    /** First block along the look within range, else the range end; the storm stands over that column. */
    static Vec3 aim(ServerPlayer caster) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        double[] end = StormGeometry.rangeEnd(new double[] {eye.x, eye.y, eye.z}, new double[] {look.x, look.y, look.z},
                StormParams.DEFAULT.range());
        var hit = caster.level().clip(new ClipContext(eye, new Vec3(end[0], end[1], end[2]),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return hit.getType() == HitResult.Type.MISS ? new Vec3(end[0], end[1], end[2]) : hit.getLocation();
    }

    private static double surface(Level level, int x, int z) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z)).getY();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RETIRED_AT, -1);
    }

    public StormPlan plan() { return plan; }
    public long seed() { return seed; }
    public double ground() { return ground; }
    public double base() { return base; }
    public double wall() { return wall; }
    public double top() { return top; }
    public int ownerId() { return ownerId; }
    public UUID owner() { return owner; }
    public int retiredAt() { return entityData.get(RETIRED_AT); }

    /** Vanilla lightning this cloud has spawned so far. */
    public int boltsSpawned() { return spawned.size(); }

    /** Blocks the vanilla lightning set on fire (the only block changes; the mod itself writes none). */
    public int blocksSetOnFire() { return spawned.stream().mapToInt(LightningBolt::getBlocksSetOnFire).sum(); }

    /** Age in ticks since S+0, computed from the shared game clock so late-joining clients stay in step. */
    public double age(float partial) {
        return level().getGameTime() - born + (double) partial;
    }

    public int ageTicks() { return (int) (level().getGameTime() - born); }

    /** Stops striking now and breaks up over the normal clearing time. */
    public void retire() {
        if (retiredAt() < 0 && ageTicks() < plan.params().finale()) entityData.set(RETIRED_AT, ageTicks());
    }

    private int endTick() {
        int retired = retiredAt();
        return retired < 0 ? plan.params().clearEnd() : Math.min(plan.params().clearEnd(), retired + plan.retireTicks());
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (plan == null) { // Created without a caster, e.g. by /summon: nothing to play.
            discard();
            return;
        }
        int age = ageTicks();
        int retired = retiredAt();
        if (retired < 0 || age < retired) for (Bolt bolt : plan.at(age)) strike(level, bolt);
        int settled = age - DAMAGE_DELAY;
        if (settled >= 0 && (retired < 0 || settled < retired)) for (Bolt bolt : plan.at(settled)) damage(level, bolt);
        if (age >= endTick()) discard();
    }

    /** The column a bolt lands on: the top of the motion-blocking heightmap under its offset. */
    public BlockPos foot(Bolt bolt) {
        int x = Mth.floor(getX() + bolt.dx()), z = Mth.floor(getZ() + bolt.dz());
        return level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
    }

    private void strike(ServerLevel level, Bolt bolt) {
        var foot = foot(bolt);
        if (!level.isLoaded(foot)) return;
        var lightning = EntityType.LIGHTNING_BOLT.create(level);
        if (lightning == null) return;
        lightning.moveTo(Vec3.atBottomCenterOf(foot));
        lightning.addTag(BOLT_TAG);
        if (caster(level) instanceof ServerPlayer player) lightning.setCause(player);
        if (level.addFreshEntity(lightning)) spawned.add(lightning);
    }

    private void damage(ServerLevel level, Bolt bolt) {
        var foot = foot(bolt);
        if (!level.isLoaded(foot)) return;
        double reach = bolt.kind() == Bolt.Kind.FINALE ? plan.params().finaleRadius() : plan.params().hitRadius();
        Vec3 at = Vec3.atBottomCenterOf(foot);
        var box = new AABB(at.x - reach, at.y - 3, at.z - reach, at.x + reach, at.y + 6, at.z + reach);
        Entity cause = caster(level);
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER),
                null, cause);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (target.getUUID().equals(owner)) continue;
            if (!plan.reaches(bolt, Math.hypot(target.getX() - at.x, target.getZ() - at.z))) continue;
            target.hurt(source, plan.params().damage());
        }
    }

    private Entity caster(ServerLevel level) {
        if (owner == null) return null;
        var online = level.getServer().getPlayerList().getPlayer(owner);
        if (online != null) return online;
        var original = casterRef.get();
        return original != null && !original.isRemoved() && !original.hasDisconnected() ? original : null;
    }

    /** The caster is never struck by their own storm's vanilla lightning. */
    @SubscribeEvent
    public static void spareCaster(EntityStruckByLightningEvent event) {
        var lightning = event.getLightning();
        if (lightning.getTags().contains(BOLT_TAG) && lightning.getCause() != null
                && lightning.getCause() == event.getEntity()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { NEWEST.clear(); }

    @Override public void remove(RemovalReason reason) {
        super.remove(reason);
        if (owner != null) NEWEST.remove(owner, this);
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
        buf.writeDouble(ground);
        buf.writeDouble(base);
        buf.writeDouble(wall);
        buf.writeDouble(top);
        buf.writeVarInt(ownerId);
    }

    @Override public void readSpawnData(RegistryFriendlyByteBuf buf) {
        seed = buf.readLong();
        born = buf.readLong();
        ground = buf.readDouble();
        base = buf.readDouble();
        wall = buf.readDouble();
        top = buf.readDouble();
        ownerId = buf.readVarInt();
        plan = new StormPlan(seed, StormParams.DEFAULT);
    }
}

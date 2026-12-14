package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.Bolt;
import com.azhi.mushoku.magic.core.storm.StormGeometry;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.magic.core.storm.StormTargets;
import com.azhi.mushoku.magic.runtime.StormStrikes.Strike;
import com.azhi.mushoku.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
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
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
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
    private static final long UNSET = Long.MIN_VALUE;
    private static final EntityDataAccessor<Long> ACTIVATED =
            SynchedEntityData.defineId(CumulonimbusEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> CANCELLED =
            SynchedEntityData.defineId(CumulonimbusEntity.class, EntityDataSerializers.LONG);
    /** Only successfully activated storms can replace one another. */
    private static final Map<UUID, CumulonimbusEntity> NEWEST = new HashMap<>();

    private StormPlan plan;
    private long seed;
    private long born;
    private int chantTicks;
    private final StormTargets targets = new StormTargets();
    private final Map<Integer, Strike> strikes = new LinkedHashMap<>();
    private final Map<Integer, List<Strike>> pendingDamage = new HashMap<>();
    private double ground, base, wall, top;
    private UUID owner;
    /** The caster object at cast time; used when that player is not (or no longer) in the player list. */
    private java.lang.ref.WeakReference<ServerPlayer> casterRef = new java.lang.ref.WeakReference<>(null);
    private int ownerId = -1;
    private final List<LightningBolt> spawned = new ArrayList<>();

    public CumulonimbusEntity(EntityType<? extends CumulonimbusEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static CumulonimbusEntity begin(ServerPlayer caster, int chantTicks) {
        return createCloud(caster, aim(caster), caster.serverLevel().random.nextLong(), chantTicks);
    }

    /** Spawns a cloud centred over {@code target}'s column. Visible to tests and the capture command. */
    public static CumulonimbusEntity summon(ServerPlayer caster, Vec3 target, long seed) {
        var storm = createCloud(caster, target, seed, 0);
        return storm != null && storm.activate(caster) ? storm : null;
    }

    private static CumulonimbusEntity createCloud(ServerPlayer caster, Vec3 target, long seed, int chantTicks) {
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
        var h = StormGeometry.heights(ground, highest, level.getMaxBuildHeight(), level.dimension() == Level.OVERWORLD, p);
        var storm = new CumulonimbusEntity(ModEntities.CUMULONIMBUS.get(), level);
        storm.setPos(x + 0.5, h.base(), z + 0.5);
        storm.ground = ground;
        storm.base = h.base();
        storm.wall = h.wall();
        storm.top = h.top();
        storm.seed = seed;
        storm.born = level.getGameTime();
        storm.chantTicks = chantTicks;
        storm.owner = caster.getUUID();
        storm.ownerId = caster.getId();
        storm.casterRef = new java.lang.ref.WeakReference<>(caster);
        storm.plan = new StormPlan(seed, p);
        return level.addFreshEntity(storm) ? storm : null;
    }

    boolean activate(ServerPlayer player) {
        if (isRemoved() || player.level() != level() || !owner.equals(player.getUUID()) || active() || cancelled()) return false;
        entityData.set(ACTIVATED, level().getGameTime());
        var previous = NEWEST.put(owner, this);
        if (previous != null && !previous.isRemoved()) previous.retire();
        return true;
    }

    void cancelFormation() {
        if (!isRemoved() && !active() && !cancelled()) entityData.set(CANCELLED, level().getGameTime());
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
        builder.define(ACTIVATED, UNSET);
        builder.define(CANCELLED, UNSET);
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

    public boolean active() { return entityData.get(ACTIVATED) != UNSET; }
    public boolean cancelled() { return entityData.get(CANCELLED) != UNSET; }
    public long born() { return born; }
    public long cancelledAt() { return entityData.get(CANCELLED); }
    public int ageTicks() { return active() ? (int)(level().getGameTime() - entityData.get(ACTIVATED)) : -1; }
    public double age(float partial) { return active() ? ageTicks() + (double)partial : -1; }

    public StormPlan.Cloud cloud(float partial) {
        if (active()) return plan.active(age(partial), retiredAt());
        double now = level().getGameTime() + (double)partial;
        double end = cancelled() ? cancelledAt() : now;
        return plan.forming(end - born, Math.max(1, chantTicks), now - end);
    }

    public List<Strike> strikes() { return List.copyOf(strikes.values()); }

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
        if (!active()) {
            if (cancelled() && level.getGameTime() - cancelledAt() >= plan.params().cancelTicks()) discard();
            return;
        }
        int age = ageTicks();
        if (retiredAt() < 0 && age <= plan.params().finale()) {
            var due = plan.at(age);
            if (!due.isEmpty()) strikeBatch(level, due, age);
        }
        var settled = pendingDamage.remove(age);
        if (settled != null) for (var strike : settled) damage(level, strike);
        if (age >= endTick()) discard();
    }

    /** Seeded fallback column. Never load a chunk to find a landing site. */
    public BlockPos foot(Bolt bolt) {
        return surfaceAt(getX() + bolt.dx(), getZ() + bolt.dz());
    }

    private BlockPos surfaceAt(double x, double z) {
        var column = BlockPos.containing(x, 0, z);
        if (!level().hasChunkAt(column)) return null;
        return level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
    }

    private List<StormTargets.Candidate> candidates(ServerLevel level, ServerPlayer caster) {
        double r = plan.params().targetRadius();
        var bounds = new AABB(getX()-r, level.getMinBuildHeight(), getZ()-r, getX()+r, level.getMaxBuildHeight(), getZ()+r);
        var result = new ArrayList<StormTargets.Candidate>();
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, bounds, LivingEntity::isAlive)) {
            var candidate = new StormTargets.Candidate(mob.getUUID(), mob.getX()-getX(), mob.getZ()-getZ());
            if (!candidate.eligible(owner, r) || mob.isSpectator() || mob instanceof ArmorStand || !mob.isAttackable()) continue;
            if (mob instanceof Player player && (player.isCreative() || !level.getServer().isPvpAllowed()
                    || (caster != null && !player.canHarmPlayer(caster)))) continue;
            var groundPos = surfaceAt(mob.getX(), mob.getZ());
            if (groundPos == null || mob.getBoundingBox().maxY <= groundPos.getY() || mob.getY() >= groundPos.getY() + 6) continue;
            if (!safeFromCaster(groundPos, caster)) continue;
            result.add(candidate);
        }
        return result;
    }

    private void strikeBatch(ServerLevel level, List<Bolt> due, int age) {
        var caster = caster(level);
        var choices = candidates(level, caster);
        var batch = new ArrayList<Strike>();
        for (Bolt bolt : due) {
            var choice = targets.choose(bolt, choices);
            var proposed = choice.isEmpty() ? foot(bolt) : surfaceAt(getX()+choice.get().dx(), getZ()+choice.get().dz());
            var foot = safeFoot(proposed, caster);
            if (foot == null || !level.isLoaded(foot)) continue;
            var lightning = EntityType.LIGHTNING_BOLT.create(level);
            if (lightning == null) continue;
            lightning.moveTo(Vec3.atBottomCenterOf(foot));
            lightning.addTag(BOLT_TAG);
            lightning.addTag(BOLT_TAG + "." + owner);
            if (caster != null) lightning.setCause(caster);
            if (!level.addFreshEntity(lightning)) continue;
            spawned.add(lightning);
            choice.ifPresent(targets::record);
            int index = plan.bolts().indexOf(bolt);
            var strike = new Strike(index, foot, lightning.getUUID());
            strikes.put(index, strike);
            batch.add(strike);
        }
        if (batch.isEmpty()) return;
        pendingDamage.put(age + DAMAGE_DELAY, batch);
        PacketDistributor.sendToPlayersTrackingEntity(this,
                new StormStrikes(level.dimension().location(), getUUID(), age, batch));
    }

    /** Finds the closest loaded surface whose vanilla lightning hitbox does not intersect the caster. */
    private BlockPos safeFoot(BlockPos preferred, ServerPlayer caster) {
        if (preferred == null || safeFromCaster(preferred, caster)) return preferred;
        double radius = plan.params().targetRadius();
        BlockPos best = null;
        int bestSquared = Integer.MAX_VALUE;
        // Scan square perimeters until no unseen column can be nearer, even at a chunk edge.
        for (int ring = 1; ring <= 2 * radius && ring * ring < bestSquared; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                int step = Math.abs(dx) == ring ? 1 : 2 * ring;
                for (int dz = -ring; dz <= ring; dz += step) {
                    int squared = dx * dx + dz * dz;
                    if (squared >= bestSquared) continue;
                    int x = preferred.getX() + dx, z = preferred.getZ() + dz;
                    double rx = x + 0.5 - getX(), rz = z + 0.5 - getZ();
                    if (rx * rx + rz * rz > radius * radius) continue;
                    var candidate = surfaceAt(x, z);
                    if (candidate == null || !safeFromCaster(candidate, caster)) continue;
                    best = candidate;
                    bestSquared = squared;
                }
            }
        }
        return best;
    }

    private static boolean safeFromCaster(BlockPos foot, ServerPlayer caster) {
        if (caster == null) return true;
        // LightningBolt.tick measures from the bolt's exact position, not the whole block.
        Vec3 at = Vec3.atBottomCenterOf(foot);
        var hitArea = new AABB(at.x - 3, at.y - 3, at.z - 3, at.x + 3, at.y + 9, at.z + 3);
        return !hitArea.intersects(caster.getBoundingBox());
    }

    private void damage(ServerLevel level, Strike strike) {
        var bolt = plan.bolts().get(strike.index());
        var foot = strike.foot();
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
        buf.writeVarInt(chantTicks);
        buf.writeCollection(strikes.values(), (out, strike) -> strike.write(out));
    }

    @Override public void readSpawnData(RegistryFriendlyByteBuf buf) {
        seed = buf.readLong();
        born = buf.readLong();
        ground = buf.readDouble();
        base = buf.readDouble();
        wall = buf.readDouble();
        top = buf.readDouble();
        ownerId = buf.readVarInt();
        chantTicks = buf.readVarInt();
        for (var strike : buf.readList(Strike::read)) strikes.put(strike.index(), strike);
        plan = new StormPlan(seed, StormParams.DEFAULT);
    }
}

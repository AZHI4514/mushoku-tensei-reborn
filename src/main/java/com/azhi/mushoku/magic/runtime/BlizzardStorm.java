package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Blizzard;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A paid, world-anchored spray lives for one second, independently of the next chant. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class BlizzardStorm {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private static final List<BlizzardStorm> ACTIVE = new ArrayList<>();
    private final ServerLevel level;
    private final ServerPlayer owner;
    private final UUID id = UUID.randomUUID();
    private final Set<UUID> hit = new HashSet<>();
    private final long born;
    private final Vec3 origin;

    private BlizzardStorm(ServerPlayer caster) {
        owner = caster;
        level = caster.serverLevel();
        born = level.getGameTime();
        origin = caster.getBoundingBox().getCenter();
    }

    static boolean launch(ServerPlayer caster) {
        var spray = new BlizzardStorm(caster);
        ACTIVE.add(spray);
        spray.broadcast(List.of());
        var pos = BlockPos.containing(spray.origin);
        spray.level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.1f, .72f);
        spray.level.playSound(null, pos, SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 1.8f, .55f);
        return true;
    }

    private void broadcast(List<Vec3> points) {
        var packet = new BlizzardBurst(level.dimension().location(), id, born, origin, points);
        PacketDistributor.sendToPlayersNear(level, null, origin.x, origin.y, origin.z, 64, packet);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel world) ACTIVE.removeIf(spray -> spray.level == world);
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world) || !world.tickRateManager().runsNormally()) return;
        ACTIVE.removeIf(spray -> spray.level == world && spray.advance());
    }

    private boolean advance() {
        long age = level.getGameTime() - born;
        if (age <= 0) return false;
        if (age > Blizzard.END || !level.hasChunkAt(BlockPos.containing(origin))) return true;
        var radius = Blizzard.radius(age);
        var box = new AABB(origin, origin).inflate(radius + 1.0e-6);
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER),
                null, owner.level() == level && !owner.isRemoved() ? owner : null, origin);
        var impacts = new ArrayList<Vec3>();
        for (var target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            var uuid = target.getUUID();
            if (!target.isAlive() || target.isSpectator() || uuid.equals(owner.getUUID()) || hit.contains(uuid)) continue;
            AABB bounds = target.getBoundingBox();
            Vec3 point = new Vec3(target.getX(), Math.clamp(origin.y, bounds.minY, bounds.maxY), target.getZ());
            if (!Blizzard.reaches((int) age, origin.distanceTo(point)) || !clear(point)) continue;
            // Only the first contact counts, even if blocked or absorbed by a shield.
            hit.add(uuid);
            target.hurt(source, Blizzard.DAMAGE);
            if (impacts.size() < BlizzardBurst.MAX_IMPACTS) impacts.add(point);
        }
        // Let a new observer pick up the current wave without replaying its launch.
        if (!impacts.isEmpty() || age % 5 == 0) broadcast(impacts);
        return age >= Blizzard.END;
    }

    private boolean clear(Vec3 point) {
        var path = new AABB(origin, point);
        if (!level.hasChunksAt(BlockPos.containing(path.getMinPosition()), BlockPos.containing(path.getMaxPosition())))
            return false;
        return level.clip(new ClipContext(origin, point, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }
}

package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.Sandstorm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A stationary storm owns its exposure clocks, independent of later casts and its owner's location. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class SandstormField {
    private static final Map<ServerLevel, List<SandstormField>> FIELDS = new HashMap<>();
    private final SandstormView view;
    private final Map<UUID, Sandstorm.Exposure> exposure = new HashMap<>();

    private SandstormField(SandstormView view) {
        this.view = view;
    }

    static boolean activate(ServerPlayer caster) {
        var level = caster.serverLevel();
        var center = EarthTarget.acquire(caster, Sandstorm.RANGE);
        if (center == null) {
            PlayerSpells.message(caster, "sandstorm_aim");
            return false;
        }
        var view = new SandstormView(level.dimension().location(), UUID.randomUUID(), caster.getUUID(),
                center, level.getGameTime());
        FIELDS.computeIfAbsent(level, ignored -> new ArrayList<>()).add(new SandstormField(view));
        PacketDistributor.sendToPlayersInDimension(level, view);
        level.playSound(null, BlockPos.containing(center), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 2.8f, .54f);
        return true;
    }

    static List<SandstormView> current(ServerPlayer caster) {
        return FIELDS.getOrDefault(caster.serverLevel(), List.of()).stream().map(field -> field.view)
                .filter(v -> v.owner().equals(caster.getUUID())).toList();
    }

    private boolean contains(LivingEntity mob, long now) {
        var o = view.origin();
        return Sandstorm.contains(now - view.born(), mob.getX() - o.x, mob.getEyeY() - o.y, mob.getZ() - o.z);
    }

    private static boolean distant(LivingEntity mob, ServerPlayer player) {
        return mob.distanceToSqr(player) > Sandstorm.DETECTION * Sandstorm.DETECTION;
    }

    private static boolean hidden(LivingEntity mob, ServerPlayer player) {
        if (!(mob instanceof Enemy) || !(mob.level() instanceof ServerLevel level) || !distant(mob, player)) return false;
        for (var field : FIELDS.getOrDefault(level, List.of())) {
            if (field.contains(mob, level.getGameTime())) return true;
        }
        return false;
    }

    @SubscribeEvent public static void visibility(LivingVisibilityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getLookingEntity() instanceof LivingEntity mob && hidden(mob, player)) {
            event.modifyVisibility(0);
        }
    }

    @SubscribeEvent public static void target(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && hidden(event.getEntity(), player)) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    private void affect(ServerLevel level, long now) {
        long age = now - view.born();
        double radius = Sandstorm.radius(age);
        var o = view.origin();
        var area = new AABB(o.add(-radius, 0, -radius), o.add(radius, Sandstorm.HEIGHT, radius)).inflate(1e-6);
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (!entity.isAlive() || entity.isSpectator() || entity instanceof ArmorStand || !contains(entity, now)) continue;
            if (entity instanceof Mob mob && mob instanceof Enemy
                    && mob.getTarget() instanceof ServerPlayer player && distant(mob, player)) {
                mob.setTarget(null);
            }
            // MOTION_BLOCKING counts leaves and glass roofs, even where skylight passes through.
            // A skipped tick (shelter, leaving the cylinder or unloading) breaks continuous exposure.
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, entity.getBlockX(), entity.getBlockZ()) > entity.getEyeY()) continue;
            if (exposure.computeIfAbsent(entity.getUUID(), ignored -> new Sandstorm.Exposure()).tick(age)) {
                entity.hurt(level.damageSources().magic(), Sandstorm.DAMAGE);
            }
        }
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var fields = FIELDS.get(level);
        if (fields == null || !level.tickRateManager().runsNormally()) return;
        long now = level.getGameTime();
        fields.removeIf(field -> field.view.expired(now));
        if (fields.isEmpty()) FIELDS.remove(level);
        else for (var field : fields) field.affect(level, now);
    }

    private static void sync(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        for (var field : FIELDS.getOrDefault(level, List.of())) {
            if (!field.view.expired(level.getGameTime())) PacketDistributor.sendToPlayer(player, field.view);
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { sync(e); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { sync(e); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) { sync(e); }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) FIELDS.remove(level);
    }
}

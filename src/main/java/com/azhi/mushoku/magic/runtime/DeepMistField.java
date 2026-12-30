package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.DeepMist;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Transient, server-owned fog fields. No chunk tickets, status effects or global weather changes. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class DeepMistField {
    public static final double DETECTION_DISTANCE = 1.0;
    public static final int BELOW = 2, ABOVE = 9;
    private static final Map<ServerLevel, List<DeepMistView>> FIELDS = new HashMap<>();

    private DeepMistField() {}

    static boolean activate(ServerPlayer caster) {
        var level = caster.serverLevel();
        var view = new DeepMistView(level.dimension().location(), UUID.randomUUID(), caster.getUUID(),
                caster.position(), level.getGameTime());
        FIELDS.computeIfAbsent(level, ignored -> new ArrayList<>()).add(view);
        PacketDistributor.sendToPlayersInDimension(level, view);
        level.playSound(null, caster.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .72f, .72f);
        level.playSound(null, caster.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .28f, 1.6f);
        return true;
    }

    static List<DeepMistView> current(ServerPlayer caster) {
        return FIELDS.getOrDefault(caster.serverLevel(), List.of()).stream()
                .filter(view -> view.owner().equals(caster.getUUID())).toList();
    }

    private static boolean inside(DeepMistView view, Vec3 position) {
        double x = position.x - view.origin().x;
        double z = position.z - view.origin().z;
        return x * x + z * z <= (double) DeepMist.RADIUS * DeepMist.RADIUS
                && position.y >= view.origin().y - BELOW && position.y <= view.origin().y + ABOVE;
    }

    private static boolean inside(ServerLevel level, Vec3 position) {
        long now = level.getGameTime();
        return FIELDS.getOrDefault(level, List.of()).stream()
                .anyMatch(view -> !view.expired(now) && inside(view, position));
    }

    private static boolean restricted(LivingEntity hostile, ServerPlayer player) {
        if (!(hostile instanceof Enemy)) return false;
        if (!(hostile.level() instanceof ServerLevel level) || !inside(level, hostile.position())) return false;
        return hostile.distanceToSqr(player) > DETECTION_DISTANCE * DETECTION_DISTANCE;
    }

    @SubscribeEvent public static void visibility(LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLookingEntity() instanceof LivingEntity hostile)) return;
        if (restricted(hostile, player)) event.modifyVisibility(0);
    }

    @SubscribeEvent public static void target(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof LivingEntity hostile)
                || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player)) return;
        if (restricted(hostile, player)) event.setNewAboutToBeSetTarget(null);
    }

    private static void clearDistantTargets(ServerLevel level, List<DeepMistView> views) {
        for (var view : views) {
            var origin = view.origin();
            var area = new AABB(origin.x - DeepMist.RADIUS, origin.y - BELOW, origin.z - DeepMist.RADIUS,
                    origin.x + DeepMist.RADIUS, origin.y + ABOVE, origin.z + DeepMist.RADIUS);
            for (Mob hostile : level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof Enemy)) {
                if (!inside(view, hostile.position()) || !(hostile.getTarget() instanceof ServerPlayer player)) continue;
                if (hostile.distanceToSqr(player) > DETECTION_DISTANCE * DETECTION_DISTANCE) hostile.setTarget(null);
            }
        }
    }

    private static void sync(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)) return;
        var level = viewer.serverLevel();
        for (var view : FIELDS.getOrDefault(level, List.of())) {
            if (!view.expired(level.getGameTime())) PacketDistributor.sendToPlayer(viewer, view);
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { sync(e); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { sync(e); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) { sync(e); }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var views = FIELDS.get(level);
        if (views == null) return;
        views.removeIf(view -> view.expired(level.getGameTime()));
        if (views.isEmpty()) FIELDS.remove(level);
        else clearDistantTargets(level, views);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) FIELDS.remove(level);
    }
}

package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Transient, server-owned fog fields. No chunk tickets, status effects or global weather changes. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class DeepMistField {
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

    /** The most recently created bank for compatibility with callers that only need one view. */
    static DeepMistView current(ServerPlayer caster) {
        return FIELDS.getOrDefault(caster.serverLevel(), List.of()).stream()
                .filter(view -> view.owner().equals(caster.getUUID()))
                .max(java.util.Comparator.comparingLong(DeepMistView::born))
                .orElse(null);
    }

    static List<DeepMistView> active(ServerPlayer caster) {
        return FIELDS.getOrDefault(caster.serverLevel(), List.of()).stream()
                .filter(view -> view.owner().equals(caster.getUUID()))
                .toList();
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
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) FIELDS.remove(level);
    }
}

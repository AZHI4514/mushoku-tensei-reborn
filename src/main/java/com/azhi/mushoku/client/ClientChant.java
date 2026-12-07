package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.ChantPackets;
import com.azhi.mushoku.magic.core.CastingPose;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientChant {
    private static final ResourceLocation WATER_EFFECT = ResourceLocation.parse(Spell.WATER_EFFECT);
    private static final ResourceLocation STORM_EFFECT = ResourceLocation.parse(Spell.STORM_EFFECT);
    private static final KeyMapping KEY = new KeyMapping("key.mushoku_tensei_reborn.chant",
            GLFW.GLFW_KEY_R, "key.categories.gameplay");
    private static final KeyMapping NEXT = new KeyMapping("key.mushoku_tensei_reborn.next_spell",
            GLFW.GLFW_KEY_V, "key.categories.gameplay");
    private record Motion(long since, boolean releasing, float initialWeight, ResourceLocation spell,
                          ResourceLocation effect, int duration) {
        float weight(long tick, float partial) {
            float elapsed = tick - since + partial;
            return releasing ? CastingPose.lower(initialWeight, elapsed) : CastingPose.lift(elapsed);
        }
    }

    private static final Map<Integer, Motion> CASTERS = new HashMap<>();
    private static ClientLevel level;
    private static boolean held;

    private ClientChant() {}

    private static void useLevel(ClientLevel current) {
        if (level != current) {
            level = current;
            CASTERS.clear();
            while (KEY.consumeClick()) {
                // Discard presses queued in the previous world.
            }
            while (NEXT.consumeClick()) { /* Discard presses queued in the previous world. */ }
            held = false;
        }
    }

    @SubscribeEvent
    public static void receive(ChantPackets.StateReceived event) {
        var state = event.state;
        useLevel(Minecraft.getInstance().level);
        if (level == null) return;
        if (state.phase() == ChantPackets.Phase.CHANTING) {
            long start = level.getGameTime() - (state.totalTicks() - state.remainingTicks());
            CASTERS.compute(state.casterId(), (id, old) -> new Motion(
                    old == null || old.releasing() || !old.spell().equals(state.spell()) ? start : Math.min(old.since(), start),
                    false, 0, state.spell(), state.effect(), state.totalTicks()));
        } else {
            long now = level.getGameTime();
            CASTERS.computeIfPresent(state.casterId(), (id, old) -> old.releasing() ? old
                    : new Motion(now, true, old.weight(now, 0), old.spell(), old.effect(), old.duration()));
        }
    }

    public static float weight(Player player, float partial) {
        if (player.level() != level || !player.isAlive()) return 0;
        var motion = CASTERS.get(player.getId());
        return motion == null ? 0 : motion.weight(level.getGameTime(), partial);
    }

    public static double waterProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && WATER_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double stormProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && STORM_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    /** Chant length in ticks of the caster's current chant, 0 when not chanting. */
    public static int duration(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion == null ? 0 : motion.duration();
    }

    public static double progress(Player player, float partial) {
        if (player.level() != level || !player.isAlive()) return -1;
        var motion = CASTERS.get(player.getId());
        if (player == Minecraft.getInstance().player && !KEY.isDown()) return -1;
        if (motion == null || motion.releasing()) return -1;
        return Math.clamp((level.getGameTime() - motion.since() + partial) / motion.duration(), 0, 1);
    }

    public static boolean mayOpenMagicScreen(Minecraft mc) {
        if (mc.screen != null || mc.player == null || !mc.player.isAlive() || KEY.isDown() || held) return false;
        var motion = CASTERS.get(mc.player.getId());
        return motion == null || motion.releasing();
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY);
        event.register(NEXT);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        useLevel(mc.level);
        if (level == null || mc.player == null) return;
        boolean down = KEY.isDown() && mc.screen == null;
        while (KEY.consumeClick()) {
            if (down && !held && mc.player.isAlive()) {
                PacketDistributor.sendToServer(new ChantPackets.Start());
                held = true;
            }
        }
        if (held && (!down || !mc.player.isAlive())) {
            PacketDistributor.sendToServer(new ChantPackets.Interrupt());
            held = false;
        }
        while (NEXT.consumeClick()) {
            if (mc.screen == null && mc.player.isAlive()) PacketDistributor.sendToServer(new ChantPackets.Select(Optional.empty()));
        }
        if (mc.isPaused()) return;
        CASTERS.entrySet().removeIf(entry -> {
            if (!(level.getEntity(entry.getKey()) instanceof Player caster) || !caster.isAlive()) return true;
            var motion = entry.getValue();
            float weight = motion.weight(level.getGameTime(), 0);
            if (motion.releasing()) return weight <= 0;
            return false;
        });
    }
}

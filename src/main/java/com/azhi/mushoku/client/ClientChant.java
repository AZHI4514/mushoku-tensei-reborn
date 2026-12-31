package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.DeepMist;
import com.azhi.mushoku.magic.core.Flood;
import com.azhi.mushoku.magic.core.fire.FireRing;
import com.azhi.mushoku.magic.core.fire.HeatHand;
import com.azhi.mushoku.magic.core.SonicBoom;
import com.azhi.mushoku.magic.core.WindBlast;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.client.ui.MagicUi;
import com.azhi.mushoku.magic.runtime.ChantPackets;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.ChantClock;
import com.azhi.mushoku.magic.core.ChantText;
import com.azhi.mushoku.magic.core.CastingPose.Handoff;
import com.azhi.mushoku.magic.core.CastingPose.Pose;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientChant {
    private static final ResourceLocation WATER_SHIELD = ResourceLocation.parse(Spell.WATER_SHIELD);
    private static final ResourceLocation ICE_SMASH = ResourceLocation.parse(Spell.ICE_SMASH);
    private static final ResourceLocation WATER_ARROW = ResourceLocation.parse(Spell.WATER_ARROW);
    private static final ResourceLocation WATER_EFFECT = ResourceLocation.parse(Spell.WATER_EFFECT);
    private static final ResourceLocation HEAT_EFFECT = ResourceLocation.parse(Spell.HEAT_HAND);
    private static final ResourceLocation EX_HEALING_EFFECT = ResourceLocation.parse(Spell.EX_HEALING);
    private static final ResourceLocation HEALING_EFFECT = ResourceLocation.parse(Spell.HEALING);
    private static final ResourceLocation WIND_BLAST = ResourceLocation.parse(Spell.WIND_BLAST);
    private static final ResourceLocation BOOM_EFFECT = ResourceLocation.parse(Spell.SONIC_BOOM);
    private static final ResourceLocation SLICE_EFFECT = ResourceLocation.parse(Spell.FLAME_SLICE);
    private static final ResourceLocation TORNADO_EFFECT = ResourceLocation.parse(Spell.TORNADO);
    private static final ResourceLocation BLAST_EFFECT = ResourceLocation.parse(Spell.SONIC_BLAST);
    private static final ResourceLocation SPRAY_EFFECT = ResourceLocation.parse(Spell.FLAMETHROWER);
    private static final ResourceLocation ROCK_BULLET = ResourceLocation.parse(Spell.ROCK_BULLET);
    private static final ResourceLocation CANNON_EFFECT = ResourceLocation.parse(Spell.STONE_CANNON);
    private static final ResourceLocation HEDGEHOG_EFFECT = ResourceLocation.parse(Spell.HEDGEHOG);
    private static final ResourceLocation EXODUS_EFFECT = ResourceLocation.parse(Spell.EXODUS);
    private static final ResourceLocation ABSOLUTE_ZERO = ResourceLocation.parse(Spell.ABSOLUTE_ZERO);
    private static final ResourceLocation ICE_PILLAR = ResourceLocation.parse(Spell.ICE_PILLAR);
    private static final ResourceLocation WATER_CANNON = ResourceLocation.parse(Spell.WATER_CANNON);
    private static final ResourceLocation SPLASH = ResourceLocation.parse(Spell.WATER_SPLASH);
    private static final ResourceLocation FIELD = ResourceLocation.parse(Spell.ICICLE_FIELD);
    private static final ResourceLocation ICE_BLADE = ResourceLocation.parse(Spell.ICE_BLADE);
    private static final ResourceLocation ICE_FORTRESS = ResourceLocation.parse(Spell.ICE_FORTRESS);
    private static final ResourceLocation ICICLE = ResourceLocation.parse(Spell.ICICLE_BREAK);
    private static final ResourceLocation ICE_LANCE = ResourceLocation.parse(Spell.ICE_LANCE);
    private static final ResourceLocation EDGE = ResourceLocation.parse(Spell.ICICLE_EDGE);
    private static final ResourceLocation BLIZZARD_EFFECT = ResourceLocation.parse(Spell.BLIZZARD_EFFECT);
    private static final ResourceLocation STORM_EFFECT = ResourceLocation.parse(Spell.STORM_EFFECT);
    private static final ResourceLocation LIGHTNING_EFFECT = ResourceLocation.parse(Spell.LIGHTNING_EFFECT);
    private static final ResourceLocation WATERFALL = ResourceLocation.parse(Spell.WATERFALL);
    private static final ResourceLocation FLOOD_EFFECT = ResourceLocation.parse(Spell.FLOOD);
    private static final ResourceLocation MIST_EFFECT = ResourceLocation.parse(Spell.DEEP_MIST_EFFECT);
    private static final ResourceLocation SANDSTORM_EFFECT = ResourceLocation.parse(Spell.SANDSTORM);
    private static final Set<ResourceLocation> EARTH_EFFECTS = Set.of(
            ResourceLocation.parse(Spell.FORTRESS_EFFECT), ResourceLocation.parse(Spell.LANCE_EFFECT),
            ResourceLocation.parse(Spell.PILLAR), SANDSTORM_EFFECT);
    private static final ResourceLocation BURNING_PLACE_EFFECT = ResourceLocation.parse(Spell.BURNING_PLACE_EFFECT);
    private static final ResourceLocation FIREBALL_EFFECT = ResourceLocation.parse(Spell.FIREBALL_EFFECT);
    private static final ResourceLocation EX_FLAME_EFFECT = ResourceLocation.parse(Spell.EX_FLAME_EFFECT);
    private static final Set<ResourceLocation> STORM_EFFECTS = Set.of(STORM_EFFECT, LIGHTNING_EFFECT, ResourceLocation.parse(Spell.SQUALL));
    private static final KeyMapping KEY = new KeyMapping("key.mushoku_tensei_reborn.chant",
            GLFW.GLFW_KEY_R, "key.categories.gameplay");
    private static final KeyMapping NEXT = new KeyMapping("key.mushoku_tensei_reborn.next_spell",
            GLFW.GLFW_KEY_V, "key.categories.gameplay");
    private static final KeyMapping MODE = new KeyMapping("key.mushoku_tensei_reborn.fortress_mode",
            GLFW.GLFW_KEY_LEFT_ALT, "key.categories.gameplay");
    private static final ModeSelection MODES = new ModeSelection();

    static SpellMode selectedMode() { return MODES.current(MagicUi.selectedSpell()); }

    static String modeKey() {
        if (MODE.isUnbound()) return "–";
        return MODE.getKey().equals(MODE.getDefaultKey()) && MODE.getKeyModifier() == MODE.getDefaultKeyModifier()
                ? "ALT" : MODE.getTranslatedKeyMessage().getString();
    }

    private record Motion(ChantClock clock, ChantGauge gauge, ResourceLocation spell, ResourceLocation effect,
                          Handoff transition, double since, ChantPackets.Phase phase, ChantVerse.Track verses) {
        boolean releasing() { return phase != ChantPackets.Phase.CHANTING; }
        Pose sample(double age) {
            if (WATER_SHIELD.equals(effect)) return Flood.pose(age, clock.duration());
            if (FLOOD_EFFECT.equals(effect)) return Flood.pose(age, clock.duration());
            if (MIST_EFFECT.equals(effect)) return DeepMist.pose(age, clock.duration());
            if (EARTH_EFFECTS.contains(effect)) return CastingPose.earth(age, clock.duration());
            if (BLIZZARD_EFFECT.equals(effect)) return CastingPose.blizzard(age, clock.duration());
            if (HEAT_EFFECT.equals(effect)) return HeatHand.gather(age, clock.duration());
            if (WIND_BLAST.equals(effect)) return WindBlast.pose(age, clock.duration());
            if (BOOM_EFFECT.equals(effect) || TORNADO_EFFECT.equals(effect)) return SonicBoom.pose(age, clock.duration());
            if (SLICE_EFFECT.equals(effect)) return FlameSlice.pose(age, clock.duration());
            if (BURNING_PLACE_EFFECT.equals(effect))
                return FireRing.gather(age, clock.duration());
            return CastingPose.chant(age, clock.duration(),
                    WATER_EFFECT.equals(effect) || WATER_ARROW.equals(effect) || WATER_CANNON.equals(effect) ||
                            WATERFALL.equals(effect) || ICE_SMASH.equals(effect) || ICE_BLADE.equals(effect) ||
                            ICE_FORTRESS.equals(effect) || ICE_LANCE.equals(effect) || ICE_PILLAR.equals(effect) ||
                            ICICLE.equals(effect) || EDGE.equals(effect) || FIELD.equals(effect)
                            || ABSOLUTE_ZERO.equals(effect)
                            || SPLASH.equals(effect)
                            || FIREBALL_EFFECT.equals(effect) || EX_FLAME_EFFECT.equals(effect)
                            || BLAST_EFFECT.equals(effect) || SPRAY_EFFECT.equals(effect) || EXODUS_EFFECT.equals(effect)
                            || HEDGEHOG_EFFECT.equals(effect) || ROCK_BULLET.equals(effect) || CANNON_EFFECT.equals(effect));
        }
        Pose pose(double now) {
            if (phase == ChantPackets.Phase.INTERRUPTED) return transition.residual(now - since);
            if (phase == ChantPackets.Phase.COMPLETED) {
                var target = sample(clock.duration());
                return transition.followThrough(now - since, target);
            }
            double age = clock.elapsed(now);
            Pose base = sample(age);
            return age >= CastingPose.TRANSITION_TICKS ? base : base.add(transition.residual(age), 1);
        }
        Handoff capture(double now) {
            return Handoff.capture(pose(now - .001), pose(now), .001);
        }
        Motion finish(double now, ChantPackets.Phase result) {
            if (releasing()) return this;
            return new Motion(clock, gauge, spell, effect, capture(now), now, result, verses);
        }
    }

    private static final Map<Integer, Motion> CASTERS = new HashMap<>();
    private static ClientLevel level;
    private static long animationTick;
    private static final ChantInput INPUT = new ChantInput();

    private ClientChant() {}

    private static void useLevel(ClientLevel current) {
        if (level != current) {
            level = current;
            animationTick = 0;
            CASTERS.clear();
            while (KEY.consumeClick()) {
                // Discard presses queued in the previous world.
            }
            while (NEXT.consumeClick()) { /* Discard presses queued in the previous world. */ }
            while (MODE.consumeClick()) { /* Discard inputs from the previous world. */ }
            MODES.reset();
            INPUT.reset();
        }
    }

    @SubscribeEvent
    public static void receive(ChantPackets.StateReceived event) {
        var state = event.state;
        useLevel(Minecraft.getInstance().level);
        if (level == null) return;
        long tick = animationTick;
        double now = tick + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        if (state.phase() != ChantPackets.Phase.CHANTING) {
            // Heat Hand has no follow-through, even on a dry cast with no steam packet.
            if (state.phase() == ChantPackets.Phase.COMPLETED && HEAT_EFFECT.equals(state.effect()))
                CASTERS.remove(state.casterId());
            else
                CASTERS.computeIfPresent(state.casterId(), (id, old) -> old.finish(now, state.phase()));
            return;
        }
        var self = Minecraft.getInstance().player;
        if (self != null && self.getId() == state.casterId() && !INPUT.held()) return;
        CASTERS.compute(state.casterId(), (id, old) -> {
            if (old != null && !old.releasing() && old.spell.equals(state.spell())
                    && state.remainingTicks() != state.totalTicks()) {
                return new Motion(old.clock.refresh(state.remainingTicks(), tick), old.gauge, old.spell, old.effect,
                        old.transition, old.since, old.phase, old.verses);
            }
            // A late observer samples the current pose directly, without replaying the lift.
            boolean restart = state.remainingTicks() == state.totalTicks();
            var clock = restart ? ChantClock.restart(state.totalTicks(), now)
                    : new ChantClock(state.totalTicks(), state.remainingTicks(), tick);
            var gauge = new ChantGauge(state.plan(), state.totalTicks());
            return new Motion(clock, gauge, state.spell(), state.effect(), restart && old != null ? old.capture(now) : Handoff.IDLE,
                    restart ? now : tick, state.phase(), new ChantVerse.Track());
        });
    }

    @SubscribeEvent public static void removed(EntityLeaveLevelEvent event) {
        if (event.getLevel() == level && event.getEntity() instanceof Player p) CASTERS.remove(p.getId());
    }

    public static Pose pose(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion == null || !player.isAlive() || player.level() != level ? Pose.REST
                : motion.pose(animationTick + (double) partial);
    }

    public static float weight(Player player, float partial) {
        return (float)pose(player, partial).lift();
    }

    static boolean isEarth(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && (EARTH_EFFECTS.contains(motion.effect()) || HEDGEHOG_EFFECT.equals(motion.effect())
                || ROCK_BULLET.equals(motion.effect()) || CANNON_EFFECT.equals(motion.effect()));
    }

    public static double rockBulletProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ROCK_BULLET.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static boolean stoneCannon(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && !motion.releasing() && CANNON_EFFECT.equals(motion.effect());
    }

    public static double tornadoProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && !motion.releasing() && TORNADO_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double sandstormProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && SANDSTORM_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static boolean hedgehog(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && !motion.releasing() && HEDGEHOG_EFFECT.equals(motion.effect());
    }

    public static boolean burningPlace(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && BURNING_PLACE_EFFECT.equals(motion.effect());
    }

    public static boolean fireball(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && FIREBALL_EFFECT.equals(motion.effect());
    }

    public static boolean exFlame(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && EX_FLAME_EFFECT.equals(motion.effect());
    }

    public static boolean exodus(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && EXODUS_EFFECT.equals(motion.effect());
    }

    public static boolean healing(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && player.level() == level
                && (HEALING_EFFECT.equals(motion.effect()) || EX_HEALING_EFFECT.equals(motion.effect()));
    }

    public static boolean exHealing(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && player.level() == level && EX_HEALING_EFFECT.equals(motion.effect());
    }

    public static boolean windBlast(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && !motion.releasing() && WIND_BLAST.equals(motion.effect());
    }

    public static boolean sonicBoom(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && !motion.releasing() && BOOM_EFFECT.equals(motion.effect());
    }

    public static boolean flameSlice(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && SLICE_EFFECT.equals(motion.effect());
    }

    public static boolean sonicBlast(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && !motion.releasing() && BLAST_EFFECT.equals(motion.effect());
    }

    public static boolean flamethrower(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && SPRAY_EFFECT.equals(motion.effect());
    }

    public static boolean heatHand(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion != null && HEAT_EFFECT.equals(motion.effect());
    }

    static boolean fireChant(Player player) {
        return heatHand(player) || flamethrower(player) || flameSlice(player) || burningPlace(player)
                || fireball(player) || exFlame(player) || exodus(player);
    }

    static ChantVerse.Track verses(Player player) {
        return CASTERS.get(player.getId()).verses;
    }

    static ChantText.Reading reading(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        if (motion == null || player.level() != level || !player.isAlive()) return null;
        var text = ChantResources.lookup(motion.spell, motion.gauge.automatic);
        if (text == null) return null;
        double now = animationTick + (double) partial;
        double sampleAt = motion.releasing() ? motion.since : now;
        return text.read(motion.clock.elapsed(sampleAt), motion.clock.duration(), now - sampleAt,
                STORM_EFFECTS.contains(motion.effect));
    }

    public static double waterArrowProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && WATER_ARROW.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double waterProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && WATER_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double waterCannonProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && WATER_CANNON.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double waterShieldProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && WATER_SHIELD.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double iceSmashProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ICE_SMASH.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double iceBladeProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ICE_BLADE.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double iceLanceProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ICE_LANCE.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double edgeProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && EDGE.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double absoluteZeroProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ABSOLUTE_ZERO.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double iceFortressProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ICE_FORTRESS.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double icePillarProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ICE_PILLAR.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double splashProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && SPLASH.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double fieldProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && FIELD.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double icicleProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && ICICLE.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double blizzardProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && BLIZZARD_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double stormProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && STORM_EFFECTS.contains(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double waterfallProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && WATERFALL.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double floodProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && FLOOD_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    public static double mistProgress(Player player, float partial) {
        var motion = CASTERS.get(player.getId());
        return motion != null && MIST_EFFECT.equals(motion.effect()) ? progress(player, partial) : -1;
    }

    /** Chant length in ticks of the caster's current chant, 0 when not chanting. */
    public static int duration(Player player) {
        var motion = CASTERS.get(player.getId());
        return motion == null ? 0 : motion.clock.duration();
    }

    public static double progress(Player player, float partial) {
        if (player.level() != level || !player.isAlive()) return -1;
        var motion = CASTERS.get(player.getId());
        if (player == Minecraft.getInstance().player && !KEY.isDown()) return -1;
        if (motion == null || motion.releasing()) return -1;
        return motion.clock.elapsed(animationTick + (double) partial) / motion.clock.duration();
    }

    public static boolean mayOpenMagicScreen(Minecraft mc) {
        if (mc.screen != null || mc.player == null || !mc.player.isAlive() || KEY.isDown() || INPUT.held()) return false;
        var motion = CASTERS.get(mc.player.getId());
        return motion == null || motion.releasing();
    }

    record GaugeFrame(ChantGauge gauge, double elapsed) {}

    static GaugeFrame gauge(Minecraft mc, float partial) {
        var player = mc.player;
        if (player == null || player.level() != level || mc.getCameraEntity() != player || mc.options.hideGui
                || !inGame(mc) || !INPUT.held() || !KEY.isDown()) return null;
        var motion = CASTERS.get(player.getId());
        if (motion == null || motion.releasing()) return null;
        return new GaugeFrame(motion.gauge, INPUT.elapsed(animationTick + (double) partial));
    }

    private static boolean inGame(Minecraft mc) {
        return mc.screen == null && mc.getOverlay() == null && mc.isWindowActive() && !mc.isPaused()
                && mc.player.isAlive() && !mc.player.isSpectator() && KEY.isConflictContextAndModifierActive();
    }

    @SubscribeEvent
    public static void screenOpened(ScreenEvent.Init.Pre event) {
        INPUT.interrupt();
        release();
    }

    // Report a real key-up in the frame it happened. Waiting for the next tick can
    // turn a release on the fifth lit tick into a miss. Polling still covers a
    // remapped controller or a loss of focus that clears the mapping silently.
    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_REPEAT && MODE.matches(event.getKey(), event.getScanCode()))
            MODE.consumeClick();
        if (!KEY.matches(event.getKey(), event.getScanCode())) return;
        if (event.getAction() == GLFW.GLFW_RELEASE) release();
        // Vanilla queues a click on auto-repeat, even if a screen cancelled this hold.
        if (event.getAction() == GLFW.GLFW_REPEAT) KEY.consumeClick();
    }

    @SubscribeEvent
    public static void mouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() == GLFW.GLFW_RELEASE && KEY.matchesMouse(event.getButton())) release();
    }

    private static void release() {
        if (!INPUT.held()) return;
        var mc = Minecraft.getInstance();
        if (level == null || mc.level != level || mc.player == null || mc.getConnection() == null) return;
        dispatch(mc, INPUT.poll(animationTick, false, false, inGame(mc)));
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY);
        event.register(NEXT);
        event.register(MODE);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        useLevel(mc.level);
        if (level == null || mc.player == null) return;
        if (!mc.isPaused() && level.tickRateManager().runsNormally()) animationTick++;
        while (MODE.consumeClick()) {
            if (mayOpenMagicScreen(mc) && mc.getOverlay() == null && mc.isWindowActive() && !mc.isPaused()
                    && !mc.player.isSpectator() && mc.getCameraEntity() == mc.player) {
                MODES.toggle(MagicUi.selectedSpell());
            }
        }
        boolean pressed = false;
        while (KEY.consumeClick()) pressed = true;
        dispatch(mc, INPUT.poll(animationTick, pressed, KEY.isDown(), inGame(mc)));
        while (NEXT.consumeClick()) {
            if (mc.screen == null && mc.player.isAlive()) PacketDistributor.sendToServer(new ChantPackets.Select(Optional.empty()));
        }
        if (mc.isPaused()) return;
        CASTERS.entrySet().removeIf(entry -> {
            if (!(level.getEntity(entry.getKey()) instanceof Player caster) || !caster.isAlive()) return true;
            var motion = entry.getValue();
            return motion.releasing() && animationTick - motion.since >=
                    Math.max(CastingPose.FOLLOW_THROUGH_TICKS, ChantText.FADE_TICKS);
        });
    }

    private static void dispatch(Minecraft mc, ChantInput.Action action) {
        switch (action) {
            case START -> {
                var mode = selectedMode();
                if (mode != SpellMode.DEFAULT) {
                    PacketDistributor.sendToServer(new ChantPackets.Start(mode));
                } else {
                    PacketDistributor.sendToServer(new ChantPackets.Start());
                }
            }
            // A real release can succeed. Preserve the hand motion until the server sends the outcome.
            case RELEASE -> {
                PacketDistributor.sendToServer(new ChantPackets.Interrupt());
            }
            case CANCEL -> {
                PacketDistributor.sendToServer(new ChantPackets.Interrupt(false));
                CASTERS.computeIfPresent(mc.player.getId(),
                        (id, old) -> old.finish(animationTick, ChantPackets.Phase.INTERRUPTED));
            }
            case NONE -> { }
        }
    }
}

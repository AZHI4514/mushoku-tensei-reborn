package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.fire.HeatHand;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One warm hand per caster. Paid casts keep their own clocks, coincident pulses share one ray. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class HeatHandCast {
    private static final Map<UUID, HeatHandCast> ACTIVE = new HashMap<>();
    private final ServerPlayer caster;
    private final ServerLevel level;
    private final List<Long> starts = new ArrayList<>();
    private long lastPulse = Long.MIN_VALUE;

    private HeatHandCast(ServerPlayer caster) {
        this.caster = caster;
        this.level = caster.serverLevel();
    }

    static boolean activate(ServerPlayer caster) {
        if (!caster.isAlive() || caster.isSpectator()) return false;
        var hand = ACTIVE.computeIfAbsent(caster.getUUID(), id -> new HeatHandCast(caster));
        long now = caster.level().getGameTime();
        hand.starts.add(now);
        caster.setTicksFrozen(0);
        for (var other : hand.level.players()) hand.warm(other);
        hand.pulse(now, true);
        return true;
    }

    private boolean current() {
        return caster.level() == level && caster.isAlive() && !caster.isSpectator()
                && HeatHand.active(level.getGameTime() - starts.getLast());
    }

    private void warm(ServerPlayer target) {
        if (target.level() == level && target.isAlive() && !target.isSpectator()
                && HeatHand.warms(caster.distanceToSqr(target))) target.setTicksFrozen(0);
    }

    // Clear accumulated cold before vanilla can deal damage and the new tick after powder snow.
    // Check on the recipient's tick so the result is independent of player tick order.
    private static void thaw(ServerPlayer player) {
        if (player.getTicksFrozen() <= 0) return;
        for (var hand : ACTIVE.values()) {
            if (hand.current()) hand.warm(player);
        }
    }

    @SubscribeEvent public static void before(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) thaw(player);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || ACTIVE.isEmpty()) return;
        thaw(player);
        var hand = ACTIVE.get(player.getUUID());
        if (hand == null || !player.serverLevel().tickRateManager().runsNormally()) return;
        if (!hand.current()) {
            end(player);
            return;
        }
        long now = player.level().getGameTime();
        hand.starts.removeIf(start -> !HeatHand.active(now - start));
        for (long start : hand.starts) {
            if (HeatHand.pulse(now - start)) {
                hand.pulse(now, false);
                break;
            }
        }
    }

    private HeatHandView view(boolean stopped, Optional<BlockPos> melted) {
        return new HeatHandView(level.dimension().location(), caster.getUUID(), starts.getLast(), stopped, melted);
    }

    private void pulse(long now, boolean starting) {
        Optional<BlockPos> melted = Optional.empty();
        if (lastPulse != now) {
            lastPulse = now;
            melted = melt(caster);
        }
        if (starting || melted.isPresent())
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, view(false, melted));
    }

    static Optional<BlockPos> melt(ServerPlayer player) {
        var level = player.serverLevel();
        if (!player.mayBuild() || level.captureBlockSnapshots || level.restoringBlockSnapshots)
            return Optional.empty();
        // LivingEntity.pick uses head yaw, which can lag behind a turn. Read the current
        // look direction every pulse. Include a face exactly at the ray's endpoint.
        var eye = player.getEyePosition();
        var end = eye.add(player.getLookAngle().normalize().scale(HeatHand.RANGE + 1e-7));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK
                || eye.distanceToSqr(hit.getLocation()) > HeatHand.RANGE * HeatHand.RANGE + 1e-8)
            return Optional.empty();
        var pos = hit.getBlockPos();
        if (!level.hasChunkAt(pos) || !player.mayInteract(level, pos)) return Optional.empty();
        var state = level.getBlockState(pos);
        if (!(state.is(Blocks.SNOW) || state.is(Blocks.POWDER_SNOW))
                || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()
                || level.getBlockState(pos) != state
                || !level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) return Optional.empty();
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .32f, 1.65f);
        return Optional.of(pos);
    }

    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer) || !(event.getTarget() instanceof ServerPlayer owner))
            return;
        var hand = ACTIVE.get(owner.getUUID());
        if (hand != null && hand.level == viewer.level() && hand.current())
            PacketDistributor.sendToPlayer(viewer, hand.view(false, Optional.empty()));
    }

    private static void end(ServerPlayer player) {
        var hand = ACTIVE.remove(player.getUUID());
        if (hand != null)
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, hand.view(true, Optional.empty()));
    }

    @SubscribeEvent public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ACTIVE.clear(); }
}

package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.registry.ModBlocks;
import com.azhi.mushoku.magic.core.fire.HeatHand;
import java.util.HashMap;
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
import net.minecraft.world.level.block.state.BlockState;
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

/** Each cast melts once. Only the latest warmth needs to survive until the next player tick. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class HeatHandCast {
    private static final Map<UUID, HeatHandCast> ACTIVE = new HashMap<>();
    private final ServerPlayer caster;
    private final ServerLevel level;
    private final long started;

    private HeatHandCast(ServerPlayer caster) {
        this.caster = caster;
        this.level = caster.serverLevel();
        this.started = level.getGameTime();
    }

    static boolean activate(ServerPlayer caster) {
        if (!caster.isAlive() || caster.isSpectator()) return false;
        var hand = new HeatHandCast(caster);
        ACTIVE.put(caster.getUUID(), hand);
        caster.setTicksFrozen(0);
        for (var other : hand.level.players()) hand.warm(other);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, hand.view(false, melt(caster)));
        return true;
    }

    private boolean current() {
        return caster.level() == level && caster.isAlive() && !caster.isSpectator()
                && HeatHand.active(level.getGameTime() - started);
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
        if (!hand.current()) end(player);
    }

    private HeatHandView view(boolean stopped, Optional<BlockPos> melted) {
        return new HeatHandView(level.dimension().location(), caster.getUUID(), started, stopped, melted);
    }

    static Optional<BlockPos> melt(ServerPlayer player) {
        var level = player.serverLevel();
        if (!player.mayBuild() || level.captureBlockSnapshots || level.restoringBlockSnapshots)
            return Optional.empty();
        // Read the current aim once. Head yaw can lag behind a turn.
        var eye = player.getEyePosition();
        var end = eye.add(player.getLookAngle().normalize().scale(HeatHand.RANGE + 1e-7));
        if (!level.hasChunksAt(BlockPos.containing(eye), BlockPos.containing(end))) return Optional.empty();
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK
                || eye.distanceToSqr(hit.getLocation()) > HeatHand.RANGE * HeatHand.RANGE + 1e-8)
            return Optional.empty();
        var centre = hit.getBlockPos();
        boolean evaporates = level.dimensionType().ultraWarm();
        if (!player.mayInteract(level, centre) || product(level, centre, level.getBlockState(centre), evaporates) == null)
            return Optional.empty();

        boolean changed = false;
        int r = HeatHand.MELT_RADIUS;
        // Visit snow layers before removing the blocks supporting them. Pass immutable positions
        // to protection hooks, and recheck state after each call.
        for (int y = r; y >= -r; y--) for (int z = -r; z <= r; z++) for (int x = -r; x <= r; x++) {
            if (!HeatHand.melts(x, y, z)) continue;
            var pos = centre.offset(x, y, z);
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            var replacement = product(level, pos, state, evaporates);
            if (replacement == null || !player.mayInteract(level, pos)) continue;
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()
                    || level.getBlockState(pos) != state) continue;
            changed |= level.setBlock(pos, replacement, Block.UPDATE_ALL);
        }
        if (!changed) return Optional.empty();
        level.playSound(null, centre, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .65f, 1.3f);
        return Optional.of(centre);
    }

    private static BlockState product(ServerLevel level, BlockPos pos, BlockState state, boolean evaporates) {
        if (state.is(ModBlocks.FIELD_ICE.get())) return FieldIceData.get(level).thawed(pos, evaporates);
        if (state.is(Blocks.SNOW)) return Blocks.AIR.defaultBlockState();
        if (state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)
                || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE))
            return (evaporates ? Blocks.AIR : Blocks.WATER).defaultBlockState();
        return null;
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

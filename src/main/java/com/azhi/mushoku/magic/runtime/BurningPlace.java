package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.fire.FireRing;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One paid, mobile fire ring per caster. No terrain edits and no saved fire entities. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class BurningPlace {
    private static final Map<UUID, BurningPlaceView> ACTIVE = new HashMap<>();

    private BurningPlace() {}

    static boolean ignite(ServerPlayer player) {
        var level = player.serverLevel();
        var view = new BurningPlaceView(level.dimension().location(), player.getUUID(), level.getGameTime(), false);
        ACTIVE.put(player.getUUID(), view);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, view);
        level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.3f, .72f);
        burn(player);
        return true;
    }

    private static void burn(ServerPlayer player) {
        var level = player.serverLevel();
        var area = player.getBoundingBox().inflate(FireRing.RADIUS, .15, FireRing.RADIUS);
        var source = new DamageSource(level.damageSources().inFire().typeHolder(), player);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == player || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || target.fireImmune() || target.isOnFire() || target.isInWaterRainOrBubble()
                    || target.hasEffect(MobEffects.FIRE_RESISTANCE) || player.isAlliedTo(target)) continue;
            if (target instanceof Player other && (other.isCreative() || !player.canHarmPlayer(other))) continue;
            if (!FireRing.inRange(target.getX() - player.getX(), target.getZ() - player.getZ())) continue;
            var ray = new ClipContext(player.getBoundingBox().getCenter(), target.getBoundingBox().getCenter(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
            if (level.clip(ray).getType() != HitResult.Type.MISS) continue;
            if (target.hurt(source, FireRing.CONTACT_DAMAGE)) target.igniteForSeconds(FireRing.BURN_SECONDS);
        }
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var view = current(player);
        if (view == null || !player.serverLevel().tickRateManager().runsNormally()) return;
        long age = player.serverLevel().getGameTime() - view.started();
        if (!FireRing.active(age) || !player.isAlive() || player.isSpectator()
                || !player.level().dimension().location().equals(view.dimension())) {
            end(player);
        } else if (age > 0 && age % FireRing.CONTACT_INTERVAL == 0) {
            burn(player);
        }
    }

    static BurningPlaceView current(ServerPlayer player) {
        return ACTIVE.get(player.getUUID());
    }

    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer) || !(event.getTarget() instanceof ServerPlayer caster)) return;
        var view = current(caster);
        if (view != null && viewer.level() == caster.level() && view.dimension().equals(caster.level().dimension().location())
                && FireRing.active(caster.level().getGameTime() - view.started()))
            PacketDistributor.sendToPlayer(viewer, view);
    }

    private static void end(ServerPlayer player) {
        var view = ACTIVE.remove(player.getUUID());
        if (view != null) PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new BurningPlaceView(view.dimension(), view.caster(), view.started(), true));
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

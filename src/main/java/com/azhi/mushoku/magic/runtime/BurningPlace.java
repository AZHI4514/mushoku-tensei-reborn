package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.fire.FireRing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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

/** Each paid ring follows its caster on its own clock. No terrain edits and no saved fire entities. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class BurningPlace {
    private record Ring(BurningPlaceView view, Map<UUID, Integer> contacts) {}

    private static final Map<UUID, List<Ring>> ACTIVE = new HashMap<>();

    private BurningPlace() {}

    static boolean ignite(ServerPlayer player) {
        var level = player.serverLevel();
        var view = new BurningPlaceView(level.dimension().location(), UUID.randomUUID(), player.getUUID(),
                level.getGameTime(), false);
        var ring = new Ring(view, new HashMap<>());
        ACTIVE.computeIfAbsent(player.getUUID(), ignored -> new ArrayList<>()).add(ring);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, view);
        level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.3f, .72f);
        burn(player, List.of(ring));
        return true;
    }

    private static void burn(ServerPlayer player, List<Ring> pulses) {
        var level = player.serverLevel();
        var area = player.getBoundingBox().inflate(FireRing.RADIUS, .15, FireRing.RADIUS);
        var source = new DamageSource(level.damageSources().inFire().typeHolder(), player);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == player || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || target.fireImmune() || target.isOnFire() || target.isInWaterRainOrBubble()
                    || target.hasEffect(MobEffects.FIRE_RESISTANCE) || player.isAlliedTo(target)) continue;
            if (target instanceof Player other && (other.isCreative() || !player.canHarmPlayer(other))) continue;
            if (!FireRing.inRange(target.getX() - player.getX(), target.getZ() - player.getZ())) continue;
            // A successful contact ignites the target. Only the first eligible ring pays for it.
            Ring available = null;
            for (var ring : pulses) {
                if (ring.contacts().getOrDefault(target.getUUID(), 0) < FireRing.MAX_CONTACTS) {
                    available = ring;
                    break;
                }
            }
            if (available == null) continue;
            if (WaterShieldEntity.blocks(level, player.getBoundingBox().getCenter(), target.getBoundingBox().getCenter())) continue;
            var ray = new ClipContext(player.getBoundingBox().getCenter(), target.getBoundingBox().getCenter(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(player));
            if (level.clip(ray).getType() != HitResult.Type.MISS) continue;
            if (target.hurt(source, FireRing.CONTACT_DAMAGE)) {
                available.contacts().merge(target.getUUID(), 1, Integer::sum);
                target.igniteForSeconds(FireRing.BURN_SECONDS);
            }
        }
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var rings = ACTIVE.get(player.getUUID());
        if (rings == null || !player.serverLevel().tickRateManager().runsNormally()) return;
        if (!player.isAlive() || player.isSpectator()) {
            end(player);
            return;
        }
        long now = player.level().getGameTime();
        var pulses = new ArrayList<Ring>();
        for (var it = rings.iterator(); it.hasNext();) {
            var ring = it.next();
            var view = ring.view();
            long age = now - view.started();
            if (!FireRing.active(age) || !player.level().dimension().location().equals(view.dimension())) {
                it.remove();
                stop(player, view);
            } else if (age > 0 && age % FireRing.CONTACT_INTERVAL == 0) {
                pulses.add(ring);
            }
        }
        if (rings.isEmpty()) ACTIVE.remove(player.getUUID());
        // Coincident pulses cover the same space. Check targets once and never re-ignite burning ones.
        if (!pulses.isEmpty()) burn(player, pulses);
    }

    static List<BurningPlaceView> current(ServerPlayer player) {
        return ACTIVE.getOrDefault(player.getUUID(), List.of()).stream().map(Ring::view).toList();
    }

    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer) || !(event.getTarget() instanceof ServerPlayer caster)
                || viewer.level() != caster.level()) return;
        for (var view : current(caster)) {
            if (view.dimension().equals(caster.level().dimension().location())
                    && FireRing.active(caster.level().getGameTime() - view.started()))
                PacketDistributor.sendToPlayer(viewer, view);
        }
    }

    private static void stop(ServerPlayer player, BurningPlaceView view) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new BurningPlaceView(view.dimension(), view.id(), view.caster(), view.started(), true));
    }

    private static void end(ServerPlayer player) {
        var rings = ACTIVE.remove(player.getUUID());
        if (rings != null) rings.forEach(ring -> stop(player, ring.view()));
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

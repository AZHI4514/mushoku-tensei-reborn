package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.WindBlast;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server only. A cancelled chant never reaches activate or replaces an earlier launch. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class WindBlastCast {
    private record Launch(double y, int tick) {}
    private static final Map<ServerPlayer, Launch> FLIGHTS = new WeakHashMap<>();

    private WindBlastCast() {}

    static boolean activate(ServerPlayer player) {
        if (player.isPassenger() || FieldFreeze.trapped(player)) return false;
        var aim = player.getLookAngle().normalize();
        var velocity = aim.scale(WindBlast.speed(aim.y, player.onGround()));
        player.resetFallDistance();
        FLIGHTS.put(player, new Launch(player.getY(), player.tickCount));
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
        var behind = player.position().add(0, player.getBbHeight() * .5, 0).subtract(aim.scale(.7));
        player.level().playSound(null, behind.x, behind.y, behind.z,
                SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, .78f, 1.23f);
        WindGust.send(player, aim);
        return true;
    }

    // LivingFallEvent precedes vanilla safe distance, block multipliers and enchantments.
    @SubscribeEvent public static void land(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var launch = FLIGHTS.remove(player);
        if (launch != null) event.setDistance(WindBlast.remainingFall(launch.y, player.getY(), event.getDistance()));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var launch = FLIGHTS.get(player);
        if (launch == null) return;
        // Allow the outgoing velocity to reach the owner before a ground report can end the flight.
        if (player.onGround() && player.tickCount - launch.tick > 5 || player.hasLandedInLiquid()
                || player.onClimbable() || player.isFallFlying() || player.getAbilities().flying
                || player.isPassenger() || player.isSpectator()) clear(player);
    }

    static void clear(ServerPlayer player) {
        FLIGHTS.remove(player);
    }
}

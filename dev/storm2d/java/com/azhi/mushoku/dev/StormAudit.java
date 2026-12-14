package com.azhi.mushoku.dev;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Dedicated acceptance world only. Pair an ordinary bolt with a known strike to test renderer ownership. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class StormAudit {
    @SubscribeEvent public static void after(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof CumulonimbusEntity storm)
                || !(storm.level() instanceof ServerLevel level) || !storm.active()) return;
        int age = storm.ageTicks();
        if (age == storm.plan().params().finale() + 1)
            LogUtils.getLogger().info("STORM_AUDIT {} {} {}", storm.getUUID(), storm.position(), storm.strikes());
        if (!Boolean.getBoolean("mushoku.storm2d.mix")
                || (age != storm.plan().params().flurryStart() && age != storm.plan().params().finale())) return;
        var strikes = storm.strikes();
        if (strikes.isEmpty() || storm.plan().bolts().get(strikes.getLast().index()).tick() != age) return;
        var ordinary = EntityType.LIGHTNING_BOLT.create(level);
        ordinary.moveTo(Vec3.atBottomCenterOf(strikes.getLast().foot()));
        level.addFreshEntity(ordinary);
        LogUtils.getLogger().info("STORM_MIX {} {} {}", ordinary.getUUID(), ordinary.position(), strikes.getLast());
    }
}

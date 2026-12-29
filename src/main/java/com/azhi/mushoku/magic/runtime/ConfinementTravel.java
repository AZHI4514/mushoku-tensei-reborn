package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Paths which bypass block collision, including pearls, chorus fruit, portals and phasing mobs. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class ConfinementTravel {
    private record Start(ConfinementView seal, Vec3 position) {}
    private static final Map<Entity, Start> STARTS = new WeakHashMap<>();

    private ConfinementTravel() {}

    private static boolean bound(Entity e) {
        return !ConfinementData.free(e) && ConfinementData.inside(e, false) != null;
    }

    @SubscribeEvent public static void teleport(EntityTeleportEvent event) {
        var e = event.getEntity();
        if (ConfinementData.free(e)) return;
        var prison = ConfinementData.inside(e, false);
        if (prison != null && !prison.contains(event.getTarget().add(0, e.getBbHeight() / 2, 0)))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void dimension(EntityTravelToDimensionEvent event) {
        if (bound(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void mount(EntityMountEvent event) {
        if (event.isMounting() && bound(event.getEntityMounting())) event.setCanceled(true);
    }

    @SubscribeEvent public static void before(EntityTickEvent.Pre event) {
        var e = event.getEntity();
        if (e.level().isClientSide || !(e instanceof LivingEntity) || ConfinementData.free(e)) return;
        var seal = ConfinementData.inside(e, false);
        if (seal != null) STARTS.put(e, new Start(seal, e.position()));
    }

    @SubscribeEvent public static void after(EntityTickEvent.Post event) {
        var e = event.getEntity();
        if (e.level().isClientSide || STARTS.isEmpty()) return;
        var start = STARTS.remove(e);
        if (start == null || e.isRemoved() || ConfinementData.free(e)
                || start.seal.contains(e.getBoundingBox().getCenter())) return;
        // Vexes enable noPhysics only during their own tick. Never undo a successful unseal.
        if (e.level() instanceof net.minecraft.server.level.ServerLevel level
                && ConfinementData.get(level).find(start.seal.id()) != null) {
            e.stopRiding();
            e.teleportTo(start.position.x, start.position.y, start.position.z);
            e.setDeltaMovement(Vec3.ZERO);
        }
    }
}

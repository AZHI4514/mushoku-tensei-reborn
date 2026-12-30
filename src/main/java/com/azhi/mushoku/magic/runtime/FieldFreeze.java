package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.registry.ModBlocks;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** An occupied ice cell is the entire restraint. Removing the last one frees the entity immediately. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class FieldFreeze {
    private static final Map<Player, Vec3> ANCHORS = new WeakHashMap<>();

    private FieldFreeze() {}

    public static boolean trapped(Entity entity) {
        if (!entity.isAlive() || entity.isSpectator()) return false;
        var level = entity.level();
        if (level instanceof ServerLevel server && FieldIceData.get(server).empty()) return false;
        var box = entity.getBoundingBox().deflate(1e-6);
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(ModBlocks.FIELD_ICE.get())) return true;
        }
        return false;
    }

    @SubscribeEvent public static void freeze(EntityTickEvent.Pre event) {
        var entity = event.getEntity();
        // Pausing the simulation also preserves projectile velocity, item age and mob AI for rescue.
        if (!(entity instanceof Player) && trapped(entity)) event.setCanceled(true);
    }

    @SubscribeEvent public static void pickup(ItemEntityPickupEvent.Pre event) {
        // playerTouch is invoked by the player even while the item's own tick is suspended.
        if (trapped(event.getItemEntity())) event.setCanPickup(TriState.FALSE);
    }

    // Keep the player's clock, view, networking and ability to dig. The client mirrors the stop locally.
    @SubscribeEvent public static void before(PlayerTickEvent.Pre event) {
        var player = event.getEntity();
        if (!trapped(player)) {
            if (player instanceof ServerPlayer) ANCHORS.remove(player);
            return;
        }
        if (player instanceof ServerPlayer server) {
            var point = ANCHORS.computeIfAbsent(server, p -> p.position());
            if (server.position().distanceToSqr(point) > 1e-8) server.teleportTo(point.x, point.y, point.z);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    @SubscribeEvent public static void after(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!trapped(player)) return;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }
}

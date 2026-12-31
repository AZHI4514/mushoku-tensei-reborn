package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.IcicleField;
import com.azhi.mushoku.registry.ModBlocks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Movement stops for either restraint. Only occupied field ice can deal damage. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class FieldFreeze {
    private static final Map<Player, Vec3> ANCHORS = new WeakHashMap<>();
    // Server and render threads never share a map. Client ids are valid for one loaded level.
    private static final Map<Integer, Long> CLIENT_DIRECT = new HashMap<>();
    private final Map<LivingEntity, Long> directUntil = new WeakHashMap<>();
    // One clock per target in this level, even when more than one cast covers it.
    private final Map<LivingEntity, Long> nextDamage = new WeakHashMap<>();

    FieldFreeze() {}

    /** Add a fixed-duration freeze without placing blocks or adding freeze damage. */
    void direct(LivingEntity living, long until) {
        directUntil.merge(living, until, Math::max);
        if (living instanceof ServerPlayer player) ANCHORS.putIfAbsent(player, player.position());
    }

    public static void receiveClientDirect(long until, List<Integer> ids) {
        for (int id : ids) CLIENT_DIRECT.merge(id, until, Math::max);
    }

    public static void pruneClient(long now) { CLIENT_DIRECT.values().removeIf(until -> until <= now); }

    public static void clearClient() { CLIENT_DIRECT.clear(); }

    public static boolean trapped(Entity entity) {
        if (!entity.isAlive() || entity.isSpectator()) return false;
        if (entity instanceof LivingEntity living) {
            var level = living.level();
            var until = level instanceof ServerLevel server
                    ? FieldIceData.get(server).freeze.directUntil.get(living) : CLIENT_DIRECT.get(living.getId());
            if (until != null && level.getGameTime() < until) return true;
        }
        return encased(entity);
    }

    /** Existing physical field-ice restraint, excluding Absolute Zero's temporary layer. */
    private static boolean encased(Entity entity) {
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
        if (entity instanceof Player || !trapped(entity)) return;
        event.setCanceled(true);
        // Also pick up mobs loaded or teleported into ice after the field finished growing.
        if (entity instanceof LivingEntity living && entity.level() instanceof ServerLevel level && encased(living))
            FieldIceData.get(level).freeze.track(living);
    }

    private void track(LivingEntity living) {
        nextDamage.putIfAbsent(living, 0L);
    }

    // Placement can happen after the target's own tick. Discover it on that same front.
    void encased(ServerLevel level, BlockPos center) {
        var area = new AABB(center).inflate(IcicleField.RADIUS, 0, IcicleField.RADIUS)
                .expandTowards(0, IcicleField.HEIGHT - 1, 0);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, area, FieldFreeze::encased)) track(living);
    }

    void damageTick(ServerLevel level, long now) {
        if (!directUntil.isEmpty()) directUntil.values().removeIf(until -> until <= now);
        if (nextDamage.isEmpty()) return;
        for (var it = nextDamage.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            var living = entry.getKey();
            if (living.level() != level || !living.isAlive() || living.isSpectator() || !encased(living)) {
                it.remove();
                continue;
            }
            // Paused mobs miss vanilla's cooldown tick. Advance it even between pulses.
            // Players still tick normally. Let hurt() apply vanilla immunity and protection.
            if (!(living instanceof Player) && living.invulnerableTime > 0) living.invulnerableTime--;
            if (living instanceof ServerPlayer player && HeatHandCast.isWarm(player)) {
                entry.setValue(0L); // Start immediately if the warmth ends before the ice does.
                continue;
            }
            if (now < entry.getValue()) continue;
            if (living.hurt(level.damageSources().freeze(), IcicleField.DAMAGE))
                entry.setValue(now + IcicleField.DAMAGE_INTERVAL);
        }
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
            if (encased(server)) FieldIceData.get(server.serverLevel()).freeze.track(server);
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

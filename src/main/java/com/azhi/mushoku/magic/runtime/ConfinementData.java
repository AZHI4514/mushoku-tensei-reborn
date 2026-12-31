package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One authoritative store per dimension. The client only mirrors paid seals for collision prediction. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class ConfinementData extends SavedData {
    private static final Map<Level, ConfinementData> LEVELS = new ConcurrentHashMap<>();
    private final Map<UUID, ConfinementView> seals = new LinkedHashMap<>();
    private final Long2ObjectOpenHashMap<List<ConfinementView>> chunks = new Long2ObjectOpenHashMap<>();
    private final Map<UUID, ConfinementShell> shells = new ConcurrentHashMap<>();

    private ConfinementData() {}

    static ConfinementData get(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, key -> level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ConfinementData::new,
                        (tag, registries) -> load(tag, level.dimension().location())),
                Mushoku.MOD_ID + "_confinement_barriers"));
    }

    static ConfinementData load(CompoundTag tag, ResourceLocation dimension) {
        var data = new ConfinementData();
        for (var value : tag.getList("Seals", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) value;
            var pos = new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
            data.index(new ConfinementView(dimension, t.getUUID("Id"), t.getUUID("Owner"), pos,
                    t.getLong("Born"), Stage.SEALED, t.getBoolean("PhysicalShield")
                            ? ConfinementView.PHYSICAL_SHIELD : ConfinementView.CONFINEMENT, 0), true);
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        for (var seal : seals.values()) {
            var t = new CompoundTag();
            t.putUUID("Id", seal.id());
            t.putUUID("Owner", seal.owner());
            t.putDouble("X", seal.origin().x);
            t.putDouble("Y", seal.origin().y);
            t.putDouble("Z", seal.origin().z);
            t.putLong("Born", seal.born());
            if (seal.physical()) t.putBoolean("PhysicalShield", true);
            list.add(t);
        }
        tag.put("Seals", list);
        return tag;
    }

    private static int chunk(double n) { return Mth.floor(n) >> 4; }

    // Index only the intersecting chunks. A world can retain distant seals indefinitely, without chunk tickets.
    private void index(ConfinementView view, boolean add) {
        if (add) {
            if (seals.putIfAbsent(view.id(), view) != null) return;
        } else {
            view = seals.remove(view.id());
            if (view == null) return;
            shells.remove(view.id());
        }
        var pos = view.origin();
        int r = Confinement.RADIUS + 1;
        for (int x = chunk(pos.x - r); x <= chunk(pos.x + r); x++) {
            for (int z = chunk(pos.z - r); z <= chunk(pos.z + r); z++) {
                long key = ChunkPos.asLong(x, z);
                if (add) chunks.computeIfAbsent(key, ignored -> new ArrayList<>()).add(view);
                else {
                    var local = chunks.get(key);
                    local.remove(view);
                    if (local.isEmpty()) chunks.remove(key);
                }
            }
        }
    }

    Collection<ConfinementView> all() { return seals.values(); }
    ConfinementView find(UUID id) { return seals.get(id); }

    static void publish(ServerLevel level, ConfinementView view) {
        var data = get(level);
        data.index(view, view.stage() == Stage.SEALED);
        data.setDirty();
        PacketDistributor.sendToPlayersInDimension(level, view);
    }

    public static void mirror(Level level, ConfinementView view) {
        if (!level.isClientSide || !level.dimension().location().equals(view.dimension())) return;
        if (view.stage() == Stage.SEALED || view.stage() == Stage.REMOVE)
            LEVELS.computeIfAbsent(level, ignored -> new ConfinementData()).index(view, view.stage() == Stage.SEALED);
    }

    ConfinementView at(Vec3 pos) {
        var local = chunks.get(ChunkPos.asLong(chunk(pos.x), chunk(pos.z)));
        // A weaker shield overlapping a prison must never mask its silence or rank.
        ConfinementView shield = null;
        if (local != null) for (var seal : local) {
            if (!seal.contains(pos)) continue;
            if (!seal.physical()) return seal;
            if (shield == null) shield = seal;
        }
        return shield;
    }

    static ConfinementView inside(Entity entity) {
        var data = LEVELS.get(entity.level());
        return data == null ? null : data.at(entity.getBoundingBox().getCenter());
    }

    public static boolean silenced(Entity entity) {
        var seal = inside(entity);
        return seal != null && !seal.physical();
    }

    /** A melee hit or a blast can reach across the surface without moving its source.
     * Check only nearby buckets, including a short chord whose endpoints are both outside. */
    static boolean shieldBetween(Entity target, Vec3 from) {
        var data = LEVELS.get(target.level());
        if (data == null || data.chunks.isEmpty()) return false;
        var to = target.getBoundingBox().getCenter();
        var step = to.subtract(from);
        for (int x = chunk(Math.min(from.x, to.x)); x <= chunk(Math.max(from.x, to.x)); x++) {
            for (int z = chunk(Math.min(from.z, to.z)); z <= chunk(Math.max(from.z, to.z)); z++) {
                var local = data.chunks.get(ChunkPos.asLong(x, z));
                if (local == null) continue;
                for (var seal : local) {
                    if (!seal.physical()) continue;
                    boolean inside = seal.contains(from);
                    if (inside != seal.contains(to)) return true;
                    if (inside) continue;
                    var d = from.subtract(seal.origin());
                    if (Confinement.crossingFraction(d.x, d.y, d.z, step.x, step.y, step.z) < 1)
                        return true;
                }
            }
        }
        return false;
    }

    static boolean free(Entity entity) {
        return entity.isSpectator() || entity instanceof Player player && player.isCreative();
    }

    /**
     * Vanilla ignores a wall already overlapping the body. Guard the centre while a new entrant
     * straddles it, and catch a single move crossing the whole cylinder between collision queries.
     */
    public static Vec3 limitMovement(Entity entity, Vec3 move) {
        if (!(entity instanceof LivingEntity) || move.lengthSqr() == 0) return move;
        var data = LEVELS.get(entity.level());
        if (data == null || data.chunks.isEmpty() || free(entity)) return move;
        var from = entity.getBoundingBox().getCenter();
        // The index includes a one-block margin. Only long strides can reach seals outside it.
        var candidates = Math.abs(move.x) > 1 || Math.abs(move.z) > 1
                ? data.all() : data.chunks.get(ChunkPos.asLong(chunk(from.x), chunk(from.z)));
        if (candidates == null) return move;
        for (var seal : candidates) {
            var d = from.subtract(seal.origin());
            if (Confinement.inside(d.x + move.x, d.y + move.y, d.z + move.z)) continue;
            if (Confinement.inside(d.x, d.y, d.z)) {
                boolean side = !Confinement.inside(d.x + move.x, d.y, d.z + move.z);
                boolean cap = !Confinement.inside(d.x, d.y + move.y, d.z);
                move = new Vec3(side ? 0 : move.x, cap ? 0 : move.y, side ? 0 : move.z);
            } else {
                double fraction = Confinement.crossingFraction(d.x, d.y, d.z, move.x, move.y, move.z);
                if (fraction < 1) move = move.scale(fraction);
            }
        }
        return move;
    }

    public static VoxelShape collision(Level level, BlockPos pos, CollisionContext context, VoxelShape original) {
        var data = LEVELS.get(level);
        if (data == null || data.chunks.isEmpty() || original == Shapes.block()
                || context instanceof BarrierRay ray && ray.sight()) return original;
        var local = data.chunks.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        if (local == null || !(context instanceof EntityCollisionContext actor)
                || actor.getEntity() == null || free(actor.getEntity())) return original;
        var result = original;
        for (var seal : local) {
            if (seal.physical() && (context instanceof BarrierRay || actor.getEntity() instanceof SpellProjectile)) continue;
            // Test each prison separately. An outside attack skips both walls, but keeps terrain and rising earth.
            if (actor.getEntity() instanceof SpellProjectile spell && spell.crosses(seal)) continue;
            if (actor.getEntity() instanceof LivingEntity living && !seal.contains(living.getBoundingBox().getCenter()))
                continue;
            double y = pos.getY() - seal.origin().y;
            if (y < -2 || y > Confinement.HEIGHT + 1) continue;
            var part = data.shells.computeIfAbsent(seal.id(), id -> new ConfinementShell(seal.origin())).at(pos.asLong());
            if (part != null) result = result.isEmpty() ? part : Shapes.or(result, part);
        }
        return result;
    }

    @SubscribeEvent public static void loadLevel(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) get(level);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) { LEVELS.remove(event.getLevel()); }

    private static void sync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            for (var view : get(player.serverLevel()).all()) PacketDistributor.sendToPlayer(player, view);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { sync(event); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { sync(event); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) { sync(event); }
}

package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Waterfall;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The persisted state is a set of fixed outlets, not a list of blocks to remove. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class Waterfalls extends SavedData {
    private static final Factory<Waterfalls> FACTORY = new Factory<>(Waterfalls::new, (tag, lookup) -> load(tag));
    private final Map<BlockPos, Outlet> outlets = new HashMap<>();

    private static final class Outlet {
        final long start;
        final UUID owner;
        WaterfallFlow flow;

        Outlet(long start, UUID owner) {
            this.start = start;
            this.owner = owner;
        }
    }

    static Waterfalls get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, Mushoku.MOD_ID + "_waterfalls");
    }

    static Waterfalls load(CompoundTag tag) {
        var data = new Waterfalls();
        long[] entries = tag.getLongArray("Outlets");
        for (int i = 0; i + 3 < entries.length; i += 4) {
            var owner = new UUID(entries[i + 2], entries[i + 3]);
            data.outlets.put(BlockPos.of(entries[i]), new Outlet(entries[i + 1], owner));
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        long[] entries = new long[outlets.size() * 4];
        int i = 0;
        for (var entry : outlets.entrySet()) {
            var outlet = entry.getValue();
            entries[i++] = entry.getKey().asLong();
            entries[i++] = outlet.start;
            entries[i++] = outlet.owner.getMostSignificantBits();
            entries[i++] = outlet.owner.getLeastSignificantBits();
        }
        tag.putLongArray("Outlets", entries);
        return tag;
    }

    void open(BlockPos pos, long now, UUID owner) {
        outlets.put(pos.immutable(), new Outlet(now, owner));
        setDirty();
    }

    boolean supplying(BlockPos pos, long now) {
        var outlet = outlets.get(pos);
        return outlet != null && Waterfall.supplying(now, outlet.start);
    }

    long startedAt(BlockPos pos) { return outlets.get(pos).start; }

    boolean empty() { return outlets.isEmpty(); }

    boolean wet(BlockPos pos, long now) {
        for (var outlet : outlets.values()) {
            var cell = outlet.flow == null ? null : outlet.flow.at(pos);
            if (cell != null && cell.wet(now - outlet.start)) return true;
        }
        return false;
    }

    static boolean activate(ServerPlayer caster) {
        var level = caster.serverLevel();
        if (level.dimensionType().ultraWarm()) {
            PlayerSpells.message(caster, "flood_evaporates");
            return false;
        }
        var pos = aim(caster);
        if (pos == null || !caster.mayBuild() || !caster.mayInteract(level, pos)
                || WaterfallFlow.space(level, pos) != WaterfallFlow.Bed.OPEN) {
            PlayerSpells.message(caster, "waterfall_aim");
            return false;
        }
        get(level).open(pos, level.getGameTime(), caster.getUUID());
        level.playSound(null, pos, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.2f, .84f);
        return true;
    }

    static BlockPos aim(ServerPlayer caster) {
        var level = caster.serverLevel();
        var eye = caster.getEyePosition();
        var direction = caster.getLookAngle().normalize();
        var reach = eye.add(direction.scale(Waterfall.RANGE + 1e-6));
        Vec3 end = BlockGetter.traverseBlocks(eye, reach, level, (world, pos) -> {
            if (world.hasChunkAt(pos) && !world.isOutsideBuildHeight(pos)) return null;
            return new AABB(pos).clip(eye, reach).orElse(eye).subtract(direction.scale(1e-5));
        }, world -> reach);
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)));
        if (hit.getType() != HitResult.Type.BLOCK
                || eye.distanceToSqr(hit.getLocation()) > Waterfall.RANGE * Waterfall.RANGE + 1e-8
                || !caster.mayInteract(level, hit.getBlockPos())) return null;
        return hit.getBlockPos().relative(hit.getDirection());
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        var data = get(level);
        if (!data.empty()) data.advance(level, level.getGameTime());
    }

    void advance(ServerLevel level, long now) {
        var touched = new HashSet<Entity>();
        for (var pos : Set.copyOf(outlets.keySet())) {
            var outlet = outlets.get(pos);
            long age = now - outlet.start;
            if (age < 0 || age >= Waterfall.DURATION + WaterfallFlow.MAX_TRAVEL
                    || level.dimensionType().ultraWarm()) {
                close(pos);
                continue;
            }
            if (!level.hasChunkAt(pos)) {
                if (age >= Waterfall.DURATION) close(pos);
                continue;
            }
            boolean refresh = outlet.flow == null || age % WaterfallFlow.REFRESH == 0;
            if (refresh) outlet.flow = WaterfallFlow.trace(level, pos, age);
            var flow = outlet.flow;
            if (age >= Waterfall.DURATION + flow.latest()) {
                close(pos);
                continue;
            }
            if (flow.bounds() == null) continue;
            if (refresh) {
                var view = new WaterfallView(level.dimension().location(), pos, outlet.start, now);
                // A player at the bottom of a tall cliff may be far from the mouth.
                var visible = flow.bounds().inflate(96);
                for (var observer : level.players()) {
                    if (visible.contains(observer.position())) PacketDistributor.sendToPlayer(observer, view);
                }
                extinguish(level, level.getPlayerByUUID(outlet.owner), flow, age);
                if (age < Waterfall.DURATION && age % 30 == 0)
                    level.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 1.1f, .85f);
            }
            contact(level, flow, age, touched);
        }
    }

    private void close(BlockPos pos) {
        outlets.remove(pos);
        setDirty();
    }

    static void extinguish(ServerLevel level, Player player, WaterfallFlow flow, long age) {
        for (var cell : flow.cells()) {
            var pos = cell.pos();
            if (!cell.wet(age)) continue;
            if (cell.bed() == WaterfallFlow.Bed.LAVA)
                level.sendParticles(ParticleTypes.CLOUD, pos.getX() + .5, pos.getY() + .12, pos.getZ() + .5,
                        5, .27, .12, .27, .045);
            var state = level.getBlockState(pos);
            if (!state.is(BlockTags.FIRE) || player == null || !player.mayBuild() || !player.mayInteract(level, pos)) continue;
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()
                    || level.getBlockState(pos) != state) continue;
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5f, 1.6f);
        }
    }

    private static void contact(ServerLevel level, WaterfallFlow flow, long age, Set<Entity> touched) {
        for (var e : level.getEntities((Entity) null, flow.bounds(), e -> e.isAlive() && !e.isSpectator())) {
            if (touched.contains(e)) continue;
            var box = e.getBoundingBox();
            for (var pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                    BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                var cell = flow.at(pos);
                if (cell == null || !cell.wet(age) || !cell.box().intersects(box)) continue;
                touched.add(e);
                e.clearFire();
                if (e.isPushable()) push(e, cell);
                break;
            }
        }
    }

    private static void push(Entity e, WaterfallFlow.Cell cell) {
        var dir = cell.from();
        Vec3 current;
        if (cell.falling()) current = new Vec3(0, -1, 0);
        else if (dir == null || dir == Direction.DOWN) {
            current = e.position().subtract(Vec3.atBottomCenterOf(cell.pos())).multiply(1, 0, 1).normalize();
        } else current = Vec3.atLowerCornerOf(dir.getNormal());
        if (current.lengthSqr() < .01 || e.getDeltaMovement().dot(current) >= .2) return;
        e.push(current.x * .035, current.y * .035, current.z * .035);
        e.hurtMarked = true;
    }
}

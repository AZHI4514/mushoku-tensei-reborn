package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Mana;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.azhi.mushoku.magic.runtime.ChantPackets.Phase;

/** One cast pays for one lift. Release lets it land, while failed placement refunds it. */
final class EarthLance {
    private final ServerPlayer owner;
    private final Spell spell;
    private final ChantMode mode;
    private final EarthRise rise;
    private final Set<UUID> viewers = new HashSet<>();
    private EarthCollision collision;
    private int age;

    private EarthLance(ServerPlayer owner, Spell spell, ChantMode mode) {
        this.owner = owner;
        this.spell = spell;
        this.mode = mode;
        var foot = BlockPos.containing(owner.getX(), owner.getY() + .001, owner.getZ());
        var level = owner.serverLevel();
        rise = new EarthRise(level.dimension().location(), UUID.randomUUID(), foot,
                Direction.EAST, EarthRise.Form.LANCE, 0, LancePlan.COLUMNS, level.getGameTime(),
                LancePlan.TICKS, Phase.CHANTING);
    }

    static EarthLance begin(ServerPlayer owner, Spell spell, ChantMode mode) {
        if (owner.getData(PlayerMana.MANA) < spell.mana()) return null;
        var lance = new EarthLance(owner, spell, mode);
        var level = owner.serverLevel();
        // Check other moving structures before registering our own temporary collision.
        if (!lance.clear() || lance.rise.columns().stream().anyMatch(c ->
                level.getBlockCollisions(null, lance.rise.lanceBox(c, 1)).iterator().hasNext())) {
            PlayerSpells.message(owner, "lance_blocked");
            return null;
        }
        lance.collision = new EarthCollision(level, lance.rise);
        PlayerMana.spend(owner, spell.mana());
        lance.track();
        return lance;
    }

    boolean moving() { return collision != null; }

    private boolean clear() {
        var level = owner.serverLevel();
        if (!owner.mayBuild() || !level.dimension().location().equals(rise.dimension())) return false;
        boolean hasSupport = false;
        for (var column : rise.columns()) {
            var base = rise.position(column, 0);
            if (!level.hasChunkAt(base)) return false;
            var below = base.below();
            // One sturdy top supports the whole lift. Every column still needs clearance.
            hasSupport |= level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
            for (int y = column.bottom(); y < column.top(); y++) {
                var pos = base.above(y);
                if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !owner.mayInteract(level, pos) || !EarthPlacement.open(level.getBlockState(pos))
                        || level.getBlockEntity(pos) != null) return false;
            }
        }
        return hasSupport;
    }

    void tick() {
        if (!moving()) return;
        if (!clear() || !collision.liftLance(++age, owner)) {
            blocked();
            return;
        }
        if (age < LancePlan.TICKS) {
            track();
            return;
        }
        if (!EarthPlacement.place(owner, rise)) {
            blocked();
            return;
        }
        finish(Phase.COMPLETED);
        owner.setData(PlayerSpells.KNOWN, owner.getData(PlayerSpells.KNOWN).recordCast(spell, mode));
        PlayerSpells.sync(owner);
    }

    private void blocked() {
        cancel();
        PlayerSpells.message(owner, "lance_blocked");
    }

    void cancel() {
        if (!moving()) return;
        finish(Phase.INTERRUPTED);
        PlayerMana.set(owner, Mana.restore(owner.getData(PlayerMana.MANA), spell.mana(), PlayerMana.cap(owner)));
    }

    private void track() {
        for (var viewer : owner.serverLevel().players()) {
            if (rise.origin().closerToCenterThan(viewer.position(), 48)
                    && viewers.add(viewer.getUUID())) PacketDistributor.sendToPlayer(viewer, rise);
        }
    }

    private void finish(Phase phase) {
        collision.close();
        collision = null;
        var end = rise.stage(phase);
        for (var id : viewers) {
            var viewer = owner.serverLevel().getServer().getPlayerList().getPlayer(id);
            if (viewer != null) PacketDistributor.sendToPlayer(viewer, end);
        }
        viewers.clear();
    }
}

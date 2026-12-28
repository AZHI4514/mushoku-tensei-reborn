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
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.azhi.mushoku.magic.runtime.ChantPackets.Phase;

/** A single chant pays for one moving section at a time. A released section still
 * lands. A failed placement refunds just that section and never erases older dirt. */
final class EarthLance {
    private final ServerPlayer owner;
    private final Spell spell;
    private final ChantMode mode;
    private final BlockPos foot;
    private final Set<UUID> viewers = new HashSet<>();
    private EarthRise rise;
    private EarthCollision collision;
    private int stem;
    private int age;
    private boolean exhausted;

    private EarthLance(ServerPlayer owner, Spell spell, ChantMode mode) {
        this.owner = owner;
        this.spell = spell;
        this.mode = mode;
        // Nearest grid intersection is the centre of the even-sized footprint.
        foot = BlockPos.containing(owner.getX() - .5, owner.getY() + .001, owner.getZ() - .5);
    }

    static EarthLance begin(ServerPlayer owner, Spell spell, ChantMode mode) {
        var lance = new EarthLance(owner, spell, mode);
        return lance.startSection() ? lance : null;
    }

    boolean moving() { return collision != null; }

    private boolean startSection() {
        var level = owner.serverLevel();
        if (owner.getData(PlayerMana.MANA) < spell.mana()) return false;
        rise = new EarthRise(level.dimension().location(), UUID.randomUUID(), foot.above(stem),
                Direction.EAST, EarthRise.Form.LANCE, stem, LancePlan.COLUMNS, level.getGameTime(),
                LancePlan.TICKS, Phase.CHANTING);
        var space = new AABB(rise.origin()).expandTowards(1, 1, 1);
        if (!clear() || level.getBlockCollisions(null, space).iterator().hasNext()) {
            PlayerSpells.message(owner, "lance_blocked");
            return false;
        }
        age = 0;
        collision = new EarthCollision(level, rise);
        exhausted = PlayerMana.spend(owner, spell.mana()) < spell.mana();
        track();
        return true;
    }

    private boolean clear() {
        var level = owner.serverLevel();
        if (!owner.mayBuild() || !level.dimension().location().equals(rise.dimension())) return false;
        for (var column : rise.columns()) {
            var base = rise.position(column, 0);
            if (!level.hasChunkAt(base) || !level.getBlockState(base.below()).isFaceSturdy(level, base.below(), Direction.UP))
                return false;
            for (int y = 0; y < LancePlan.HEIGHT; y++) {
                var pos = base.above(y);
                if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !owner.mayInteract(level, pos) || !EarthPlacement.open(level.getBlockState(pos))
                        || level.getBlockEntity(pos) != null) return false;
            }
        }
        return true;
    }

    void tick(boolean held) {
        if (!moving()) return;
        exhausted |= owner.getData(PlayerMana.MANA) < spell.mana();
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
        endSection(Phase.COMPLETED);
        if (stem == 0) {
            owner.setData(PlayerSpells.KNOWN, owner.getData(PlayerSpells.KNOWN).recordCast(spell, mode));
            PlayerSpells.sync(owner);
        }
        stem += LancePlan.HEIGHT;
        if (held && !exhausted) startSection();
    }

    private void blocked() {
        cancel();
        PlayerSpells.message(owner, "lance_blocked");
    }

    void cancel() {
        if (!moving()) return;
        endSection(Phase.INTERRUPTED);
        PlayerMana.set(owner, Mana.restore(owner.getData(PlayerMana.MANA), spell.mana(), PlayerMana.cap(owner)));
    }

    private void track() {
        for (var viewer : owner.serverLevel().players()) {
            if ((rise.origin().closerToCenterThan(viewer.position(), 48) || foot.closerToCenterThan(viewer.position(), 48))
                    && viewers.add(viewer.getUUID())) PacketDistributor.sendToPlayer(viewer, rise);
        }
    }

    private void endSection(Phase phase) {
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

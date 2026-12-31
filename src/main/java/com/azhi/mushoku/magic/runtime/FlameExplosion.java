package com.azhi.mushoku.magic.runtime;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Vanilla terrain blast. The spell itself owns all entity hits and ground fire. */
final class FlameExplosion extends SimpleExplosionDamageCalculator {
    private final ServerPlayer caster;
    private final boolean waterCannon;
    private final Map<BlockPos, Boolean> permissions = new HashMap<>();

    private final Vec3 fireOrigin;

    private FlameExplosion(ServerPlayer caster, boolean waterCannon, Vec3 fireOrigin) {
        super(true, false, Optional.of(0f), Optional.empty());
        this.caster = caster;
        this.waterCannon = waterCannon;
        this.fireOrigin = fireOrigin;
    }

    static void detonate(ServerPlayer caster, Projectile shot, Vec3 point, float power) {
        caster.serverLevel().explode(shot, null, new FlameExplosion(caster, shot instanceof WaterCannonEntity,
                shot instanceof ExFlameEntity || shot instanceof ExodusFlameEntity ? point : null), point, power, false,
                Level.ExplosionInteraction.BLOCK);
    }

    static boolean hardWall(BlockState state) {
        return state.hasBlockEntity() || state.getBlock().getExplosionResistance() >= Blocks.STONE.getExplosionResistance();
    }

    @Override public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter world,
                                                                BlockPos pos, BlockState state, FluidState fluid) {
        // A container that stopped Exodus must still shield the cell behind it.
        if (state.hasBlockEntity() || waterCannon && hardWall(state)) return Optional.of(Float.MAX_VALUE);
        return super.getBlockExplosionResistance(explosion, world, pos, state, fluid);
    }

    @Override public boolean shouldBlockExplode(Explosion explosion, BlockGetter world, BlockPos pos,
                                                BlockState state, float strength) {
        // Many rays can reach the same cell. Ask protection handlers once per candidate.
        if (state.isAir() || waterCannon && (hardWall(state)
                || !caster.level().getWorldBorder().isWithinBounds(pos))) return false;
        var level = caster.serverLevel();
        return permissions.computeIfAbsent(pos, p -> (fireOrigin == null
                || !WaterShieldEntity.blocks(level, fireOrigin, Vec3.atCenterOf(p)))
                && caster.mayBuild() && caster.mayInteract(level, p)
                && !level.captureBlockSnapshots && !level.restoringBlockSnapshots
                && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, p, state, caster)).isCanceled()
                && level.getBlockState(p) == state);
    }
}

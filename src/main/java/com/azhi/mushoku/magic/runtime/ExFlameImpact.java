package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.fire.ExFlame;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

final class ExFlameImpact {
    private static final int R = ExFlame.AREA;

    private ExFlameImpact() {}

    static void apply(ServerLevel level, ServerPlayer caster, ExFlameEntity ball, Vec3 point) {
        level.playSound(null, BlockPos.containing(point), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.6f, .56f);
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FIREBALL);
        var fire = new DamageSource(type, ball, caster, point);
        var area = new AABB(point, point).inflate(R + 1e-6);
        var occupied = new ArrayList<AABB>();
        occupied.add(caster.getBoundingBox());
        for (var target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (!target.isAlive() || target.isSpectator()) continue;
            // Do not put a second, vanilla source of damage under a shielded or protected target.
            occupied.add(target.getBoundingBox());
            if (target == caster || target instanceof ArmorStand || caster.isAlliedTo(target) || target.fireImmune()
                    || target.hasEffect(MobEffects.FIRE_RESISTANCE) || target.isInWaterRainOrBubble()) continue;
            if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) continue;
            var box = target.getBoundingBox();
            var nearest = new Vec3(target.getX(), Math.clamp(point.y, box.minY, box.maxY), target.getZ());
            if (point.distanceToSqr(nearest) > R * R || !visible(level, point, nearest)) continue;
            if (target.hurt(fire, ExFlame.DAMAGE)) target.igniteForSeconds(ExFlame.BURN_SECONDS);
        }
        // Resolve cover before the blast, then place fire on the surviving terrain.
        FlameExplosion.detonate(caster, ball, point, ExFlame.EXPLOSION_POWER);
        if (caster.mayBuild() && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK))
            igniteGround(level, caster, point, occupied);
    }

    private static boolean visible(ServerLevel level, Vec3 from, Vec3 to) {
        var bounds = new AABB(from, to);
        if (!level.hasChunksAt(BlockPos.containing(bounds.getMinPosition()), BlockPos.containing(bounds.getMaxPosition())))
            return false;
        if (WaterShieldEntity.blocks(level, from, to)) return false;
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER,
                CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    /** At most one exposed, supported air cell per column. Subsequent spread belongs to vanilla. */
    private static void igniteGround(ServerLevel level, ServerPlayer caster, Vec3 point, List<AABB> occupied) {
        var centre = BlockPos.containing(point);
        var sites = new ArrayList<BlockPos>();
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                var column = centre.offset(x, 0, z);
                if (!level.hasChunksAt(column.offset(-1, 0, -1), column.offset(1, 0, 1))) continue;
                for (int y = R; y >= -R; y--) {
                    var pos = column.above(y);
                    if (level.isOutsideBuildHeight(pos) || point.distanceToSqr(Vec3.atCenterOf(pos)) > R * R
                            || !level.isEmptyBlock(pos) || level.getBlockState(pos.below()).isAir()) continue;
                    var state = BaseFireBlock.getState(level, pos);
                    if (!state.canSurvive(level, pos) || !caster.mayInteract(level, pos) || level.isRainingAt(pos)
                            || !visible(level, point, Vec3.atCenterOf(pos))) continue;
                    var box = new AABB(pos);
                    if (occupied.stream().noneMatch(box::intersects)) sites.add(pos);
                    break;
                }
            }
        }
        if (sites.isEmpty()) return;
        BlockPlacement.commit(caster, () -> {
            for (var pos : sites) {
                if (!level.setBlock(pos, BaseFireBlock.getState(level, pos), Block.UPDATE_ALL)) return false;
            }
            return true;
        });
    }
}

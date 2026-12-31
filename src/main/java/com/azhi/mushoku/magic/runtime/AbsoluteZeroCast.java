package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.AbsoluteZero;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Resolves every eligible target in one server tick. Walls never participate in this area spell. */
final class AbsoluteZeroCast {
    private AbsoluteZeroCast() {}

    static boolean activate(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        long now = level.getGameTime();
        Vec3 centre = caster.getBoundingBox().getCenter();
        var freeze = FieldIceData.get(level).freeze;
        var ids = new ArrayList<Integer>();
        var box = new AABB(centre, centre).inflate(AbsoluteZero.RADIUS + 1.0e-6);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity.isAlive() && !entity.isSpectator() && entity != caster
                        && within(centre, entity.getBoundingBox().getCenter()))) {
            freeze.direct(target, now + AbsoluteZero.DURATION);
            ids.add(target.getId());
        }
        AbsoluteZeroBurst.send(level, centre, now, ids);
        BlockPos sound = BlockPos.containing(centre);
        level.playSound(null, sound, SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 1.6f, .55f);
        level.playSound(null, sound, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.15f, .72f);
        return true;
    }

    private static boolean within(Vec3 centre, Vec3 point) {
        var delta = point.subtract(centre);
        return AbsoluteZero.within(delta.x, delta.y, delta.z);
    }
}

package com.azhi.mushoku.magic.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/** Keep the caster's position at release, even for delayed hits and late-tracking clients. */
abstract class SpellProjectile extends Projectile implements IEntityWithComplexSpawn {
    private Vec3 attackOrigin;

    SpellProjectile(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    final void attackFrom(ServerPlayer caster) {
        setOwner(caster);
        attackOrigin = caster.getBoundingBox().getCenter();
    }

    final boolean crosses(ConfinementView seal) {
        return attackOrigin != null && !seal.contains(attackOrigin);
    }

    // Water balls can be saved in flight. Older saves and non-attacking shots have no origin.
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (attackOrigin != null) tag.put("AttackOrigin", newDoubleList(attackOrigin.x, attackOrigin.y, attackOrigin.z));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        var point = tag.getList("AttackOrigin", CompoundTag.TAG_DOUBLE);
        attackOrigin = point.size() == 3 ? new Vec3(point.getDouble(0), point.getDouble(1), point.getDouble(2)) : null;
    }

    @Override public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(attackOrigin != null);
        if (attackOrigin != null) buf.writeVec3(attackOrigin);
    }

    @Override public void readSpawnData(RegistryFriendlyByteBuf buf) {
        attackOrigin = buf.readBoolean() ? buf.readVec3() : null;
    }
}

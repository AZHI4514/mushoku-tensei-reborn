package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.ConfinementData;
import com.azhi.mushoku.magic.runtime.EarthCollision;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Movement, player position checks and COLLIDER rays all query this uncached overload. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class EarthCollisionMixin {
    @ModifyReturnValue(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN"))
    private VoxelShape mushokuRisingEarth(VoxelShape original, BlockGetter world, BlockPos pos, CollisionContext context) {
        if (!(world instanceof Level level)) return original;
        return ConfinementData.collision(level, pos, context, EarthCollision.at(level, pos, original));
    }
}

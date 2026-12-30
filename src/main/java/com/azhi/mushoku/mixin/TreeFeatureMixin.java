package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.GrownTrees;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** BlockGrowFeatureEvent runs before growth and excludes worldgen. Only the feature knows
 * which positions belong to this tree when the canopies of two trees overlap. */
@Mixin(TreeFeature.class)
abstract class TreeFeatureMixin {
    @Inject(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/BoundingBox;encapsulatingPositions(Ljava/lang/Iterable;)Ljava/util/Optional;"))
    private void mushoku$tree(FeaturePlaceContext<TreeConfiguration> context, CallbackInfoReturnable<Boolean> result,
                              @Local(ordinal = 0) Set<BlockPos> roots, @Local(ordinal = 1) Set<BlockPos> logs,
                              @Local(ordinal = 2) Set<BlockPos> leaves) {
        GrownTrees.record(context.level(), roots, logs, leaves);
    }
}

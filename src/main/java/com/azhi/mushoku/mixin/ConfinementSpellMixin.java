package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.ConfinementData;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla provides no spell event. Stop only spell goals, leaving pursuit and ordinary attacks intact. */
@Mixin(targets = "net.minecraft.world.entity.monster.SpellcasterIllager$SpellcasterUseSpellGoal")
abstract class ConfinementSpellMixin {
    @Shadow @Final private SpellcasterIllager this$0;
    @Shadow protected int attackWarmupDelay;

    @Inject(method = {"start", "tick"}, at = @At("HEAD"), cancellable = true)
    private void mushokuSilenceSpell(CallbackInfo callback) {
        if (!ConfinementData.silenced(this$0)) return;
        attackWarmupDelay = 0;
        callback.cancel();
    }
}

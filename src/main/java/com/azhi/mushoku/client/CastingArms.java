package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.runtime.CastAnchor;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;

public final class CastingArms {
    private CastingArms() {}

    public static void apply(PlayerModel<?> model, AbstractClientPlayer player, float partial, float weight) {
        var right = model.rightArm;
        var left = model.leftArm;
        var pose = ClientChant.pose(player, partial);
        float rest = CastAnchor.restingPitch(player, partial);
        // Only the handoff includes the incoming vanilla pose. During the chant it has zero influence.
        right.xRot = pose.pitch(rest) + (1 - weight) * Mth.wrapDegrees((right.xRot-rest) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        right.yRot = pose.turn() + (1 - weight) * right.yRot;
        right.zRot *= 1 - weight;
        // Slim arms have their palm centre half a model unit closer to the shoulder.
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        float correction = slim ? -0.5f : 0;
        right.setPos(-5 + correction * Mth.cos(right.yRot), player.isCrouching() ? 5.2f : 2,
                -correction * Mth.sin(right.yRot));
        left.xRot = Mth.lerp(weight, left.xRot, -.16f) - (float)pose.left() * .9f;
        left.yRot = Mth.lerp(weight, left.yRot, .11f);
        left.zRot = Mth.lerp(weight, left.zRot, -.06f);
        model.rightSleeve.copyFrom(right);
        model.leftSleeve.copyFrom(left);
    }
}

package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.CastingPose.Pose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;

public final class CastingArms {
    private CastingArms() {}

    public static void apply(PlayerModel<?> model, AbstractClientPlayer player, Pose pose) {
        var right = model.rightArm;
        var left = model.leftArm;
        float weight = (float) pose.lift();
        float vanilla = 1 - weight;
        float twist = pose.twist();
        model.body.yRot = vanilla * model.body.yRot + twist;
        model.body.xRot += pose.lean();
        model.jacket.copyFrom(model.body);
        model.head.xRot += (float) (.075 * pose.coil() - .17 * pose.sky());
        model.hat.copyFrom(model.head);
        right.xRot = pose.pitch(right.xRot);
        right.yRot = pose.turn() + vanilla * right.yRot;
        right.zRot *= vanilla;
        left.xRot = pose.leftPitch() + vanilla * left.xRot;
        left.yRot = pose.leftTurn() + vanilla * left.yRot;
        left.zRot = pose.leftRoll() + vanilla * left.zRot;
        float inset = player.getSkin().model() == PlayerSkin.Model.SLIM ? -.5f * weight : 0;
        float side = 5 * Mth.cos(twist);
        float depth = 5 * Mth.sin(twist);
        right.x = -side + vanilla * (right.x + 5) + inset * Mth.cos(right.yRot);
        right.z = depth + vanilla * right.z - inset * Mth.sin(right.yRot);
        left.x = side + vanilla * (left.x - 5);
        left.z = -depth + vanilla * left.z;
        model.rightSleeve.copyFrom(right);
        model.leftSleeve.copyFrom(left);
    }
}

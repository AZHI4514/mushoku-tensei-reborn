package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class FirstPersonCastingArms {
    private static PoseStack lastPass;

    private FirstPersonCastingArms() {}

    @SubscribeEvent
    public static void render(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        float partial = event.getPartialTick();
        if (player == null || ClientChant.weight(player, partial) <= 0) return;
        event.setCanceled(true);
        PoseStack pose = event.getPoseStack();
        // Vanilla may select either or both hands. Draw the pair once per hand pass.
        if (lastPass == pose) return;
        lastPass = pose;
        float weight = ClientChant.weight(player, partial);
        Matrix4f idle = weight < 1 ? new Matrix4f(pose.last().pose()) : null;
        var renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
        var model = renderer.getModel();
        model.setupAnim(player, player.walkAnimation.position(partial), player.walkAnimation.speed(partial),
                player.tickCount + partial, 0, player.getViewXRot(partial));
        pose.pushPose();
        // Undo ItemInHandRenderer's turn lag in reverse order. Keep camera bob and hurt transforms.
        float lagYaw = player.getViewYRot(partial) - Mth.lerp(partial, player.yBobO, player.yBob);
        float lagPitch = player.getViewXRot(partial) - Mth.lerp(partial, player.xBobO, player.xBob);
        pose.mulPose(Axis.YP.rotationDegrees(-lagYaw * 0.1f));
        pose.mulPose(Axis.XP.rotationDegrees(-lagPitch * 0.1f));
        Vector3f target = cameraPalm(player, partial);
        Vector3f palm = modelPalm(model, player, false);
        pose.translate(target.x, target.y, target.z);
        float scale = (float) CastGeometry.PLAYER_MODEL_SCALE * 0.68f;
        pose.scale(-scale, -scale, scale);
        // Pitch in camera space, keeping the shoulder end below the viewport at both ends.
        float angle = Mth.lerp(weight, -45, -25);
        pose.mulPose(Axis.XP.rotation(angle * Mth.DEG_TO_RAD - Mth.HALF_PI - model.rightArm.xRot));
        pose.translate(-palm.x, -palm.y, -palm.z);
        drawHand(event, player, model, HumanoidArm.RIGHT, idle, weight);
        // The low hand briefly rises from the left edge instead of swinging about the right wrist.
        pose.popPose();
        pose.pushPose();
        float pulse = (float)ClientChant.pose(player, partial).left();
        pose.translate(-.32f, -.54f + .10f * weight + .14f * pulse, -.60f);
        pose.scale(-scale, -scale, scale);
        pose.mulPose(Axis.XP.rotation(-30 * Mth.DEG_TO_RAD - Mth.HALF_PI - model.leftArm.xRot));
        Vector3f left = modelPalm(model, player, true);
        pose.translate(-left.x, -left.y, -left.z);
        drawHand(event, player, model, HumanoidArm.LEFT, idle, weight);
        pose.popPose();
    }

    static Vector3f cameraPalm(AbstractClientPlayer player, float partial) {
        // Camera-space grip for the hand pass. Both endpoints lie in front of the near plane
        // throughout lift and release, so even an immediate launch has a visible origin.
        var pose = ClientChant.pose(player, partial);
        float up = (float)pose.lift(), reach = (float)pose.reach(), sway = (float)pose.sway();
        return new Vector3f(.388f - .228f * up - .03f * reach + .022f * sway,
                -.243f + .093f * up - .10f * reach + .014f * sway,
                -.60f + .045f * (float)pose.left() + .016f * sway);
    }

    private static Vector3f modelPalm(PlayerModel<?> model, AbstractClientPlayer player, boolean left) {
        PoseStack palmPose = new PoseStack();
        (left ? model.leftArm : model.rightArm).translateAndRotate(palmPose);
        float palmX = player.getSkin().model() == PlayerSkin.Model.SLIM ? -0.5f : -1;
        return palmPose.last().pose().transformPosition(new Vector3f((left ? -palmX : palmX) / 16, 10f / 16, 0));
    }

    private static void drawHand(RenderHandEvent event, AbstractClientPlayer player,
                                 PlayerModel<?> model, HumanoidArm side, Matrix4f idle, float weight) {
        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        boolean left = side == HumanoidArm.LEFT;
        var texture = player.getSkin().texture();
        var arm = left ? model.leftArm : model.rightArm;
        var sleeve = left ? model.leftSleeve : model.rightSleeve;
        if (!player.isInvisible()) {
            arm.render(pose, buffers.getBuffer(RenderType.entitySolid(texture)), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            if (player.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
                sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
            }
        }
        var stack = side == player.getMainArm() ? player.getMainHandItem() : player.getOffhandItem();
        if (stack.isEmpty()) return;
        pose.pushPose();
        model.translateToHand(side, pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate((left ? -1 : 1) / 16.0, 0.125, -0.625);
        var context = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (idle != null) {
            var item = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, player.getId());
            var transforms = item.getTransforms();
            var first = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            PoseStack rest = new PoseStack();
            rest.translate(left ? -.56f : .56f, -.52f, -.72f);
            transforms.getTransform(first).apply(left, rest);
            PoseStack attachment = new PoseStack();
            transforms.getTransform(context).apply(left, attachment);
            blendItem(pose, new Matrix4f(idle).mul(rest.last().pose()), attachment.last().pose(), weight);
        }
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, stack, context, left,
                pose, buffers, event.getPackedLight());
        pose.popPose();
    }

    // Blend the item alone. The vanilla renderer applies its display transform after this hook.
    private static void blendItem(PoseStack pose, Matrix4f rest, Matrix4f attachment, float weight) {
        Matrix4f grip = new Matrix4f(pose.last().pose()).mul(attachment);
        if (grip.determinant3x3() <= 1e-7f || rest.determinant3x3() <= 1e-7f) return;
        Vector3f position = rest.getTranslation(new Vector3f()).lerp(grip.getTranslation(new Vector3f()), weight);
        Vector3f scale = rest.getScale(new Vector3f()).lerp(grip.getScale(new Vector3f()), weight);
        Quaternionf rotation = rest.getUnnormalizedRotation(new Quaternionf())
                .slerp(grip.getUnnormalizedRotation(new Quaternionf()), weight);
        Matrix4f blended = new Matrix4f().translationRotateScale(position, rotation, scale);
        pose.mulPose(new Matrix4f(pose.last().pose()).invert().mul(blended).mul(new Matrix4f(attachment).invert()));
    }
}

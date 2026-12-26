package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry;
import com.azhi.mushoku.magic.core.CastingPose.Pose;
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
        if (player == null) return;
        Pose motion = ClientChant.pose(player, partial);
        float weight = (float) motion.lift();
        if (weight <= 0) return;
        event.setCanceled(true);
        PoseStack pose = event.getPoseStack();
        // Vanilla may select either or both hands. Draw the pair once per hand pass.
        if (lastPass == pose) return;
        lastPass = pose;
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
        pose.pushPose();
        Vector3f target = cameraPalm(motion);
        Vector3f palm = modelPalm(model, player, false);
        pose.translate(target.x, target.y, target.z);
        float scale = (float) CastGeometry.PLAYER_MODEL_SCALE * 0.68f;
        pose.scale(-scale, -scale, scale);
        // Pitch in camera space, keeping the shoulder end below the viewport at both ends.
        float angle = (float) (-45 + 15 * weight - 9 * motion.coil() + 12 * motion.reach() - 7 * motion.sky());
        pose.mulPose(Axis.XP.rotation(angle * Mth.DEG_TO_RAD - Mth.HALF_PI - model.rightArm.xRot));
        pose.translate(-palm.x, -palm.y, -palm.z);
        drawHand(event, player, model, HumanoidArm.RIGHT, idle, weight);
        pose.popPose();
        pose.translate(-.43 + .105 * weight + .11 * motion.left() - .08 * motion.reach(),
                -.57 + .255 * weight + .225 * motion.left() + .155 * motion.sky() - .015 * motion.sway(),
                -.61 - .06 * motion.left() + .045 * motion.coil());
        pose.scale(-scale, -scale, scale);
        float guide = (float) (-31 - 8 * motion.left() - 10 * motion.sky());
        pose.mulPose(Axis.XP.rotation(guide * Mth.DEG_TO_RAD - Mth.HALF_PI - model.leftArm.xRot));
        Vector3f left = modelPalm(model, player, true);
        pose.translate(-left.x, -left.y, -left.z);
        drawHand(event, player, model, HumanoidArm.LEFT, idle, weight);
        pose.popPose();
    }

    static Vector3f cameraPalm(AbstractClientPlayer player, float partial) {
        return cameraPalm(ClientChant.pose(player, partial));
    }

    private static Vector3f cameraPalm(Pose pose) {
        return new Vector3f((float) (.388 - .22 * pose.lift() + .105 * pose.coil() - .042 * pose.reach()
                        + .018 * pose.sway() + .094 * pose.sky()),
                (float) (-.243 + .047 * pose.lift() + .082 * pose.coil() + .024 * pose.sway()
                        + .19 * pose.sky() + .036 * pose.reach()),
                (float) (-.60 + .068 * pose.coil() - .165 * pose.reach() - .054 * pose.sky()));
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
        pose.scale(.72f, .72f, .72f);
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

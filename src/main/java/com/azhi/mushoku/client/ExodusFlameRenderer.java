package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.vfx.ClientExodus;
import com.azhi.mushoku.magic.runtime.ExodusFlameEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Three rotating facets inside the ray-marched mantle. All axes are local to the launch vector. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ExodusFlameRenderer extends GeoEntityRenderer<ExodusFlameEntity> {
    private ExodusFlameRenderer(EntityRendererProvider.Context context) {
        super(context, new ExodusFlameModel());
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.EXODUS.get(), ExodusFlameRenderer::new);
    }

    @Override public boolean shouldRender(ExodusFlameEntity shot, Frustum frustum, double x, double y, double z) {
        return shot.stopped() < 0 && frustum.isVisible(shot.getBoundingBox().inflate(3));
    }

    @Override public Vec3 getRenderOffset(ExodusFlameEntity shot, float partial) {
        return ClientExodus.offset(shot, partial);
    }

    @Override public void render(ExodusFlameEntity shot, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (shot.stopped() >= 0) return;
        float age = shot.tickCount + partial;
        float radius = (float) ClientExodus.radius(shot, partial);
        Vec3 v = shot.getDeltaMovement();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(-v.x, -v.z)));
        pose.mulPose(Axis.XP.rotation((float) Math.atan2(v.y, v.horizontalDistance())));
        for (int i = 0; i < 3; ++i) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotation(age * (i == 1 ? -.12f : .09f) + i * 1.0472f));
            pose.mulPose(Axis.XP.rotation(.5f * i + age * .05f));
            float scale = radius * (3.7f - .28f * i);
            pose.scale(scale, scale, scale * 1.13f);
            super.render(shot, yaw, partial, pose, buffers, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override protected void applyRotations(ExodusFlameEntity shot, PoseStack pose, float age, float yaw,
                                            float partial, float scale) {
        pose.translate(0, -.01f, 0);
    }
}

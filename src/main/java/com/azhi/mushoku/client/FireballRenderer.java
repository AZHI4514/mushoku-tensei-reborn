package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.vfx.ClientFireball;
import com.azhi.mushoku.magic.core.fire.Fireball;
import com.azhi.mushoku.magic.runtime.FireballEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class FireballRenderer extends GeoEntityRenderer<FireballEntity> {
    private static final class Model extends GeoModel<FireballEntity> {
        private static final ResourceLocation GEO = asset("geo/fire_fireball.geo.json");
        private static final ResourceLocation SKIN = asset("textures/entity/fire_fireball.png");
        private static final ResourceLocation MOTION = asset("animations/fire_fireball.animation.json");

        private static ResourceLocation asset(String path) {
            return ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, path);
        }

        @Override public ResourceLocation getModelResource(FireballEntity ball) { return GEO; }
        @Override public ResourceLocation getTextureResource(FireballEntity ball) { return SKIN; }
        @Override public ResourceLocation getAnimationResource(FireballEntity ball) { return MOTION; }
        @Override public RenderType getRenderType(FireballEntity ball, ResourceLocation texture) {
            return RenderType.entityTranslucentEmissive(texture);
        }
    }

    private FireballRenderer(EntityRendererProvider.Context context) { super(context, new Model()); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FIREBALL.get(), FireballRenderer::new);
    }

    @Override public void render(FireballEntity ball, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (ball.impactTime() < 0) super.render(ball, yaw, partial, pose, buffers, LightTexture.FULL_BRIGHT);
    }

    @Override public Vec3 getRenderOffset(FireballEntity ball, float partial) {
        var vanilla = ball.tickCount == 0 ? ball.position()
                : new Vec3(ball.xOld, ball.yOld, ball.zOld).lerp(ball.position(), partial);
        return ClientFireball.view(ball, partial).centre().subtract(vanilla).add(0, -Fireball.RADIUS, 0);
    }

    @Override protected void applyRotations(FireballEntity ball, PoseStack pose, float age, float yaw,
                                            float partialTick, float scale) {
        // The model is centred on the origin. GeckoLib adds another .01 after this call.
        pose.translate(0, Fireball.RADIUS, 0);
        float size = (float) ClientFireball.view(ball, partialTick).radius();
        // Blockbench spans one block at unit scale. The hit sphere is half a block across.
        pose.scale(2 * size, 2 * size, 2 * size);
        pose.translate(0, -.01, 0);
    }
}

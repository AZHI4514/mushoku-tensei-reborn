package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Vanilla lightning keeps its own renderer, except bolts thrown by a cumulonimbus: their blocky 128-block column
 * would stick out above the cloud, so the storm's own channel (cloud base to ground) stands in for it. The bolt's
 * sound, sky flash, fire and effects on mobs are untouched.
 */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class StormLightningRenderer extends EntityRenderer<LightningBolt> {
    private final LightningBoltRenderer vanilla;

    private StormLightningRenderer(EntityRendererProvider.Context context) {
        super(context);
        vanilla = new LightningBoltRenderer(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityType.LIGHTNING_BOLT, StormLightningRenderer::new);
    }

    @Override
    public void render(LightningBolt bolt, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (ClientStorm.owns(bolt)) return;
        vanilla.render(bolt, yaw, partial, pose, buffers, light);
    }

    @Override
    public boolean shouldRender(LightningBolt bolt, Frustum frustum, double x, double y, double z) {
        return vanilla.shouldRender(bolt, frustum, x, y, z);
    }

    @Override
    public ResourceLocation getTextureLocation(LightningBolt bolt) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}

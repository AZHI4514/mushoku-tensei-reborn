package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.IceLance;
import com.azhi.mushoku.magic.core.vfx.CrystalGrowth;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.IceLanceEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IceLanceRenderer extends EntityRenderer<IceLanceEntity> {
    private static final ResourceLocation POWDER = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/blizzard/powder.png");

    private IceLanceRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ICE_LANCE.get(), IceLanceRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(IceLanceEntity lance) { return POWDER; }

    @Override public boolean shouldRender(IceLanceEntity lance, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(lance.getBoundingBox().expandTowards(0, lance.height(), 0).inflate(1.6));
    }

    @SubscribeEvent public static void gather(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        for (var player : mc.level.players()) {
            double progress = ClientChant.iceLanceProgress(player, partial);
            if (progress <= 0 || player.isInvisibleTo(mc.player)) continue;
            boolean local = player == mc.player && FirstPersonCastEffects.localView();
            var palm = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            var c = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
            double size = (local ? .09 : .25 * player.getScale()) * CrystalGrowth.growth(progress);
            // Only a frost seed turns in the palm. It never travels toward the target.
            IceMesh.chip(c, palm, size, 7 * progress, .9);
        }
        buffers.endBatch(type);
    }

    @Override public void render(IceLanceEntity lance, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        double age = lance.age(partial);
        if (age < 0 || age >= IceLance.END) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var c = new WaterCanvas(camera, buffers.getBuffer(RenderType.debugQuads()));
        var base = lance.position();
        double decay = (age - IceLance.BREAK) / IceLance.SHATTER_TICKS;
        IceLanceMesh.frost(c, base, age / IceLance.FROST_TICKS, 1 - smooth(decay));
        double tip = IceLance.tip(age, lance.height());
        double width = IceLance.radius(tip);
        if (age < IceLance.BREAK) {
            IceLanceMesh.spire(c, base, tip, width, smooth((age - IceLance.BREAK + 3) / 3));
        } else {
            IceLanceMesh.shatter(c, base, tip, width, age - IceLance.BREAK, IceLance.SHATTER_TICKS);
        }
    }
}

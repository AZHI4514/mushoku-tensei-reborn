package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.ConfinementData;
import com.azhi.mushoku.magic.runtime.ConfinementView;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** World-space, two-sided translucent seals. Only a paid seal contributes collision. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientConfinement extends RenderType {
    private record View(ConfinementView state, long since) {}
    private static final Map<UUID, View> VIEWS = new LinkedHashMap<>();
    // The engraving has ten units of bloom outside its 140-unit radius.
    private static final float EXTENT = Confinement.RADIUS * (150f / 140f);
    private static final float GROUND_Y = .015625f;
    private static final ResourceLocation SIGIL = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/effect/confinement.png");
    private static ShaderInstance shader;
    private static final RenderType SURFACE = surface("confinement", SIGIL);
    private static final RenderType SHIELD = surface("physical_shield", ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/effect/physical_shield.png"));

    private static RenderType surface(String name, ResourceLocation texture) {
        return create(name, DefaultVertexFormat.POSITION_TEX,
            VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTextureState(new TextureStateShard(texture, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    }

    private ClientConfinement() {
        super("confinement_unused", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS,
                0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "confinement"), DefaultVertexFormat.POSITION_TEX),
                instance -> shader = instance);
    }

    @SubscribeEvent public static void receive(ConfinementView.Received event) {
        var level = Minecraft.getInstance().level;
        var view = event.view;
        if (level == null || !level.dimension().location().equals(view.dimension())) return;
        ConfinementData.mirror(level, view);
        if (view.stage() == Stage.CANCEL) VIEWS.remove(view.id());
        else VIEWS.put(view.id(), new View(view, view.stage() == Stage.REMOVE ? level.getGameTime() : view.born()));
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) VIEWS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        VIEWS.values().removeIf(v -> switch (v.state.stage()) {
            case SEALED -> false;
            case REMOVE -> now - v.since >= 16;
            default -> now - v.since > v.state.duration() + 20;
        });
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (shader == null || VIEWS.isEmpty()) return;
        // Draw the seal against opaque depth before water writes its surface depth.
        // Keep the palm in the foreground pass so water behind the hand cannot tint it.
        boolean palmPass = event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER;
        if (!palmPass && event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        var camera = event.getCamera();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var entry : VIEWS.values()) {
            var view = entry.state;
            boolean casting = view.stage() == Stage.DRAW || view.stage() == Stage.OPEN;
            if (palmPass && !casting) continue;
            Vec3 center = view.origin();
            double age = Math.max(0, level.getGameTime() - entry.since + (double) partial);
            double seconds = age / 20;
            double progress = 1, flash = 0, opacity = 1;
            if (casting) {
                var caster = level.getPlayerByUUID(view.owner());
                if (caster == null) continue;
                progress = Math.clamp(ClientChant.progress(caster, partial), 0, 1);
                if (progress <= 0) continue;
                if (palmPass) {
                    var hand = caster == mc.player && FirstPersonCastEffects.localView()
                            ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                            : CastAnchor.hand(caster, partial, ClientChant.pose(caster, partial));
                    palm(event, hand.subtract(camera.getPosition()), seconds, progress, view.physical());
                    continue;
                }
                if (view.stage() == Stage.OPEN) {
                    opacity = progress * .65;
                    flash = progress;
                }
            } else if (view.stage() == Stage.REMOVE) {
                opacity = 1 - CastingPose.smooth(age / 16);
                flash = opacity;
                progress = 1 - .68 * CastingPose.smooth(age / 16);
            } else {
                flash = 1 - CastingPose.smooth(age / 12);
            }
            Vec3 delta = center.subtract(camera.getPosition());
            opacity *= CastingPose.smooth((96 - delta.length()) / 16);
            if (opacity <= 0 || !event.getFrustum().isVisible(new AABB(
                    center.add(-EXTENT, 0, -EXTENT), center.add(EXTENT, GROUND_Y * 2, EXTENT))))
                continue;
            uniforms(delta, seconds, progress, flash, opacity);
            var buffers = mc.renderBuffers().bufferSource();
            var surface = view.physical() ? SHIELD : SURFACE;
            var out = buffers.getBuffer(surface);
            out.addVertex(-EXTENT, GROUND_Y, -EXTENT).setUv(1, 1);
            out.addVertex(-EXTENT, GROUND_Y, EXTENT).setUv(1, 0);
            out.addVertex(EXTENT, GROUND_Y, EXTENT).setUv(0, 0);
            out.addVertex(EXTENT, GROUND_Y, -EXTENT).setUv(0, 1);
            buffers.endBatch(surface);
        }
    }

    private static void uniforms(Vec3 center, double seconds, double progress, double flash, double opacity) {
        shader.safeGetUniform("SealCenter").set((float) center.x, (float) center.y, (float) center.z,
                (float) Confinement.RADIUS);
        shader.safeGetUniform("SealPhase").set((float) (seconds % (Math.TAU * 100)), (float) progress,
                (float) flash, (float) opacity);
    }

    private static void palm(RenderLevelStageEvent event, Vec3 p, double seconds, double progress, boolean physical) {
        uniforms(p, seconds, progress, 0, CastingPose.smooth(progress * 8));
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var surface = physical ? SHIELD : SURFACE;
        var out = buffers.getBuffer(surface);
        double size = .10 + .12 * progress;
        var side = new Vec3(event.getCamera().getLeftVector()).scale(size);
        var up = new Vec3(event.getCamera().getUpVector()).scale(size);
        if (physical) {
            // A small copy of the engraving kindles in the palm as the ground traces out.
            out.addVertex(side.subtract(up).toVector3f()).setUv(7, -1);
            out.addVertex(side.add(up).toVector3f()).setUv(7, 1);
            out.addVertex(up.subtract(side).toVector3f()).setUv(9, 1);
            out.addVertex(side.add(up).scale(-1).toVector3f()).setUv(9, -1);
            buffers.endBatch(surface);
            return;
        }
        out.addVertex(side.subtract(up).toVector3f()).setUv(3, -1);
        out.addVertex(side.add(up).toVector3f()).setUv(3, 1);
        out.addVertex(up.subtract(side).toVector3f()).setUv(5, 1);
        out.addVertex(side.add(up).scale(-1).toVector3f()).setUv(5, -1);
        buffers.endBatch(surface);
    }
}

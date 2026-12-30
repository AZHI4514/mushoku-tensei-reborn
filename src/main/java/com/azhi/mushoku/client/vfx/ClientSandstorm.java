package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.earth.Sandstorm;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.SandstormView;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Paid, stationary sand walls. Late viewers and both camera modes sample the same world-space flow. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientSandstorm extends RenderType {
    private static final Map<UUID, SandstormView> FIELDS = new LinkedHashMap<>();
    private static ShaderInstance shader;
    private static TextureTarget target;
    private static final RenderType VOLUME = pass(false), COMPOSITE = pass(true);

    private ClientSandstorm() {
        super("sandstorm_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "sandstorm"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    @SubscribeEvent public static void receive(SandstormView.Received event) {
        var level = Minecraft.getInstance().level;
        var view = event.view;
        if (level == null || !view.dimension().equals(level.dimension().location())) return;
        // Login and respawn may resend a storm. Only the same cast can update its snapshot.
        FIELDS.put(view.id(), view);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        FIELDS.clear();
        if (wind != null) Minecraft.getInstance().getSoundManager().stop(wind);
        wind = null;
        release();
    }

    // Use a single wind bed even when several fields overlap.
    private static Wind wind;
    private static final class Wind extends AbstractTickableSoundInstance {
        private Wind() {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
            pitch = .72f;
            volume = .01f;
        }

        @Override public void tick() {
            var mc = Minecraft.getInstance();
            double strength = 0;
            if (mc.level != null) {
                Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
                for (var view : FIELDS.values()) {
                    long age = mc.level.getGameTime() - view.born();
                    var p = camera.subtract(view.origin());
                    double edge = Math.max(0, p.horizontalDistance() - Sandstorm.radius(age));
                    double height = Math.max(0, Math.max(-p.y, p.y - Sandstorm.HEIGHT));
                    strength = Math.max(strength, CastingPose.smooth(1 - Math.hypot(edge, height) / 22)
                            * CastingPose.smooth(age / 16.0) * CastingPose.smooth((Sandstorm.LIFETIME - age) / 32.0));
                }
            }
            volume = (float) (.46 * strength);
            if (FIELDS.isEmpty() || mc.level == null) stop();
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || FIELDS.isEmpty()) return;
        FIELDS.values().removeIf(view -> view.expired(mc.level.getGameTime()));
        if (!FIELDS.isEmpty() && (wind == null || wind.isStopped())) {
            wind = new Wind();
            mc.getSoundManager().play(wind);
        }
    }

    /** A compact clump of sand follows the actual casting hand until release or cancellation. */
    @SubscribeEvent public static void gather(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean emitted = false;
        for (var player : mc.level.players()) {
            double progress = ClientChant.sandstormProgress(player, partial);
            if (progress <= 0 || player.isInvisibleTo(mc.player) || player.isSpectator()) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            var palm = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            double size = (first ? .14 : .24) * CastingPose.smooth(progress * 6);
            var center = palm.add(player.getViewVector(partial).scale(size)).add(0, size * .35, 0);
            double time = progress * ClientChant.duration(player);
            var brush = new WaterCanvas(camera, buffers.getBuffer(type));
            sandClump(brush, center, size, time);
            emitted = true;
        }
        if (emitted) buffers.endBatch(type);
    }

    private static void sandClump(WaterCanvas brush, Vec3 center, double size, double time) {
        // Overlap larger ochre grains at the palm, with loose sunlit grains above them.
        for (int i = 0; i < 96; i++) {
            double spread = (i % 12 + 1) / 12.0;
            double angle = i * 2.4 + time * (.023 + .011 * spread);
            double lift = Math.sin(i * 1.73 + time * .046);
            double radius = size * spread * (.52 - .22 * lift * lift);
            double y = size * (.42 + .41 * spread * lift);
            var point = center.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            double grain = size * (.145 - .10 * spread);
            int color = switch (i % 5) {
                case 0 -> 0xffedaa;
                case 1 -> 0xedaa62;
                case 2 -> 0xd1843c;
                default -> lift > 0 ? 0xffca78 : 0xad652e;
            };
            brush.drop(point, grain, color, .98 - .24 * spread * spread);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || shader == null) return;
        if (FIELDS.isEmpty()) {
            if (target != null) release();
            return;
        }
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var camera = event.getCamera().getPosition();
        double now = mc.level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var views = new ArrayList<>(FIELDS.values());
        views.sort(Comparator.comparingDouble((SandstormView v) -> v.origin().distanceToSqr(camera)).reversed());
        for (var view : views) {
            double age = now - view.born();
            double r = Sandstorm.radius(age);
            var center = view.origin();
            if (r < .05 || age >= Sandstorm.LIFETIME || !center.closerThan(camera, 144)) continue;
            if (!event.getFrustum().isVisible(new AABB(center.add(-r, 0, -r), center.add(r, Sandstorm.HEIGHT, r)))) continue;
            float fade = (float) (CastingPose.smooth((144 - center.distanceTo(camera)) / 24)
                    * CastingPose.smooth((Sandstorm.LIFETIME - age) / 28));
            volume(mc, camera, view, age, r, fade);
        }
    }

    private static RenderType pass(boolean composite) {
        return create("sandstorm_" + (composite ? "composite" : "volume"), DefaultVertexFormat.POSITION,
                VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> shader))
                        .setTransparencyState(composite ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    private static void release() {
        if (target != null) target.destroyBuffers();
        target = null;
    }

    private static void volume(Minecraft mc, Vec3 camera, SandstormView view, double age,
                               double radius, float fade) {
        var main = mc.getMainRenderTarget();
        int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
        if (target == null || w != target.width || h != target.height) {
            release();
            target = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            target.setClearColor(0, 0, 0, 0);
        }
        var buffers = mc.renderBuffers().bufferSource();
        var origin = view.origin().subtract(camera);
        float light = .46f + .54f * mc.level.getMaxLocalRawBrightness(BlockPos.containing(view.origin()).above(2)) / 15f;
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.safeGetUniform("StormCenter").set((float) origin.x, (float) origin.y, (float) origin.z, (float) radius);
        shader.safeGetUniform("StormShape").set((float) Sandstorm.HEIGHT, (float) (radius / Sandstorm.RADIUS));
        shader.safeGetUniform("StormMotion").set((float) (age / 20), (float) (view.id().getLeastSignificantBits() & 255), light, fade);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        try {
            quad(buffers, VOLUME);
        } finally {
            var weather = mc.levelRenderer.getWeatherTarget();
            (weather == null ? main : weather).bindWrite(true);
        }
        shader.setSampler("SceneDepth", target.getColorTextureId());
        shader.safeGetUniform("StormMotion").set(0f, 0f, 0f, -1f);
        quad(buffers, COMPOSITE);
    }

    private static void quad(MultiBufferSource.BufferSource buffers, RenderType type) {
        var out = buffers.getBuffer(type);
        out.addVertex(-1, -1, 0);
        out.addVertex(1, -1, 0);
        out.addVertex(1, 1, 0);
        out.addVertex(-1, 1, 0);
        buffers.endBatch(type);
    }
}

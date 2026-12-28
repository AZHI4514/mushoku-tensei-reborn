package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.DeepMist;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.DeepMistView;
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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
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

/** Cast previews follow the hands. Paid fog banks stay in world space, including while outside the player's view. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientDeepMist extends RenderType {
    private static final Map<UUID, DeepMistView> FIELDS = new LinkedHashMap<>();
    private static ShaderInstance shader;
    private static TextureTarget target;
    private static final RenderType VOLUME = pass(false), COMPOSITE = pass(true);

    private ClientDeepMist() {
        super("mist_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "deep_mist"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    @SubscribeEvent public static void receive(DeepMistView.Received event) {
        var level = Minecraft.getInstance().level;
        var view = event.view;
        if (level == null || !view.dimension().equals(level.dimension().location())) return;
        // Login and respawn may resend a bank. Only the same cast can update its snapshot.
        FIELDS.put(view.id(), view);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        FIELDS.clear();
        release();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null && !FIELDS.isEmpty()) FIELDS.values().removeIf(view -> view.expired(level.getGameTime()));
    }

    private record Bank(Vec3 center, DeepMist.Frame frame, double seconds, long seed) {}

    // NORMAL draws fire rings and other players' flames behind the mist.
    // LOWEST draws the first-person palm flame in front of the distant fog.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || shader == null) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        var camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var banks = new ArrayList<Bank>();
        for (var player : level.players()) {
            double progress = ClientChant.mistProgress(player, partial);
            if (progress <= 0) continue;
            var feet = player.getPosition(partial);
            if (!feet.closerThan(camera, 128)) continue;
            var preview = DeepMist.forming(progress);
            double elapsed = progress * ClientChant.duration(player);
            if (preview.water() * (1 - preview.frost()) > .01) {
                Vec3 palm = player == mc.player && FirstPersonCastEffects.localView()
                        ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                        : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
                waterfall(mc, event, palm, feet, elapsed, preview.water() * (1 - preview.frost()));
            }
            banks.add(new Bank(feet, preview, (elapsed - ClientChant.duration(player)) / 20, player.getUUID().getLeastSignificantBits()));
        }
        for (var view : FIELDS.values()) {
            if (!view.origin().closerThan(camera, 128)) continue;
            double age = level.getGameTime() - view.born() + (double) partial;
            banks.add(new Bank(view.origin(), DeepMist.active(age), age / 20, view.owner().getLeastSignificantBits()));
        }
        if (banks.isEmpty()) {
            release();
            return;
        }
        banks.sort(Comparator.comparingDouble((Bank b) -> b.center.distanceToSqr(camera)).reversed());
        for (var bank : banks) {
            var center = bank.center;
            double r = bank.frame.radius();
            if (!bank.frame.visible() || r < .05) continue;
            if (!event.getFrustum().isVisible(new AABB(center.add(-r, -2, -r), center.add(r, 9, r)))) continue;
            volume(mc, camera, bank);
        }
    }

    /** Several ribbons with bright crests descend from the actual casting palm to the growing pool. */
    private static void waterfall(Minecraft mc, RenderLevelStageEvent event, Vec3 palm, Vec3 feet, double age, double strength) {
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        var down = feet.y + .09 - palm.y;
        for (int strand = 0; strand < 5; strand++) {
            var previous = palm;
            double base = strand * Math.PI * .4;
            for (int k = 1; k <= 16; k++) {
                double t = k / 16.0;
                double angle = base - 1.7 * t + age * .046;
                double radius = (.025 + .27 * t) * Math.sin(t * 1.9);
                Vec3 p = palm.add(Math.cos(angle) * radius, down * t * t, Math.sin(angle) * radius);
                double crest = Math.pow(.5 + .5 * Math.cos(base + age * .54 - 19 * t), 4);
                canvas.line(previous, p, .007 + .023 * t, 0x7bbec7, .48 * strength);
                canvas.line(previous, p, .004 + .011 * t, 0xeaffff, (.23 + .63 * crest) * strength);
                previous = p;
            }
        }
        buffers.endBatch(type);
    }

    private static RenderType pass(boolean composite) {
        return create("deep_mist_" + (composite ? "composite" : "volume"), DefaultVertexFormat.POSITION,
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

    private static void volume(Minecraft mc, Vec3 camera, Bank bank) {
        var main = mc.getMainRenderTarget();
        int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
        if (target == null || w != target.width || h != target.height) {
            release();
            target = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            target.setClearColor(0, 0, 0, 0);
        }
        var buffers = mc.renderBuffers().bufferSource();
        var origin = bank.center.subtract(camera);
        var f = bank.frame;
        double distanceFade = CastingPose.smooth((128 - origin.length()) / 32);
        float light = .34f + .66f * mc.level.getMaxLocalRawBrightness(BlockPos.containing(bank.center).above(2)) / 15f;
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.safeGetUniform("MistCenter").set((float) origin.x, (float) origin.y, (float) origin.z, (float) f.radius());
        shader.safeGetUniform("MistPhase").set((float) f.water(), (float) f.steam(), (float) f.frost(), (float) f.spread());
        shader.safeGetUniform("MistMotion").set((float) bank.seconds, (float) (bank.seed & 255), light, (float) (f.fade() * distanceFade));
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        try {
            quad(buffers, VOLUME);
        } finally {
            var weather = mc.levelRenderer.getWeatherTarget();
            (weather == null ? main : weather).bindWrite(true);
        }
        shader.setSampler("SceneDepth", target.getColorTextureId());
        shader.safeGetUniform("MistMotion").set(0f, 0f, 0f, -1f);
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

package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.IcePillar;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.FieldBloom;
import com.azhi.mushoku.magic.runtime.FieldFreeze;
import com.azhi.mushoku.magic.runtime.WaterFilm;
import com.azhi.mushoku.registry.ModBlocks;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Hand-sized frost rosette, then short-lived facets on each advancing shelf of solid ice. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientField {
    private static final List<FieldBloom> BLOOMS = new ArrayList<>();
    private static final int LIFE = 17;

    private static final ResourceLocation FROST =
            ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");

    private ClientField() {}

    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "field_frost"),
                (g, delta) -> {
                    var mc = Minecraft.getInstance();
                    if (mc.player == null || mc.options.hideGui || mc.getCameraEntity() != mc.player
                            || !mc.options.getCameraType().isFirstPerson() || !(FieldFreeze.trapped(mc.player) || WaterFilm.frozen(mc.player))) return;
                    RenderSystem.enableBlend();
                    g.setColor(.84f, .96f, 1f, .84f);
                    g.blit(FROST, 0, 0, 0, 0f, 0f, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight());
                    g.setColor(1f, 1f, 1f, 1f);
                    RenderSystem.disableBlend();
                });
    }

    @SubscribeEvent public static void input(MovementInputUpdateEvent event) {
        if (!FieldFreeze.trapped(event.getEntity()) && !WaterFilm.frozen(event.getEntity())) return;
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent public static void receive(FieldBloom.Received event) {
        var level = Minecraft.getInstance().level;
        var bloom = event.bloom;
        if (level == null || !bloom.dimension().equals(level.dimension().location())
                || level.getGameTime() - bloom.born() >= LIFE) return;
        BLOOMS.add(bloom);
        int count = ClientWater.budget(bloom.tops().size() * 2);
        for (int i = 0; i < count; i++) {
            var pos = bloom.tops().get(i % bloom.tops().size());
            level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + level.random.nextDouble(),
                    pos.getY() + 1, pos.getZ() + level.random.nextDouble(),
                    (pos.getX() - bloom.center().getX()) * .025, .16, (pos.getZ() - bloom.center().getZ()) * .025);
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BLOOMS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) BLOOMS.removeIf(bloom -> level.getGameTime() - bloom.born() >= LIFE);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var c = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        for (var p : mc.level.players()) {
            double progress = Math.max(ClientChant.fieldProgress(p, partial), ClientChant.icePillarProgress(p, partial));
            if (progress <= 0 || p.isInvisibleTo(mc.player)) continue;
            boolean first = p == mc.player && FirstPersonCastEffects.localView();
            var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(p, partial, ClientChant.pose(p, partial));
            var up = p.getUpVector(partial);
            var side = p.getViewVector(partial).cross(up);
            double radius = smooth(progress * 3) * (first ? .135 : .32 * p.getScale());
            IceMesh.block(c, hand, radius * .38, progress * 5, .84);
            for (int i = 0; i < 6; i++) {
                double angle = i * Math.PI / 3 + progress * 3.8;
                var axis = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                var tip = hand.add(axis.scale(radius));
                IceCrystal.draw(c, tip, axis, radius * .81, angle, .92);
                var chip = hand.add(axis.scale(radius * (1.76 - .55 * progress)));
                IceMesh.chip(c, chip, radius * .12, angle + progress * 12, .87);
            }
        }
        for (var bloom : BLOOMS) {
            double age = mc.level.getGameTime() - bloom.born() + (double) partial;
            double fade = 1 - smooth((age - 5) / (LIFE - 5));
            for (var pos : bloom.tops()) {
                if (!mc.level.hasChunkAt(pos) || !mc.level.getBlockState(pos.above()).isAir()) continue;
                var state = mc.level.getBlockState(pos);
                if (state.is(ModBlocks.PILLAR_ICE.get())) {
                    // Keep the solid silhouette on the real top face. Only flecks fly beyond its rim.
                    int dx = pos.getX() - bloom.center().getX(), dz = pos.getZ() - bloom.center().getZ();
                    double phase = Math.clamp(age / LIFE, 0, 1);
                    double growth = IcePillar.growth(phase);
                    var corner = Vec3.atBottomCenterOf(pos).add(0, 1, 0);
                    var out = new Vec3(dx - .5, 0, dz - .5).normalize();
                    double roll = dx * 2 + dz * 4 + age * .21;
                    var tip = corner.add(out.scale(.72));
                    var axis = out.scale(.18).add(0, 1, 0).normalize();
                    IceCrystal.draw(c, tip, axis, .66 * growth * fade, roll, fade);
                    for (int i = 0; i < 3; i++) {
                        var dir = out.yRot((i - 1) * .56f);
                        var fleck = corner.add(dir.scale(.53 + (.24 + .09 * i) * Math.sin(Math.PI * growth)))
                                .add(0, (.26 + .11 * i) * Math.sin(Math.PI * phase), 0);
                        IceMesh.chip(c, fleck, (.045 + .013 * i) * fade, roll + i, fade);
                    }
                    continue;
                }
                if (!state.is(ModBlocks.FIELD_ICE.get())) continue;
                var root = Vec3.atBottomCenterOf(pos).add(0, .96, 0);
                int x = pos.getX() - bloom.center().getX(), z = pos.getZ() - bloom.center().getZ();
                var axis = new Vec3(x * .12, 1, z * .12).normalize();
                double seed = Math.floorMod(pos.asLong() ^ (x * 13L + z), 17) / 17.0;
                double length = (.66 + 1.18 * seed) * smooth(age / 4) * fade;
                IceCrystal.draw(c, root.add(axis.scale(length)), axis, length, seed * 6, fade);
                var chip = root.add(axis.scale(1.34 * age / 8)).add(0, -.009 * age * age, 0);
                IceMesh.chip(c, chip, (.08 + .07 * seed) * fade, seed * 5 + .26 * age, fade);
            }
        }
        buffers.endBatch(type);
    }
}

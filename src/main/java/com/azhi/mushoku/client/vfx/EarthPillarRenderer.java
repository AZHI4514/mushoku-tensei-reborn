package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.PillarPlan;
import com.azhi.mushoku.magic.runtime.EarthPillarEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;
import static com.azhi.mushoku.magic.core.earth.PillarPlan.GATHER;

/** Loose stones and their dust settle into the spinning boulder before it drops. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class EarthPillarRenderer extends EntityRenderer<EarthPillarEntity> {
    private static final ResourceLocation ROCK = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/entity/earth_pillar.png");
    private static final ResourceLocation POWDER = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/blizzard/powder.png");
    private static final int FRAGMENTS = 32;
    private final Set<EarthPillarEntity> dusted = Collections.newSetFromMap(new WeakHashMap<>());

    private EarthPillarRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.EARTH_PILLAR.get(), EarthPillarRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(EarthPillarEntity rock) { return ROCK; }

    @Override public boolean shouldRender(EarthPillarEntity rock, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(rock.getBoundingBox().inflate(6).expandTowards(0, -PillarPlan.HEIGHT, 0));
    }

    // Use the synchronized phase even when tracking begins in mid-fall or on the last impact frame.
    @Override public Vec3 getRenderOffset(EarthPillarEntity rock, float partial) {
        double y = rock.impactAge() >= 0 ? rock.stopY()
                : rock.originY() - PillarPlan.drop(rock.age() - 1 + partial);
        return new Vec3(0, y - (rock.yOld + partial * (rock.getY() - rock.yOld)), 0);
    }

    @Override public void render(EarthPillarEntity rock, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        double age = Math.max(0, rock.age() - 1 + partial);
        int lit = LightTexture.pack(Math.max(7, LightTexture.block(light)), LightTexture.sky(light));
        var stone = buffers.getBuffer(RenderType.entityCutoutNoCull(ROCK));
        int seed = rock.getId();
        if (rock.impactAge() < 0) {
            double size = smooth((age / GATHER - .16) / .72);
            double fall = PillarPlan.drop(age);
            if (size > 0) {
                drawStone(pose, stone, lit, PillarMesh.ROCK, 0, PillarPlan.RADIUS, 0,
                        size * PillarPlan.RADIUS, seed + age * .045 + fall * .08);
            }
            if (age < GATHER) gather(pose, buffers, stone, lit, seed, age);
            if (fall > 0) streaks(pose, buffers.getBuffer(RenderType.debugQuads()), fall, age);
        } else {
            double t = rock.age() - rock.impactAge() + partial;
            debris(pose, stone, lit, seed, t);
            if (t < 3 && dusted.add(rock)) dust(rock);
            var glow = buffers.getBuffer(RenderType.debugQuads());
            impactFront(pose, glow, t);
            impactRing(pose, glow, t);
        }
    }

    // Reconstruct each path from synchronized age, including when an observer starts tracking mid-gather.
    private static Vec3 fragment(int seed, int i, double age) {
        double phase = i * 1.79 + seed * .37;
        double start = .06 + (i % 7) * .067;
        double pull = smooth((age / GATHER - start) / .46);
        // Orbital Laser strike.wgsl debris_angle, with staggered heights and inward acceleration.
        double a = (i * .381966 + seed * .1137) * Math.TAU + age * .065 + .62 * pull;
        double r = 3.48 + .94 * Math.cos(i * 4.12) + .24 * Math.sin(phase + age * .23);
        double h = 2.45 * Math.sin(phase) + .46 * Math.sin(i + age * .27);
        return new Vec3(r * Math.cos(a), h, r * Math.sin(a)).scale(1 - pull);
    }

    private void gather(PoseStack pose, MultiBufferSource buffers, VertexConsumer stone, int lit,
                        int seed, double age) {
        // Keep both materials visible on a reduced budget. Finish the opaque batch before the dust.
        int count = ClientWater.budget(FRAGMENTS * 2);
        for (int i = 0; i < (count + 1) / 2; ++i) {
            Vec3 p = fragment(seed, i, age);
            double radius = (.17 + .105 * (i % 4)) * smooth((age - i % 3) / 4);
            if (radius > .01 && p.lengthSqr() > .01)
                drawStone(pose, stone, lit, PillarMesh.CHIP, p.x, PillarPlan.RADIUS + p.y, p.z,
                        radius, i * 2.4 + age * (.12 + .04 * (i % 5)));
        }
        if (count < 2) return;
        var sand = buffers.getBuffer(StormRenderTypes.SHEET.apply(POWDER));
        double opacity = smooth(age / 5) * smooth((GATHER - age) / 5);
        for (int i = 0; i < count / 2; ++i) {
            // Lighter grains trail their stone and follow it inside the growing surface.
            Vec3 p = fragment(seed, i, age - 1.65);
            int alpha = (int) (148 * opacity * smooth(p.length() / 1.65));
            if (alpha == 0) continue;
            pose.pushPose();
            pose.translate(p.x, PillarPlan.RADIUS + p.y, p.z);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.mulPose(Axis.ZP.rotation((float) (i * 1.9 + .055 * age)));
            float s = (float) (1.03 + .31 * Math.sin(i * 3.3 + age * .14));
            pose.scale(s, s * .76f, 1);
            sand.addVertex(pose.last(), -1, 1, 0).setUv(0, 0).setColor(250, 210, 143, alpha);
            sand.addVertex(pose.last(), -1, -1, 0).setUv(0, 1).setColor(185, 125, 72, alpha);
            sand.addVertex(pose.last(), 1, -1, 0).setUv(1, 1).setColor(185, 125, 72, alpha);
            sand.addVertex(pose.last(), 1, 1, 0).setUv(1, 0).setColor(250, 210, 143, alpha);
            pose.popPose();
        }
    }

    private static void drawStone(PoseStack pose, VertexConsumer out, int light, PillarMesh mesh,
                                  double x, double y, double z, double radius, double spin) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation((float) spin));
        pose.mulPose(Axis.XP.rotation((float) (.7 * spin)));
        float r = (float) radius;
        pose.scale(r, r, r);
        mesh.draw(pose.last(), out, light);
        pose.popPose();
    }

    /** strike.wgsl meteor_storm: seven preferred rays, a spread of launch angles and ballistic return. */
    private static void debris(PoseStack pose, VertexConsumer out, int light, int seed, double time) {
        var random = RandomSource.create(seed);
        int count = ClientWater.budget(48);
        for (int i = 0; i < count; i++) {
            double h1 = random.nextDouble(), h2 = random.nextDouble();
            double h3 = random.nextDouble(), h4 = random.nextDouble();
            double t = time - 2 * h3 * h3;
            if (t <= 0) continue;
            double ray = Math.floor(h1 * 7) * Math.TAU / 7 + seed * .3;
            double az = h4 < .6 ? ray + (h2 - .5) * .18 : h1 * Math.TAU;
            double elev = .15 + 1.2 * Math.pow(h3, .7);
            double speed = (.26 + .38 * h4 * h4) * (.7 + .6 * h2);
            double distance = .32 + .8 * h2 + Math.cos(elev) * speed * t;
            double y = .55 + Math.sin(elev) * speed * t - .036 * t * t;
            double r = (.13 + .43 * h1 * h4) * (1 - smooth((time - 10) / 13));
            if (y > 0 && r > .01)
                drawStone(pose, out, light, PillarMesh.CHIP, distance * Math.cos(az), y,
                        distance * Math.sin(az), r, az + t * .29);
        }
    }

    private static void dust(EarthPillarEntity rock) {
        int count = ClientWater.budget(54);
        var random = RandomSource.create(rock.getId());
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Math.TAU, r = .6 + random.nextDouble() * 1.4;
            double x = Math.cos(a), z = Math.sin(a);
            rock.level().addParticle(ParticleTypes.POOF, rock.getX() + x * r, rock.stopY() + .25,
                    rock.getZ() + z * r, x * .21, .04 + random.nextDouble() * .22, z * .21);
        }
    }

    // A horizontal ring alone disappears edge-on. Give the leading edge height,
    // then let the translucent wake lift and thin behind the stone spray.
    private static void impactFront(PoseStack pose, VertexConsumer out, double t) {
        double alpha = 1 - smooth((t - 5) / 12);
        if (alpha <= 0) return;
        double spread = 1 - Math.exp(-t * .18);
        double r = .8 + 4.9 * spread;
        for (int i = 0; i < 96; ++i) {
            double a = i * Math.TAU / 96, b = (i + 1) * Math.TAU / 96;
            double ha = .27 + .12 * Math.sin(7 * a + t * .52);
            double hb = .27 + .12 * Math.sin(7 * b + t * .52);
            // Broken, bright crest against the ground and a softer blue veil behind it.
            double pulse = alpha * (.85 + .15 * Math.cos(5 * a - t * .33));
            point(pose, out, a, r - .1, ha - .14, 0x37badd, pulse * .35);
            point(pose, out, a, r, ha, 0xadffff, pulse);
            point(pose, out, b, r, hb, 0xadffff, pulse);
            point(pose, out, b, r - .1, hb - .14, 0x37badd, pulse * .35);
            point(pose, out, a, r, ha, 0x45eaff, pulse);
            point(pose, out, a, r - .55 * spread, ha * 2.7 + .45, 0x188abd, 0);
            point(pose, out, b, r - .55 * spread, hb * 2.7 + .45, 0x188abd, 0);
            point(pose, out, b, r, hb, 0x45eaff, pulse);
        }
    }

    private static void impactRing(PoseStack pose, VertexConsumer out, double t) {
        double spread = 1 - Math.pow(1 - Math.min(1, t / 15), 2);
        double alpha = 1 - spread;
        if (alpha <= .01) return;
        double r = .5 + 5 * spread, width = .24 - .17 * spread;
        int rgb = 0x9efbff;
        pose.pushPose();
        pose.translate(0, .15 + .18 * spread, 0);
        pose.mulPose(Axis.YP.rotation((float) (t * .09)));
        for (int i = 0; i < 80; ++i) {
            if (i % 20 == 19) continue;
            double a = i * Math.TAU / 80, b = (i + 1) * Math.TAU / 80;
            double w = width * (1 - (i % 20) / 32.0);
            point(pose, out, a, r - w, 0, rgb, .32 * alpha);
            point(pose, out, a, r + w, 0, rgb, alpha);
            point(pose, out, b, r + w, 0, rgb, alpha);
            point(pose, out, b, r - w, 0, rgb, .32 * alpha);
        }
        pose.popPose();
    }

    private static void streaks(PoseStack pose, VertexConsumer out, double fall, double age) {
        for (int i = 0; i < 17; i++) {
            double a = i * Math.TAU / 17 + age * .035;
            double length = Math.min(1 + i % 5, fall);
            double start = 1.5 + (i % 4) * .32;
            point(pose, out, a - .028, 2, start, 0x9bebfa, .64);
            point(pose, out, a + .028, 2, start, 0x9bebfa, .64);
            point(pose, out, a + .01, 2.2, start + length, 0x76cfe9, 0);
            point(pose, out, a - .01, 2.2, start + length, 0x76cfe9, 0);
        }
    }

    private static void point(PoseStack pose, VertexConsumer out, double angle, double radius,
                              double y, int rgb, double alpha) {
        out.addVertex(pose.last(), (float) (radius * Math.cos(angle)), (float) y, (float) (radius * Math.sin(angle)))
                .setColor(rgb >> 16, (rgb >> 8) & 255, rgb & 255, (int) (255 * alpha));
    }
}

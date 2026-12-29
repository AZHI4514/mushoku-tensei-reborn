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

/** Blue compression rings, a spinning body, then a fan of cold stone fragments. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class EarthPillarRenderer extends EntityRenderer<EarthPillarEntity> {
    private static final ResourceLocation ROCK = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/entity/earth_pillar.png");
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
            double size = smooth(age / (GATHER * .86));
            double fall = PillarPlan.drop(age);
            if (size > 0) {
                drawStone(pose, stone, lit, PillarMesh.ROCK, 0, PillarPlan.RADIUS, 0,
                        size * PillarPlan.RADIUS, seed + age * .045 + fall * .08);
            }
            int pieces = ClientWater.budget(20);
            for (int i = 0; i < pieces; ++i) {
                // Orbital Laser strike.wgsl debris_angle, scaled to a four-block core.
                double a = (i * .381966 + seed * .1137) * Math.TAU + age * .12;
                double gather = smooth((age - i % 6) / (GATHER - 5.0));
                double r = 4.1 - 2.7 * gather;
                double y = 2 + (1 - gather) * 2.8 * Math.sin(i * 3.8 + age * .17);
                double radius = (.19 + .07 * (i % 4)) * smooth(age / 5) * (1 - gather);
                if (radius > .01)
                    drawStone(pose, stone, lit, PillarMesh.CHIP, Math.cos(a) * r, y, Math.sin(a) * r, radius, a);
            }
            var glow = buffers.getBuffer(RenderType.debugQuads());
            double flash = smooth(age / 5) * (1 - smooth((age - GATHER) / 6));
            ring(pose, glow, 2.3, 3.6 - size, .15, age * .13, .23, flash, 0x76edff);
            ring(pose, glow, 1.55, 3.35 - size, .068, -age * .16, -.31, flash, 0xb8ffff);
            double ground = fall - PillarPlan.HEIGHT + .04;
            ring(pose, glow, ground, 2, .075, age * .045, 0, .8 * smooth(age / 5), 0x52d7ee);
            ring(pose, glow, ground + .008, 1.8 - .9 * smooth(age / GATHER), .05,
                    -age * .1, 0, .65 * smooth(age / 6), 0xacfbff);
            if (fall > 0) streaks(pose, glow, fall, age);
        } else {
            double t = rock.age() - rock.impactAge() + partial;
            debris(pose, stone, lit, seed, t);
            if (t < 3 && dusted.add(rock)) dust(rock);
            var glow = buffers.getBuffer(RenderType.debugQuads());
            impactFront(pose, glow, t);
            double spread = 1 - Math.pow(1 - Math.min(1, t / 15), 2);
            ring(pose, glow, .15 + .18 * spread, .5 + 5 * spread, .24 - .17 * spread,
                    t * .09, 0, 1 - spread, 0x9efbff);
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

    private static void ring(PoseStack pose, VertexConsumer out, double y, double r, double width,
                             double spin, double tilt, double alpha, int rgb) {
        if (alpha <= .01) return;
        pose.pushPose();
        pose.translate(0, y, 0);
        pose.mulPose(Axis.ZP.rotation((float) tilt));
        pose.mulPose(Axis.YP.rotation((float) spin));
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

package com.azhi.mushoku.client.vfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** A curved water sheet carries its own flowing foam coordinates. Camera-relative positions. */
record SplashMesh(VertexConsumer out, Vec3 right, Vec3 up) {
    private static final double TURN = Math.PI * 2;

    record Point(Vec3 pos, double u, double v, double froth, double light, double alpha) {}

    private void vertex(Point p) {
        var pos = p.pos();
        out.addVertex((float) pos.x, (float) pos.y, (float) pos.z).setUv((float) p.u(), (float) p.v())
                .setColor(0, channel(p.froth()), channel(p.light()), channel(p.alpha()));
    }

    private static int channel(double x) { return (int) Math.clamp(x * 255, 0, 255); }

    void strip(Point[] previous, Point[] current) {
        for (int i = 1; i < previous.length; i++) {
            vertex(previous[i - 1]);
            vertex(current[i - 1]);
            vertex(current[i]);
            vertex(previous[i]);
        }
    }

    void drop(Vec3 p, double size, double aspect, double alpha) {
        Vec3 dx = right.scale(size), dy = up.scale(size * aspect);
        bead(p.subtract(dx).subtract(dy), -1, -1, alpha);
        bead(p.add(dx).subtract(dy), 1, -1, alpha);
        bead(p.add(dx).add(dy), 1, 1, alpha);
        bead(p.subtract(dx).add(dy), -1, 1, alpha);
    }

    private void bead(Vec3 p, float u, float v, double alpha) {
        out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv(u, v).setColor(255, 0, 0, channel(alpha));
    }

    // Rotate two rippling lips around the gathered water. The orbit contracts as the spell comes ready.
    void gather(Vec3 palm, double progress, double time, double size) {
        double r = size * smooth(progress * 5) * (.6 + .4 * smooth(progress));
        if (r < .001) return;
        Point[] last = null;
        for (int i = 0; i <= 24; i++) {
            double a = TURN * i / 24;
            double roll = a * 3 - time * .23;
            var row = new Point[9];
            for (int k = 0; k <= 8; k++) {
                double lat = Math.PI * (k / 8.0 - .5);
                double lip = Math.sin(roll + 2.8 * lat);
                double radius = r * Math.cos(lat) * (1 + .12 * lip + .06 * Math.sin(5 * a + .16 * time));
                double h = r * Math.sin(lat) * (.95 + .11 * Math.cos(.19 * time));
                var pos = palm.add(Math.cos(a) * radius, h, Math.sin(a) * radius);
                row[k] = new Point(pos, 5 * i - time, k * 7 + 6 * lip, .09 + .69 * smooth((lip - .58) * 3),
                        .52 + .26 * Math.sin(lat) + .17 * lip, .86);
            }
            if (last != null) strip(last, row);
            last = row;
        }
        for (int i = 0; i < 15; i++) {
            double a = i * 2.4 + time * .13;
            double path = (i * .618 + time * .035) % 1;
            double distance = r * (1 + (1 - path) * (1 - path) * (1.4 - .7 * progress));
            drop(palm.add(Math.cos(a) * distance, r * (path - .5 + .44 * Math.sin(3 * a)),
                    Math.sin(a) * distance), r * (.048 + .075 * path), 1.24, smooth(path * 4));
        }
    }

    // A close, moving film, scaled to the body of the soaked target. No hitbox or motion changes.
    void coat(Entity entity, Vec3 foot, double time) {
        double h = Math.max(.18, entity.getBbHeight());
        double r = .56 * Math.max(.25, entity.getBbWidth());
        double phase = time * .09 + entity.getId();
        Point[] last = null;
        for (int i = 0; i <= 16; i++) {
            double a = TURN * i / 16;
            var row = new Point[3];
            for (int k = 0; k < row.length; k++) {
                double y = .08 + k * .43 + .04 * Math.sin(phase + 3 * a + k);
                var pos = foot.add(r * Math.cos(a), h * y, r * Math.sin(a));
                row[k] = new Point(pos, 6 * i, 23 * k + time * .76, .16, .91, k == 1 ? .45 : .12);
            }
            if (last != null) strip(last, row);
            last = row;
        }
        for (int i = 0; i < 11; i++) {
            double a = i * 2.4 + phase * .15;
            double p = (i * .41 + time * .036) % 1;
            drop(foot.add(r * Math.cos(a), h * (.95 - .9 * p * p), r * Math.sin(a)),
                    Math.min(.064, .14 * r), 1.45 + .6 * p, .98 * smooth((1 - p) * 6));
        }
    }
}

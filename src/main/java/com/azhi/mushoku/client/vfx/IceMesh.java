package com.azhi.mushoku.client.vfx;

import net.minecraft.world.phys.Vec3;

/** Closed geometry in world space. The facets facing away from the viewer are skipped. */
final class IceMesh {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 LIGHT = new Vec3(-.48, .80, -.36).normalize();
    private static final Vec3 X = new Vec3(1, 0, 0);

    private IceMesh() {}

    private static int ice(double sun) {
        return sun > .77 ? 0xd4faff : sun > .42 ? 0x9ce9fc : sun > .04 ? 0x65c4eb
                : sun > -.42 ? 0x3c92c7 : 0x295a8e;
    }

    /** A broken chunk with a sloping cut, an uneven footprint and a bright chipped edge. */
    static void chip(WaterCanvas c, Vec3 centre, double r, double spin, double alpha) {
        if (r < .001 || alpha < .01) return;
        var x = X.yRot((float) spin).scale(r);
        var y = UP.xRot((float) (spin * .73)).yRot((float) spin).scale(r);
        var z = x.cross(y).normalize().scale(r);
        var a = centre.subtract(x).subtract(z.scale(.53));
        var b = centre.add(x.scale(.57)).subtract(z.scale(.8));
        var d = centre.add(x.scale(.95)).add(z.scale(.51));
        var e = centre.subtract(x.scale(.67)).add(z.scale(.88));
        var topA = a.add(y.scale(.42));
        var topB = b.add(y.scale(1.12));
        var topD = d.add(y.scale(.56));
        var topE = e.add(y.scale(.32));
        var bottom = centre.subtract(y.scale(.91)).add(z.scale(.23));
        facet(c, topA, topD, topB, topB, alpha);
        facet(c, topA, topE, topD, topD, alpha);
        facet(c, a, topA, topB, b, alpha);
        facet(c, b, topB, topD, d, alpha);
        facet(c, d, topD, topE, e, alpha);
        facet(c, e, topE, topA, a, alpha);
        facet(c, a, b, bottom, bottom, alpha);
        facet(c, b, d, bottom, bottom, alpha);
        facet(c, d, e, bottom, bottom, alpha);
        facet(c, e, a, bottom, bottom, alpha);
    }

    private static void facet(WaterCanvas c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, double alpha) {
        var n = b.subtract(a).cross(d.subtract(a)).normalize();
        if (n.dot(c.camera.subtract(a)) <= 0) return;
        double sun = n.dot(LIGHT);
        c.quad(a, b, d, e, ice(sun), alpha);
        if (sun > .1) c.quad(a, b, b.lerp(d, .16), a.lerp(e, .16), 0xeaffff, alpha);
    }

    // Flat faces inset from the corners. Bridge adjacent edges with bright bevels.
    static void block(WaterCanvas c, Vec3 centre, double radius, double turn, double opacity) {
        if (radius < .005 || opacity <= 0) return;
        double r = radius * .86;
        var x = X.yRot((float) turn);
        var y = UP.zRot((float) (.32 + .15 * Math.sin(turn))).yRot((float) turn);
        var z = x.cross(y).normalize();
        Vec3[] axes = {y.cross(z).normalize().scale(r), y.scale(r), z.scale(r)};
        var eye = c.camera.subtract(centre);
        for (int i = 0; i < 3; i++) {
            Vec3 a = axes[i], b = axes[(i + 1) % 3], d = axes[(i + 2) % 3];
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 n = a.scale(sign);
                Vec3 face = centre.add(n);
                if (n.dot(eye) > r * r) {
                    var u = b.scale(.76);
                    var v = d.scale(.76);
                    Vec3 p = face.subtract(u).subtract(v), q = face.add(u).subtract(v);
                    Vec3 s = face.add(u).add(v), t = face.subtract(u).add(v);
                    double sun = n.dot(LIGHT) / r;
                    c.quad(p, q, s, t, ice(sun), .94 * opacity);
                    // Diagonal internal planes, a hairline fracture and a white edge.
                    var high = n.scale(.004);
                    var k = p.lerp(s, .55).add(high);
                    c.quad(t.add(high), p.lerp(t, .44).add(high), q.lerp(s, .64).add(high),
                            s.add(high), 0xe5ffff, .27 * opacity);
                    var crack = p.lerp(q, .33).add(high);
                    c.line(crack, k, .023 * r, 0xeaffff, opacity);
                    c.line(k, s.lerp(q, .18).add(high), .012 * r, 0xa5edff, opacity);
                    c.line(k, t.lerp(p, .28).add(high), .01 * r, 0xa5edff, opacity);
                    c.line(p, q, .026 * r, 0xf5ffff, opacity);
                }
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 m = b.scale(side);
                    var edge = n.add(m);
                    if (edge.dot(eye) <= r * r * 1.76) continue;
                    var mid = face.add(m.scale(.76));
                    var outer = centre.add(m).add(n.scale(.76));
                    var v = d.scale(.76);
                    int color = edge.dot(LIGHT) > 0 ? 0xf3ffff : 0x87dffa;
                    c.quad(mid.subtract(v), mid.add(v), outer.add(v), outer.subtract(v), color, opacity);
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            var a = axes[0].scale((i & 1) == 0 ? 1 : -1);
            var b = axes[1].scale((i & 2) == 0 ? 1 : -1);
            var d = axes[2].scale((i & 4) == 0 ? 1 : -1);
            var tip = centre.add(a.add(b).add(d).scale(.76));
            var p = tip.add(a.scale(.24));
            c.quad(p, tip.add(b.scale(.24)), tip.add(d.scale(.24)), p, 0xebffff, .96 * opacity);
        }
    }

    /** Orbital Laser crystalbloom.wgsl cb_frame and cb_apex. Switch poles for axial shots. */
    static Vec3 tangent(Vec3 axis) {
        return axis.cross(Math.abs(axis.y) > .96 ? X : UP).normalize();
    }

    static void spike(WaterCanvas c, Vec3 base, Vec3 axis, double length, double roll, double opacity) {
        if (length < .005 || opacity <= 0) return;
        double radius = length * (.128 + .033 * Math.cos(roll * 3));
        var u = tangent(axis);
        var w = u.cross(axis);
        var e1 = u.scale(Math.cos(roll)).add(w.scale(Math.sin(roll)));
        var e2 = w.scale(Math.cos(roll)).subtract(u.scale(Math.sin(roll)));
        Vec3 peak = base.add(axis.scale(length)).add(e1.scale(radius * .37)).add(e2.scale(-radius * .24));
        var shoulder = base.add(axis.scale(.43 * length));
        var last = shoulder.add(e1.scale(radius));
        var foot = base.add(e1.scale(radius * .60));
        for (int i = 1; i <= 6; i++) {
            double a = Math.PI / 3 * i;
            Vec3 radial = e1.scale(Math.cos(a)).add(e2.scale(Math.sin(a)));
            Vec3 next = shoulder.add(radial.scale(radius));
            Vec3 root = base.add(radial.scale(radius * .60));
            Vec3 normal = next.subtract(last).cross(peak.subtract(last)).normalize();
            if (normal.dot(radial) < 0) normal = normal.reverse();
            double sun = normal.dot(LIGHT);
            if (normal.dot(c.camera.subtract(last)) > 0) {
                c.quad(last, next, peak, peak, ice(sun + .15), .96 * opacity);
                c.quad(peak, last, last.lerp(next, .14), peak, 0xf4ffff, opacity);
            }
            var outward = last.lerp(next, .5).subtract(shoulder).normalize();
            if (outward.dot(c.camera.subtract(last)) > 0)
                c.quad(foot, root, next, last, ice(sun - .22), .94 * opacity);
            last = next;
            foot = root;
        }
    }
}

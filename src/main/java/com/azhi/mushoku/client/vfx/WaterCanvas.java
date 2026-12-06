package com.azhi.mushoku.client.vfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

/** Vertices are relative to the level camera. Depth testing is supplied by the render type. */
final class WaterCanvas {
    final VertexConsumer out;
    final Vec3 camera;
    final Vec3 right;
    final Vec3 up;
    static final int WATER = 0x71998f;
    static final int EDGE = 0xb6d8ce;
    static final int WET = 0x345653;

    WaterCanvas(Camera camera, VertexConsumer out) {
        this.out = out;
        this.camera = camera.getPosition();
        right = new Vec3(camera.getLeftVector()).scale(-1);
        up = new Vec3(camera.getUpVector());
    }

    void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha) {
        vertex(a,rgb,alpha); vertex(b,rgb,alpha); vertex(c,rgb,alpha); vertex(d,rgb,alpha);
    }

    void drop(Vec3 p, double radius, int rgb, double alpha) {
        Vec3 x = right.scale(radius), y = up.scale(radius*1.3);
        quad(p.subtract(x),p.subtract(y),p.add(x),p.add(y),rgb,alpha);
    }

    void line(Vec3 a, Vec3 b, double width, int rgb, double alpha) {
        Vec3 side = b.subtract(a).cross(camera.subtract(a)).normalize().scale(width);
        quad(a.subtract(side), b.subtract(side), b.add(side), a.add(side), rgb, alpha);
    }

    private void vertex(Vec3 p, int rgb, double alpha) {
        out.addVertex((float)(p.x-camera.x),(float)(p.y-camera.y),(float)(p.z-camera.z))
                .setColor(rgb>>16,(rgb>>8)&255,rgb&255,(int)(alpha*255));
    }
}

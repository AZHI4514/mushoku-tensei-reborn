package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.vfx.WaterShape;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ImpactPicture {
    final WaterImpact impact;
    final WaterShape shape;
    final BlockState support;
    final AABB bounds;
    final List<Vector> drops = new ArrayList<>();
    double born = Double.NaN;
    boolean attached;
    static final int DROP_TICKS = 10;

    ImpactPicture(ClientLevel level, WaterImpact message) {
        impact = message;
        Vec3 normal = message.face() == null ? message.direction().reverse() :
                Vec3.atLowerCornerOf(message.face().getNormal());
        if (normal.lengthSqr() < 0.5) normal = new Vec3(0,1,0);
        shape = WaterShape.onFace(vector(message.direction()),vector(normal),message.seed());
        support = message.block() == null ? null : level.getBlockState(message.block());
        bounds = surfaceBounds(level);
        attached = bounds != null;
    }

    private AABB surfaceBounds(ClientLevel level) {
        if (support == null) return null;
        var block = impact.block();
        Vec3 inside = impact.point().subtract(vec(shape.normal()).scale(.0001));
        for (AABB box : support.getShape(level,block).toAabbs()) {
            var world = box.move(block);
            Direction face = impact.face();
            double plane = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ?
                    world.max(face.getAxis()) : world.min(face.getAxis());
            if (world.inflate(.005).contains(inside) && Math.abs(plane-impact.point().get(face.getAxis()))<.005)
                return world;
        }
        return null;
    }

    double draw(WaterCanvas canvas, ClientLevel level, double now) {
        if (Double.isNaN(born)) born = now;
        double age = CaptureFrame.sampleAge(impact.id(), Math.max(0,now-born));
        if (attached && (!level.hasChunkAt(impact.block()) || level.getBlockState(impact.block()) != support))
            attached = false;
        if (age >= WaterShape.LIFETIME) { drops.clear(); return age; }
        if (attached) {
            sheet(canvas, age, .78, WaterShape.wetAlpha(age), WaterCanvas.WET, false);
            if (age < 8) sheet(canvas, age, 1, WaterShape.sheetAlpha(age), WaterCanvas.WATER, true);
        }
        if (age < DROP_TICKS) {
            for (Vector velocity : drops) {
                Vec3 offset = vec(WaterShape.droplet(velocity,age));
                canvas.drop(impact.point().add(offset),.023*(1-age/DROP_TICKS)+.009,WaterCanvas.EDGE,.85);
            }
        } else drops.clear();
        return age;
    }

    private void sheet(WaterCanvas canvas,double age,double scale,double alpha,int color,boolean broken) {
        Vec3 lift = vec(shape.normal()).scale(broken ? .004 : .002);
        Vec3 center = clipped(Vec3.ZERO).add(lift);
        for (int i=0; i<24; i++) {
            double a = Math.TAU*i/24, b = Math.TAU*(i+1)/24;
            Vec3 pa = clipped(vec(shape.rim(a,age)).scale(scale)).add(lift);
            Vec3 pb = clipped(vec(shape.rim(b,age)).scale(scale)).add(lift);
            if (broken && i%8==2) {
                pa = center.lerp(pa,.70); pb = center.lerp(pb,.70);
            }
            canvas.quad(center,pa,pb,center,color,alpha);
            if (broken && i%4!=0) canvas.quad(center.lerp(pa,.9),pa,pb,center.lerp(pb,.9),WaterCanvas.EDGE,alpha*.65);
        }
    }

    private Vec3 clipped(Vec3 offset) {
        Vec3 p = impact.point().add(offset);
        Vec3 clipped = new Vec3(Math.clamp(p.x,bounds.minX,bounds.maxX),Math.clamp(p.y,bounds.minY,bounds.maxY),
                Math.clamp(p.z,bounds.minZ,bounds.maxZ));
        var axis = impact.face().getAxis();
        return clipped.with(axis, impact.face().getAxisDirection() == Direction.AxisDirection.POSITIVE ? bounds.max(axis) : bounds.min(axis));
    }

    static Vec3 vec(Vector v) { return new Vec3(v.x(),v.y(),v.z()); }
    static Vector vector(Vec3 v) { return new Vector(v.x,v.y,v.z); }
}

package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.ChantText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Project remote shoulders before the hand pass changes the projection matrix. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ChantOverlay {
    private static final List<Anchor> visible = new ArrayList<>();
    private record Anchor(ChantText text, ChantText.Frame frame, float x, float y, float size, boolean local) {}
    private record Box(float x, float y, float w, float h) {
        boolean overlaps(Box b) { return Math.abs(x-b.x) < w+b.w && Math.abs(y-b.y) < h+b.h; }
    }
    private static int drawn;
    private ChantOverlay() {}
    public static int groups() { return drawn; }

    @SubscribeEvent public static void project(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        visible.clear();
        drawn = 0;
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        var matrix = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        for (var p : mc.level.players()) {
            var text = ChantResources.lookup(ClientChant.spell(p));
            if (text == null) continue;
            var frame = text.sample(ClientChant.progress(p, partial), ClientChant.duration(p));
            if (frame == null) continue;
            if (p == mc.player) {
                visible.addFirst(new Anchor(text, frame, .5f, .4f, 1, true));
                continue;
            }
            if (p.isInvisibleTo(mc.player) || p.distanceToSqr(mc.player) > 48 * 48) continue;
            Vec3 shoulder = p.getPosition(partial).add(0, p.getEyeHeight() * .93, 0);
            Vec3 delta = shoulder.subtract(eye);
            var clip = matrix.transform(new Vector4f((float)delta.x, (float)delta.y, (float)delta.z, 1));
            if (clip.w <= 0 || Math.abs(clip.x) >= clip.w || Math.abs(clip.y) >= clip.w) continue;
            if (mc.level.clip(new ClipContext(eye, shoulder, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS) continue;
            float scale = Math.clamp(1.04f - .013f * clip.w, .62f, 1);
            visible.add(new Anchor(text, frame, .5f + .5f * clip.x / clip.w, .5f - .5f * clip.y / clip.w, scale, false));
        }
    }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (visible.isEmpty() || mc.options.hideGui || mc.player == null) return;
        var g = event.getGuiGraphics();
        var boxes = new ArrayList<Box>();
        for (var a : visible) group(g, mc, a, a.frame.current(), boxes, false);
        for (var a : visible) if (a.frame.fading() != null) group(g, mc, a, a.frame.fading(), boxes, true);
        visible.clear();
    }

    private static void group(GuiGraphics g, Minecraft mc, Anchor a, ChantText.Beat beat, List<Box> boxes, boolean old) {
        var line = a.text.lines().get(beat.index());
        var font = mc.font;
        float w = g.guiWidth(), h = g.guiHeight();
        float t = (float)beat.fraction();
        float drift = (float)CastingPose.smooth(t);
        float stressWidth = font.width(line.stress()) * 1.5f;
        float tailWidth = line.tail().isEmpty() ? 0 : font.width(line.tail()) + 5;
        float width = Math.max(Math.max(font.width(line.lead()) + 8, stressWidth + tailWidth), font.width(line.zh()) * .86f);
        float scale = Math.min(a.size * (.85f + .25f * drift), .31f * w / width);
        float half = width * scale / 2;
        float lag = Math.clamp((mc.player.getYRot() - mc.player.yBob) / 180f, -.03f, .03f);
        float offset = a.local ? Math.max(half + 13, w * (.15f + .08f * t)) : half + (18 + 15*t)*a.size;
        float x = w*a.x + beat.side()*offset + (a.local ? w*lag : 0);
        float y = h*a.y - 8*drift - (a.local ? 0 : 8);
        if (a.local) {
            x = Math.clamp(x, half+4, w-half-4);
            if (Math.abs(x-w/2) < half+12) y = Math.min(y,h/2-30);
        } else if (x-half<2 || x+half>w-2) {
            // The anchor is still visible near the edge. Use the inward side instead of pinning to the screen.
            x = w*a.x - beat.side()*offset;
        }
        if (!a.local) {
            if (Math.abs(x-w/2) < half+8 && Math.abs(y-h/2) < 22) y = h/2-25;
            y = Math.clamp(y, 20, h-60);
        }
        Box box = new Box(x,y,half+3,18*scale);
        for (var other : boxes) {
            if (!box.overlaps(other)) continue;
            if (old) return;
            y = other.y - other.h - box.h - 2;
            if (y < box.h) y = other.y + other.h + box.h + 2;
            box = new Box(x,y,half+3,18*scale);
        }
        boxes.add(box);
        drawn++;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        pose.scale(scale, scale, 1);
        boolean title = line.lead().isEmpty();
        float left = -width/2;
        float base = title ? -9 : -5;
        words(g,font,line.lead(),left-2,-16,1,beat,0,.25,0xffda91);
        words(g,font,line.stress(),left,base,1.5f,beat,title ? 0 : .25,.20,0xffefb0);
        words(g,font,line.tail(),left+stressWidth+5,base+4,1,beat,.45,.25,0xffda91);
        glyph(g,font,line.zh(),-font.width(line.zh())*.43f,base+15,.86f,beat.reveal(title ? 0 : .25,.13),0xeec583);
        pose.popPose();
    }

    private static void words(GuiGraphics g, Font font, String phrase, float x, float y, float size,
                              ChantText.Beat beat, double start, double span, int color) {
        if (phrase.isEmpty()) return;
        String[] words = phrase.split(" ");
        double step = span / words.length;
        for (int i=0; i<words.length; i++) {
            float alpha = beat.reveal(start + step*i, Math.min(step,.09));
            float wave = (float)Math.sin(beat.fraction()*5 + i*1.7);
            glyph(g,font,words[i],x,y+wave,size,alpha,color);
            x += font.width(words[i]+" ") * size;
        }
    }

    private static void glyph(GuiGraphics g, Font font, String text, float x, float y, float scale, float alpha, int rgb) {
        float opacity = alpha * .62f;
        if (opacity < .04f) return; // Vanilla treats very low alpha values as an opaque RGB color.
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x,y+(1-alpha)*3,0);
        pose.scale(scale,scale,1);
        int edge = (int)(opacity*115)<<24 | 0x372443;
        for (int side : new int[]{-1,1}) {
            g.drawString(font,text,side,0,edge,false);
            g.drawString(font,text,0,side,edge,false);
        }
        g.drawString(font,text,0,0,(int)(opacity*255)<<24 | rgb,false);
        pose.popPose();
    }
}

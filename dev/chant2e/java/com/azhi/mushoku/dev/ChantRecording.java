package com.azhi.mushoku.dev;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.vfx.ChantParticles;
import com.azhi.mushoku.magic.runtime.ChantPackets;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.lwjgl.opengl.GL11;

/** Local acceptance only. Capture every presented game frame and index by simulation time. */
@EventBusSubscriber(modid=Mushoku.MOD_ID, value=Dist.CLIENT)
public final class ChantRecording {
    static final Path OUT=Path.of(System.getProperty("mushoku.storm2c.out"));
    static PrintWriter index;
    static Process movie;
    static long last;
    static int count;
    static ByteBuffer frame;
    static String name;
    @SubscribeEvent public static void packet(ChantPackets.StateReceived e) {
        if(index!=null) index.println("packet " + count + " " + e.state);
    }
    @SubscribeEvent public static void record(RenderFrameEvent.Post event) throws IOException {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) return;
        long now=System.nanoTime();
        if(movie==null){
            name=mc.getUser().getName();
            int w=mc.getWindow().getWidth(), h=mc.getWindow().getHeight();
            frame=ByteBuffer.allocate(w*h*4).order(ByteOrder.LITTLE_ENDIAN);
            index=new PrintWriter(Files.newBufferedWriter(OUT.resolve(name+".txt")),true);
            index.println(w+"x"+h+" "+GL11.glGetString(GL11.GL_RENDERER)+" skin="+mc.player.getSkin().model()+" arm="+mc.player.getMainArm()+" fov="+mc.options.fov().get()+" bob="+mc.options.bobView().get()+" gui="+mc.options.guiScale().get());
            movie=new ProcessBuilder(System.getProperty("chant.ffmpeg"),"-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgba","-s",w+"x"+h,"-r","60","-i","-","-vcodec","libx264","-preset","ultrafast","-crf","16","-pix_fmt","yuv420p",OUT.resolve(name+".mp4").toString()).redirectError(OUT.resolve(name+"-video.log").toFile()).start();
            Runtime.getRuntime().addShutdownHook(new Thread(()->{try {movie.getOutputStream().close();movie.waitFor();index.close();}catch(Exception ignored){}}));
            mc.options.enableVsync().set(false);
            String take = OUT.getFileName().toString().split("_", 2)[0];
            int fps = take.startsWith("fps") ? Integer.parseInt(take.substring(3)) : 60;
            mc.options.framerateLimit().set(fps);
            mc.getWindow().setFramerateLimit(fps);
            last=now;
        }
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var s=new StringBuilder().append(count++).append(' ').append((now-last)/1e6).append(' ').append(mc.level.getGameTime()+(double)partial);
        last=now;
        for(var p:mc.level.players()) s.append(' ').append(p.getScoreboardName()).append('=').append(ClientChant.progress(p,partial)*ClientChant.duration(p)).append('/').append(ClientChant.weight(p,partial));
        s.append(" view=").append(mc.options.getCameraType()).append(" pos=").append(mc.player.position());
        s.append(" added=").append(ChantParticles.added).append(" live=").append(ChantParticles.live);
        index.println(s.append(" groups=").append(com.azhi.mushoku.client.ChantOverlay.groups()));
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            frame.asIntBuffer().put(image.getPixelsRGBA());
            movie.getOutputStream().write(frame.array());
        }
    }
}

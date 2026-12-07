package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.runtime.vfx.VfxCapture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid=Mushoku.MOD_ID,value=Dist.CLIENT)
public final class CaptureFrame {
    private static VfxCapture.Ticket ticket;
    private static int peak, stock, surfaces, requests, cut, age;
    private static boolean tracking, ready;
    private static long nanos;
    private CaptureFrame() {}

    @SubscribeEvent public static void request(VfxCapture.Requested e) {
        clear();
        ticket=e.ticket;
        if (ticket.scene().storm()) {
            // Storm scenes need no impact: the client storm's own clock decides when the frame is due.
            tracking=true;
            ClientStorm.resetMetrics();
        }
    }
    static void clear() {
        ticket=null; tracking=ready=false; peak=stock=surfaces=requests=cut=age=0; nanos=0;
    }
    static void impact(UUID id) {
        if (ticket!=null && ticket.id().equals(id)) tracking=true;
    }
    static boolean awaiting(UUID id) {
        return tracking && ticket.id().equals(id) && age < ticket.age();
    }
    static double sampleAge(UUID id, double elapsed) {
        if (!tracking || !ticket.id().equals(id)) return elapsed;
        // Advance at most one effect tick per presented frame, including on slow clients.
        return Math.min(age+1, Math.floor(elapsed));
    }
    static void rendered(UUID id,double elapsed) {
        if (tracking && ticket.id().equals(id)) {
            age=(int)Math.floor(elapsed);
            ready=age>=ticket.age();
        }
    }
    static void measure(int added,int requested,int clipped,int live,int mesh,long elapsed) {
        if (!tracking) return;
        peak=Math.max(peak,added); stock=Math.max(stock,live); surfaces=Math.max(surfaces,mesh);
        requests+=requested; cut+=clipped; nanos+=elapsed;
    }

    @SubscribeEvent public static void afterFrame(RenderFrameEvent.Post e) {
        if (ticket!=null && tracking && ticket.scene().storm()) {
            double stormAge=ClientStorm.age(ticket.id(),0);
            if (stormAge<0) return;
            age=(int)Math.floor(stormAge);
            ready=age>=ticket.age();
        }
        if (!ready) return;
        var mc=Minecraft.getInstance();
        String result;
        if (age!=ticket.age()) result="missed requested="+ticket.age()+" actual="+age;
        else {
            var name=ticket.scene().label()+"-"+ticket.id()+"-"+mc.player.getUUID()+"-I"+age+".png";
            Path dir=Path.of(System.getProperty("mushoku.vfx.captureDir","../capture")).toAbsolutePath().normalize();
            try (var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Files.createDirectories(dir);
                image.writeToFile(dir.resolve(name).toFile());
                result="scene="+ticket.scene().label()+" seed="+VfxCapture.SEED+" requestedAge="+ticket.age()
                        +" actualAge="+age+" window=I0..I"+age+" framePeak="+peak+" livePeak="+stock
                        +" requests="+requests+" clipped="+cut+" surfacePeak="+surfaces
                        +" sampleMs="+nanos/1e6+(ticket.scene().storm() ? " "+ClientStorm.metrics() : "")+" png="+dir.resolve(name);
            } catch (IOException ex) { result="capture failed: "+ex.getMessage(); }
        }
        com.mojang.logging.LogUtils.getLogger().info("VFX capture {}", result);
        PacketDistributor.sendToServer(new VfxCapture.Sample(ticket.id(),result));
        clear();
    }
}

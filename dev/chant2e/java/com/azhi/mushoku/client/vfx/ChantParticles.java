package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Sample before ClientWater draws and clears the shared frame budget. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ChantParticles {
    public static int added, live;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void sample(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        added = ClientWater.addedThisFrame();
        live = ClientWater.live();
    }
}

package com.azhi.mushoku.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import com.azhi.mushoku.magic.core.vfx.ParticleBudget;

public final class VfxPreferences {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue PARTICLES_PER_FRAME;
    static {
        var config = new ModConfigSpec.Builder();
        config.comment("Allow effects with flashing light. Water ball has no flashing component.")
                .define("allowFlashing", false);
        PARTICLES_PER_FRAME = config.comment("Water VFX droplets accepted between rendered frames.")
                .defineInRange("newParticlesPerFrame", ParticleBudget.FRAME_LIMIT, 0, ParticleBudget.FRAME_LIMIT);
        SPEC = config.build();
    }
    private VfxPreferences() {}
}

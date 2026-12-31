package com.azhi.mushoku.magic.runtime;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.shapes.EntityCollisionContext;

/** Preserve vanilla entity-dependent block shapes. Only the injected seal shell
 * distinguishes sight (both kinds transparent) from a spell (shield transparent). */
public final class BarrierRay extends EntityCollisionContext {
    private final boolean sight;

    @SuppressWarnings("deprecation")
    private BarrierRay(Entity entity, boolean sight) {
        super(entity);
        this.sight = sight;
    }

    public static BarrierRay sight(Entity observer) { return new BarrierRay(observer, true); }
    static BarrierRay spell(Entity caster) { return new BarrierRay(caster, false); }
    boolean sight() { return sight; }
}

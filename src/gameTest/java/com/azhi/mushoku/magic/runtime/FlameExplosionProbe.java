package com.azhi.mushoku.magic.runtime;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Observe only the synchronous launch/tick window, including blasts with a missing owner. */
final class FlameExplosionProbe implements AutoCloseable {
    private final GameTestHelper test;
    private final List<Explosion> blasts = new ArrayList<>();
    private final Consumer<ExplosionEvent.Detonate> listener = event -> blasts.add(event.getExplosion());

    FlameExplosionProbe(GameTestHelper test) {
        this.test = test;
        NeoForge.EVENT_BUS.addListener(listener);
    }

    void expectNone(String phase) {
        test.assertTrue(blasts.isEmpty(), "Unexpected explosion during " + phase);
    }

    void expectOne(Projectile shot, Vec3 point, float power) {
        String name = shot.getClass().getSimpleName();
        test.assertTrue(blasts.size() == 1, name + " expected one explosion, got " + blasts.size());
        var blast = blasts.getFirst();
        test.assertTrue(blast.getDirectSourceEntity() == shot && blast.getIndirectSourceEntity() == shot.getOwner(),
                name + " lost projectile or caster attribution");
        test.assertTrue(blast.interactsWithBlocks() && blast.radius() == power && blast.center().closerThan(point, 1e-5),
                name + " expected block explosion power " + power + " at " + point
                        + ", got " + blast.radius() + " at " + blast.center());
    }

    @Override public void close() {
        NeoForge.EVENT_BUS.unregister(listener);
    }
}

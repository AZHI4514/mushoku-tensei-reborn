package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.runtime.PlayerChants.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SpellCooldownGameTests {
    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SpellBar"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 3, 7))));
        var catalog = SpellData.catalog();
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(catalog.find(Spell.DEEP_MIST), catalog)
                .grant(catalog.find(Spell.WATER), catalog).withMastery(Spell.School.WATER, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.WATER), true);
        return p;
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) tick(new PlayerTickEvent.Post(p));
    }

    @GameTest(template = "gametest_fortress", batch = "spell_bar")
    public static void switchingSpellsDoesNotShareOrResetCooldown(GameTestHelper h) {
        var p = caster(h);
        var mist = ResourceLocation.parse(Spell.DEEP_MIST);
        start(p);
        advance(p, 6);
        h.assertTrue(!active(p) && p.getData(PlayerMana.MANA) == 80, "Silent mist did not finish");
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.WATER.equals(PlayerSpells.current(p).selected()), "V did not select water ball");
        start(p);
        h.assertTrue(active(p), "Mist cooldown blocked immediate water ball");
        advance(p, 5);
        h.assertTrue(!active(p) && p.getData(PlayerMana.MANA) == 79, "Second spell did not settle");
        var other = caster(h);
        start(other);
        h.assertTrue(active(other), "Cooldown leaked to another player");
        interrupt(other, false);

        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.DEEP_MIST.equals(PlayerSpells.current(p).selected()), "V did not wrap");
        PlayerSpells.editBar(p, mist, false);
        PlayerSpells.editBar(p, mist, true);
        h.assertTrue(PlayerSpells.current(p).bar().equals(List.of(Spell.WATER, Spell.DEEP_MIST)), "Bad reinsertion");
        start(p);
        h.assertTrue(!active(p), "Water ball cooldown lost when mist moved");
        PlayerSpells.select(p, Optional.empty());
        start(p);
        h.assertTrue(!active(p), "Reinserting mist reset its cooldown");

        h.runAfterDelay(10, () -> {
            start(p);
            h.assertTrue(!active(p), "Longer mist cooldown overwritten by water ball");
            PlayerSpells.select(p, Optional.empty());
            start(p);
            h.assertTrue(active(p), "Water ball must recover first at 10 ticks");
            interrupt(p, false);
            PlayerSpells.select(p, Optional.empty());
        });
        h.runAfterDelay(20, () -> {
            start(p);
            h.assertTrue(active(p), "Mist did not recover at 20 ticks");
            interrupt(p, false);
            h.succeed();
        });
    }
}

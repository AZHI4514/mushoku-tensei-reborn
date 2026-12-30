package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class HealingOutcomeGameTests {
    @GameTest(template = "gametest_fortress")
    public static void cancelledHealingDoesNotSpendOrLock(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Support"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 3, 4))));
        p.setYRot(0);
        p.setXRot(0);
        p.setHealth(11);
        var target = h.makeMockPlayer(GameType.SURVIVAL);
        target.setPos(p.position().add(0, 0, 3));
        target.setHealth(8);
        h.assertTrue(h.getLevel().addFreshEntity(target), "Missing player target");
        SpellCommands.grant(p, SpellData.catalog().find(Spell.HEALING));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.HEALING), true);
        var ready = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD);
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.HEALING, ready));
        boolean[] seen = {false};
        Consumer<LivingHealEvent> deny = event -> {
            if (event.getEntity() == target) {
                seen[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            PlayerChants.start(p, SpellMode.OTHER);
            for (int i = 0; i < 5; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
        }
        h.assertTrue(seen[0] && target.getHealth() == 8 && !PlayerChants.active(p), "Missing native heal veto");
        h.assertTrue(p.getData(PlayerMana.MANA) == 10 && PlayerSpells.current(p).mastery(Spell.School.HEALING).equals(ready),
                "Denied heal spent mana or awarded practice");
        PlayerChants.start(p, SpellMode.OTHER);
        for (int i = 0; i < 4; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(PlayerChants.active(p) && target.getHealth() == 8, "Unexpected cooldown or early release");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(target.getHealth() == 14 && p.getHealth() == 11 && p.getData(PlayerMana.MANA) == 6
                && PlayerSpells.current(p).mastery(Spell.School.HEALING).silent() == THRESHOLD + 1,
                "Expected one silent player heal on tick five");
        PlayerChants.start(p, SpellMode.SELF);
        h.assertTrue(!PlayerChants.active(p), "Changing mode bypassed cooldown");
        target.discard();
        h.succeed();
    }
}

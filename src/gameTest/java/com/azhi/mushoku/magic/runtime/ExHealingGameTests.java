package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.core.SpellMode.*;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.BASE;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class ExHealingGameTests {
    private static ServerPlayer healer(GameTestHelper h) {
        var p = HealingTestSupport.caster(h, Spell.EX_HEALING);
        PlayerMana.setCap(p, 40);
        PlayerMana.fill(p);
        return p;
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static void full(ServerPlayer p, SpellMode mode) {
        PlayerChants.start(p, mode);
        advance(p, 160);
    }

    private static void balance(GameTestHelper h, ServerPlayer p, int mana, long practice) {
        h.assertTrue(p.getData(PlayerMana.MANA) == mana && PlayerSpells.current(p).practice(Spell.School.HEALING) == practice,
                "Wrong healing payment or shared practice: " + p.getData(PlayerMana.MANA) + ", "
                        + PlayerSpells.current(p).practice(Spell.School.HEALING));
    }

    @GameTest(template = "gametest_fortress")
    public static void selfFillsLiveFractionalCapAndBeginnerStillHealsSix(GameTestHelper h) {
        var p = healer(h);
        full(p, SELF);
        p.setHealth(8.1f);
        full(p, FIREWORKS);
        full(p, OTHER);
        PlayerChants.start(p, SELF);
        advance(p, 90);
        PlayerChants.interrupt(p);
        balance(h, p, 40, 0);
        PlayerMana.set(p, 11);
        PlayerChants.start(p, SELF);
        h.assertTrue(!PlayerChants.active(p), "Started below twelve mana");
        PlayerMana.fill(p);
        PlayerChants.start(p, SELF);
        advance(p, 159);
        h.assertTrue(PlayerChants.active(p) && p.getHealth() == 8.1f, "Self healed early or failed to start");
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(47.3);
        advance(p, 1);
        h.assertTrue(p.getHealth() == 47.3f, "Ex Healing did not fill live cap: " + p.getHealth());
        balance(h, p, 28, 1);
        p.setHealth(1);
        PlayerChants.start(p, OTHER);
        h.assertTrue(!PlayerChants.active(p), "Changing target mode bypassed Ex Healing cooldown");
        SpellCommands.grant(p, SpellData.catalog().find(Spell.HEALING));
        var beginner = ResourceLocation.parse(Spell.HEALING);
        PlayerSpells.editBar(p, beginner, true);
        PlayerSpells.select(p, Optional.of(beginner));
        HealingTestSupport.cast(p, SELF);
        h.assertTrue(p.getHealth() == 7, "Ex Healing leaked into the beginner cast or blocked it");
        balance(h, p, 24, 2);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void otherPlayerSilentVetoAndRetry(GameTestHelper h) {
        var p = healer(h);
        p.setHealth(3);
        var ready = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD);
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.HEALING, ready));
        var target = h.makeMockPlayer(GameType.SURVIVAL);
        target.setPos(p.position().add(0, 0, 3));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(64);
        target.setHealth(1);
        h.assertTrue(h.getLevel().addFreshEntity(target), "Missing player target");
        int[] calls = {0};
        Consumer<LivingHealEvent> veto = e -> {
            if (e.getEntity() == target) {
                calls[0]++;
                e.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try {
            PlayerChants.start(p, OTHER);
            advance(p, 6);
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }
        h.assertTrue(calls[0] == 1 && target.getHealth() == 1, "Ex Healing bypassed the healing veto");
        balance(h, p, 40, ready.total());
        PlayerChants.start(p, OTHER);
        advance(p, 5);
        h.assertTrue(PlayerChants.active(p) && target.getHealth() == 1, "Veto locked retry or silent cast healed early");
        advance(p, 1);
        h.assertTrue(target.getHealth() == 64 && p.getHealth() == 3, "Other player must fill to 64 without healing caster");
        h.assertTrue(PlayerSpells.current(p).mastery(Spell.School.HEALING).silent() == THRESHOLD + 1, "Wrong silent practice");
        balance(h, p, 28, ready.total() + 1);
        target.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void hostileAtFiveAndWall(GameTestHelper h) {
        var p = healer(h);
        var mob = h.spawn(EntityType.ZOMBIE, BASE);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(1);
        var eye = p.getEyePosition();
        mob.setPos(eye.x, p.getY(), eye.z + 5.001 + mob.getBbWidth() / 2);
        full(p, OTHER);
        mob.setPos(eye.x, p.getY(), eye.z + 5 + mob.getBbWidth() / 2);
        h.setBlock(BASE.above(), Blocks.GLASS);
        full(p, OTHER);
        balance(h, p, 40, 0);
        h.assertTrue(mob.getHealth() == 1, "Healed beyond five blocks or through glass");
        h.setBlock(BASE.above(), Blocks.AIR);
        full(p, OTHER);
        h.assertTrue(mob.getHealth() == 100, "Hostile at exactly five blocks did not fill");
        balance(h, p, 28, 1);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void nearestAnimalFullThenQuarterPointShortened(GameTestHelper h) {
        var p = healer(h);
        var ready = new ChantMastery(THRESHOLD, THRESHOLD, 0);
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.HEALING, ready));
        var near = h.spawn(EntityType.PIG, BASE.above());
        var far = h.spawn(EntityType.ZOMBIE, BASE.south());
        far.setHealth(1);
        PlayerChants.start(p, OTHER);
        advance(p, 60);
        balance(h, p, 40, ready.total());
        near.setHealth(near.getMaxHealth() - .25f);
        PlayerChants.start(p, OTHER);
        advance(p, 59);
        h.assertTrue(PlayerChants.active(p) && near.getHealth() == 9.75f, "Full target locked retry or shortened cast healed early");
        advance(p, 1);
        h.assertTrue(near.getHealth() == 10 && far.getHealth() == 1, "Must only fill the nearest animal");
        h.assertTrue(PlayerSpells.current(p).mastery(Spell.School.HEALING).shortened() == THRESHOLD + 1, "Wrong shortened practice");
        balance(h, p, 28, ready.total() + 1);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void treeSharesOriginalSnapshotAndProtection(GameTestHelper h) {
        var p = healer(h);
        var states = HealingTestSupport.grow(h, true);
        var root = h.absolutePos(BASE);
        var level = h.getLevel();
        var leaf = states.keySet().stream().filter(pos -> states.get(pos).is(BlockTags.LEAVES)).findFirst().orElseThrow();
        h.assertTrue(level.removeBlock(leaf, false) && states.equals(TreeHistory.get(level, root)), "Leaf loss not recorded");
        level.setBlockAndUpdate(leaf, Blocks.STONE.defaultBlockState());
        full(p, TREE);
        balance(h, p, 40, 0);
        h.assertTrue(level.getBlockState(leaf).is(Blocks.STONE) && states.equals(TreeHistory.get(level, root)),
                "Occupied gap was replaced or consumed the shared snapshot");
        level.removeBlock(leaf, false);
        full(p, TREE);
        for (var block : states.entrySet())
            h.assertTrue(level.getBlockState(block.getKey()) == block.getValue(), "Tree mismatch at " + block.getKey());
        h.assertTrue(TreeHistory.get(level, root) == null, "Repaired tree history not cleared");
        balance(h, p, 28, 1);
        h.succeed();
    }
}

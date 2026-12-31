package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.IceBlade;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

/** Server-side lifecycle coverage for the inventory-free Ice Blade. */
@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class IceBladeGameTests {
    private static final ChantMastery SILENT = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD);
    private static final BlockPos START = new BlockPos(7, 4, 7);

    private IceBladeGameTests() {}

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "IceBlade"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(START)));
        var catalog = SpellData.catalog();
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(catalog.find(Spell.ICE_BLADE), catalog)
                .withMastery(Spell.School.WATER, SILENT));
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.ICE_BLADE)));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 3));
        return p;
    }

    private static Villager target(GameTestHelper h, int offset) {
        var mob = h.spawn(EntityType.VILLAGER, START.east(offset));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        return mob;
    }

    private static void swing(ServerPlayer player, Villager target) {
        IceBladeCast.attack(new AttackEntityEvent(player, target));
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    @GameTest(template = "gametest_empty", batch = "ice_blade")
    public static void chantModesAndVanillaWeaponAttack(GameTestHelper h) {
        for (int duration : new int[]{100, 40, 5}) {
            var p = caster(h);
            var mastery = switch (duration) {
                case 100 -> ChantMastery.EMPTY;
                case 40 -> new ChantMastery(THRESHOLD, THRESHOLD, 0);
                default -> SILENT;
            };
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER, mastery));
            var sword = new ItemStack(Items.IRON_SWORD);
            p.setItemInHand(InteractionHand.MAIN_HAND, sword);
            PlayerMana.set(p, 10);
            PlayerChants.start(p);
            advance(p, duration - 1);
            h.assertTrue(PlayerChants.active(p) && !IceBladeCast.active(p), "Early blade at " + duration);
            PlayerChants.interrupt(p, false);
            h.assertTrue(!IceBladeCast.active(p) && p.getData(PlayerMana.MANA) == 10,
                    "Interrupted growth created a blade or spent mana");
            PlayerChants.start(p);
            advance(p, duration);
            h.assertTrue(IceBladeCast.active(p) && p.getData(PlayerMana.MANA) == 6, "Wrong cast at " + duration);

            var mob = target(h, 2);
            p.attack(mob);
            mob.invulnerableTime = 0;
            p.attack(mob);
            h.assertTrue(mob.getHealth() == 14 && p.getMainHandItem() == sword && sword.getDamageValue() == 0,
                    "Iron sword stacked damage, wore down or vanished");
            int cooldown = duration == 100 ? 0 : duration == 40 ? 4 : 10;
            Runnable recast = () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Cooldown exceeded " + cooldown);
                advance(p, duration);
                mob.invulnerableTime = 0;
                p.attack(mob);
                h.assertTrue(mob.getHealth() == 8 && p.getData(PlayerMana.MANA) == 2,
                        "Recast did not create a fresh target set");
                IceBladeCast.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            };
            if (cooldown == 0) recast.run();
            else {
                h.runAfterDelay(cooldown - 1, () -> {
                    PlayerChants.start(p);
                    h.assertTrue(!PlayerChants.active(p), "Cooldown shorter than " + cooldown);
                });
                h.runAfterDelay(cooldown, recast);
            }
        }
        h.runAfterDelay(11, h::succeed);
    }

    @GameTest(template = "gametest_empty", batch = "ice_blade")
    public static void virtualBladeHitsEachTargetOnceAndPreservesStack(GameTestHelper h) {
        var p = caster(h);
        var original = p.getMainHandItem();
        var first = target(h, 2);
        var second = target(h, 3);
        h.assertTrue(IceBladeCast.activate(p), "Ice Blade did not activate");
        swing(p, first);
        h.assertTrue(first.getHealth() == first.getMaxHealth() - IceBlade.DAMAGE,
                "First target did not take six damage");
        first.invulnerableTime = 0;
        swing(p, first);
        h.assertTrue(first.getHealth() == first.getMaxHealth() - IceBlade.DAMAGE,
                "A single blade damaged the same target twice");
        swing(p, second);
        h.assertTrue(second.getHealth() == second.getMaxHealth() - IceBlade.DAMAGE,
                "The blade could not damage a second target");
        h.assertTrue(p.getMainHandItem() == original && p.getMainHandItem().is(Items.DIAMOND)
                && p.getMainHandItem().getCount() == 3, "Virtual blade changed the held stack");
        IceBladeCast.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
        h.assertTrue(!IceBladeCast.active(p), "Logout left a virtual blade active");
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "ice_blade")
    public static void slotReplacementAndDropSheathBlade(GameTestHelper h) {
        var p = caster(h);
        var original = p.getMainHandItem();
        h.assertTrue(IceBladeCast.activate(p), "Replacement setup failed");
        p.getInventory().setItem(p.getInventory().selected, new ItemStack(Items.IRON_SWORD));
        IceBladeCast.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(!IceBladeCast.active(p) && p.getMainHandItem().is(Items.IRON_SWORD),
                "Same-slot replacement did not sheath or was overwritten");

        p.getInventory().setItem(p.getInventory().selected, original);
        h.assertTrue(IceBladeCast.activate(p), "Single-item drop setup failed");
        original.shrink(1);
        IceBladeCast.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(!IceBladeCast.active(p) && p.getMainHandItem().is(Items.DIAMOND)
                && p.getMainHandItem() == original && original.getCount() == 2,
                "Dropping one item from the held stack left a blade active");

        original.grow(1);
        h.assertTrue(!IceBladeCast.active(p), "Restoring the count revived a discarded blade");
        h.assertTrue(IceBladeCast.activate(p), "Drop setup failed");
        p.getInventory().setItem(p.getInventory().selected, ItemStack.EMPTY);
        IceBladeCast.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(!IceBladeCast.active(p) && p.getMainHandItem().isEmpty(),
                "Dropping the held item left a blade or restored an item");
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "ice_blade")
    public static void deathLogoutDimensionAndRelogClearBlade(GameTestHelper h) {
        var p = caster(h);
        h.assertTrue(IceBladeCast.activate(p), "Death setup failed");
        IceBladeCast.death(new LivingDeathEvent(p, p.damageSources().generic()));
        h.assertTrue(!IceBladeCast.active(p), "Death left a virtual blade active");

        var logout = caster(h);
        h.assertTrue(IceBladeCast.activate(logout), "Logout setup failed");
        IceBladeCast.logout(new PlayerEvent.PlayerLoggedOutEvent(logout));
        h.assertTrue(!IceBladeCast.active(logout), "Logout did not clear the blade");
        var rejoined = new FakePlayer(h.getLevel(),
                new GameProfile(logout.getUUID(), "Rejoined"));
        h.assertTrue(!IceBladeCast.active(rejoined), "A rejoined player inherited a virtual blade");

        var moved = caster(h);
        h.assertTrue(IceBladeCast.activate(moved), "Dimension setup failed");
        IceBladeCast.dimensionChanged(new PlayerEvent.PlayerChangedDimensionEvent(
                moved, Level.OVERWORLD, Level.NETHER));
        h.assertTrue(!IceBladeCast.active(moved), "Dimension change left a virtual blade active");
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "ice_blade",
            timeoutTicks = IceBlade.DURATION_TICKS + 10)
    public static void bladeExpiresAtTwelveSeconds(GameTestHelper h) {
        var p = caster(h);
        h.assertTrue(IceBladeCast.activate(p), "Expiry setup failed");
        h.runAfterDelay(IceBlade.DURATION_TICKS - 1, () -> {
            IceBladeCast.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(IceBladeCast.active(p), "Blade expired before twelve seconds");
        });
        h.runAfterDelay(IceBlade.DURATION_TICKS, () -> {
            IceBladeCast.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(!IceBladeCast.active(p), "Blade outlived twelve seconds");
            h.assertTrue(p.getMainHandItem().is(Items.DIAMOND) && p.getMainHandItem().getCount() == 3,
                    "Expiry changed the held stack");
            h.succeed();
        });
    }
}

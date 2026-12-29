package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ExFlameGameTests {
    private static final BlockPos CENTRE = new BlockPos(7, 4, 7);
    private static final ResourceLocation ID = ResourceLocation.parse(Spell.EX_FLAME);

    private static ServerPlayer caster(GameTestHelper h, BlockPos at) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "FlameCaster"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(at)));
        player.setYRot(0);
        player.setXRot(0);
        return player;
    }

    private static List<ExFlameEntity> balls(ServerPlayer player) {
        return player.level().getEntitiesOfClass(ExFlameEntity.class, player.getBoundingBox().inflate(50),
                b -> b.getOwner() == player);
    }

    private static void chant(ServerPlayer player, int ticks) {
        PlayerChants.start(player);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    @GameTest(template = "gametest_fortress")
    public static void exFlameBookBarCancelCostAndCooldown(GameTestHelper h) {
        var p = caster(h, CENTRE.north(4));
        var hand = InteractionHand.MAIN_HAND;
        p.setItemInHand(hand, ModItems.FIRE_BOOK.toStack());
        PlayerSpells.learnFromBook(p, hand, ResourceLocation.parse(Spell.BURNING_PLACE));
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE, new ChantMastery(19, 0, 0)));
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, ID) == SpellUiPackets.Outcome.INSUFFICIENT, "Unlocked before 20");
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE, new ChantMastery(20, 0, 0)));
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, ID) == SpellUiPackets.Outcome.LEARNED, "Missing fire chapter");
        PlayerSpells.editBar(p, ID, true);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.EX_FLAME.equals(PlayerSpells.current(p).selected()), "V missed Ex-Flame");
        chant(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(balls(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 20, "Cancelled spell settled");
        chant(p, 160);
        h.assertTrue(balls(p).size() == 1 && p.getData(PlayerMana.MANA) == 75
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 21, "Full release did not settle once");
        var ball = balls(p).getFirst();
        h.assertTrue(ball.getBbWidth() == 2 && ball.getBbHeight() == 2 && ball.impactTime() < 0, "Not a flying 2m globe");
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                .withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, 0, 0)));
        h.runAfterDelay(9, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Shortened 10-tick cooldown");
        });
        h.runAfterDelay(10, () -> {
            chant(p, 60);
            PlayerChants.interrupt(p);
            h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 50 &&
                    PlayerSpells.current(p).mastery(Spell.School.FIRE).shortened() == 1,
                    "60-tick window did not release after cooldown");
            balls(p).forEach(ExFlameEntity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void exFlameSingleHitSplashCoverAndImmunity(GameTestHelper h) {
        var p = caster(h, CENTRE.north(5));
        var direct = h.spawn(EntityType.VILLAGER, CENTRE);
        var splash = h.spawn(EntityType.VILLAGER, CENTRE.east(5));
        var far = h.spawn(EntityType.VILLAGER, CENTRE.east(7));
        var shielded = h.spawn(EntityType.VILLAGER, CENTRE.west(4));
        var resistant = h.spawn(EntityType.VILLAGER, CENTRE.south(3));
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        for (int y = 0; y < 3; y++) h.setBlock(CENTRE.west(2).above(y), Blocks.GLASS);
        ExFlameEntity ball;
        try (var probe = new FlameExplosionProbe(h)) {
            h.assertTrue(ExFlameEntity.launch(p), "No projectile");
            ball = balls(p).getFirst();
            for (int i = 0; i < 5; i++) ball.tick();
            probe.expectOne(ball, ball.getBoundingBox().getCenter(), 2);
        }
        h.assertTrue(ball.impactTime() >= 0 && ball.getDeltaMovement().lengthSqr() == 0, "No contact");
        for (var target : List.of(direct, splash)) {
            h.assertTrue(target.getHealth() == target.getMaxHealth() - 16 && target.getRemainingFireTicks() == 120,
                    "Expected one 16-damage hit and six seconds of fire, got " + target.getHealth()
                            + " health and " + target.getRemainingFireTicks() + " ticks at " + target.position());
            target.invulnerableTime = 0;
            target.clearFire();
        }
        ball.tick();
        h.assertTrue(!direct.isOnFire() && !splash.isOnFire() && direct.isAlive() && splash.isAlive(), "Plume dealt another hit");
        for (var target : List.of(p, far, shielded, resistant))
            h.assertTrue(!target.isOnFire() && target.getHealth() == target.getMaxHealth(), "Splash leaked to " + target);
        h.assertTrue(resistant.getDeltaMovement().equals(Vec3.ZERO), "Blast pushed an immune bystander");
        ball.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void exFlameSphereClipsPaneAndWaterQuenches(GameTestHelper h) {
        var p = caster(h, CENTRE.north(4));
        // The centre ray misses the pane. The edge of the two-metre projectile touches it.
        var pane = CENTRE.east().above();
        h.setBlock(pane, Blocks.GLASS_PANE);
        ExFlameEntity.launch(p);
        var ball = balls(p).getFirst();
        for (int i = 0; i < 4; i++) ball.tick();
        h.assertTrue(ball.impactTime() >= 0 && h.getBlockState(pane).isAir(), "Impact failed to shatter the pane");
        ball.discard();
        h.setBlock(CENTRE.north(2).above(), Blocks.WATER);
        var pig = h.spawn(EntityType.PIG, CENTRE);
        try (var probe = new FlameExplosionProbe(h)) {
            ExFlameEntity.launch(p);
            for (var wet : balls(p)) wet.tick();
            probe.expectNone("water quench");
        }
        h.assertTrue(balls(p).isEmpty() && pig.getHealth() == pig.getMaxHealth() && !pig.isOnFire()
                && h.getBlockState(CENTRE.north(2).above()).is(Blocks.WATER), "Water failed to quench the projectile");
        h.succeed();
    }

    private static void floor(GameTestHelper h) {
        for (var pos : BlockPos.betweenClosed(CENTRE.offset(-6, -1, -6), CENTRE.offset(6, -1, 6)))
            h.setBlock(pos.immutable(), Blocks.OBSIDIAN);
    }

    private static int fires(GameTestHelper h) {
        int count = 0;
        for (var pos : BlockPos.betweenClosed(CENTRE.offset(-6, 0, -6), CENTRE.offset(6, 0, 6)))
            if (h.getBlockState(pos).is(Blocks.FIRE)) count++;
        return count;
    }

    @GameTest(template = "gametest_fortress")
    public static void exFlameIgnitesWideAreaAfterBlast(GameTestHelper h) {
        floor(h);
        var p = caster(h, CENTRE);
        p.setXRot(90);
        h.setBlock(CENTRE.east(2), Blocks.OBSIDIAN);
        h.setBlock(CENTRE.north(3), Blocks.WATER);
        var fire = h.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean saved = fire.get();
        try {
            fire.set(true, null);
            ExFlameEntity.launch(p);
            int lit = fires(h);
            h.assertTrue(lit >= 65 && h.getBlockState(CENTRE.west(5)).is(Blocks.FIRE)
                    && h.getBlockState(CENTRE.south(5)).is(Blocks.FIRE), "Missing broad vanilla fire, lit=" + lit);
            h.assertTrue(h.getBlockState(CENTRE.east(2)).is(Blocks.OBSIDIAN) && h.getBlockState(CENTRE.east(3)).isAir()
                    && h.getBlockState(CENTRE.north(3)).is(Blocks.WATER) && h.getBlockState(CENTRE.south(6).west(2)).isAir(),
                    "Fire went through cover, overwrote water or exceeded radius");
            h.assertTrue(h.getBlockState(CENTRE).isAir() && !p.isOnFire(), "Caster ignited");
            for (var pos : BlockPos.betweenClosed(CENTRE.offset(-6, -1, -6), CENTRE.offset(6, -1, 6)))
                h.assertTrue(h.getBlockState(pos).is(Blocks.OBSIDIAN), "Blasted through obsidian at " + pos);
        } finally {
            fire.set(saved, null);
            balls(p).forEach(ExFlameEntity::discard);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void exFlameRespectsRuleAndPlaceVeto(GameTestHelper h) {
        floor(h);
        var p = caster(h, CENTRE);
        p.setXRot(90);
        var fire = h.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean saved = fire.get();
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> veto = event -> {
            if (event.getEntity() == p) {
                seen[0] = true;
                event.setCanceled(true);
            }
        };
        try {
            fire.set(false, null);
            h.setBlock(CENTRE.below(), Blocks.DIRT);
            ExFlameEntity.launch(p);
            h.assertTrue(h.getBlockState(CENTRE.below()).isAir(), "doFireTick off suppressed the blast");
            h.assertTrue(fires(h) == 0, "Placed permanent fire with doFireTick off");
            h.setBlock(CENTRE.below(), Blocks.OBSIDIAN);
            fire.set(true, null);
            NeoForge.EVENT_BUS.addListener(veto);
            try { ExFlameEntity.launch(p); } finally { NeoForge.EVENT_BUS.unregister(veto); }
            h.assertTrue(seen[0] && fires(h) == 0, "Protection failed to roll back ground fire");
        } finally {
            fire.set(saved, null);
            balls(p).forEach(ExFlameEntity::discard);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", skyAccess = true)
    public static void exFlameSilentLaunchExpiresAt48(GameTestHelper h) {
        var p = caster(h, CENTRE);
        var catalog = SpellData.catalog();
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(catalog.find(Spell.EX_FLAME), catalog)
                .withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        p.setXRot(-90);
        for (int y = 2; y <= 51; ++y)
            h.assertTrue(!h.getBlockState(CENTRE.above(y)).is(Blocks.BARRIER), "GameTest roof blocks range sample");
        chant(p, 5);
        h.assertTrue(balls(p).isEmpty() && PlayerChants.active(p), "Early silent release");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        var ball = balls(p).getFirst();
        try (var probe = new FlameExplosionProbe(h)) {
            for (int i = 1; i < 31; i++) ball.tick();
            h.assertTrue(!ball.isRemoved() && ball.impactTime() < 0, "Expired short of 48");
            ball.tick();
            probe.expectNone("Ex-Flame range expiry");
        }
        h.assertTrue(ball.isRemoved() && Math.abs(ball.getBoundingBox().getCenter().distanceTo(p.getEyePosition()) - 48) < .001,
                "Did not stop at 48 blocks");
        h.succeed();
    }
}

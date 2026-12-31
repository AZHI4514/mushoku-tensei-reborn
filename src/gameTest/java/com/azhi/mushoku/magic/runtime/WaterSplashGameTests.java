package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
public class WaterSplashGameTests {
    private static final BlockPos CENTER = new BlockPos(12, 4, 14);

    private static ServerPlayer caster(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SplashTest"));
        SpellTestContent.prepareCaster(player);
        SpellCommands.grant(player, SpellData.catalog().find(Spell.WATER_SPLASH));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER.north(10))));
        player.setYRot(0);
        player.setXRot((float) Math.toDegrees(Math.atan2(player.getEyeHeight(), 10)));
        h.setBlock(CENTER.below(), Blocks.STONE);
        return player;
    }

    private static Villager mob(GameTestHelper h, BlockPos pos) {
        var mob = h.spawn(EntityType.VILLAGER, pos);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(pos)));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        return mob;
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static void next(GameTestHelper h, ServerPlayer p, String id) {
        SpellCommands.grant(p, SpellData.catalog().find(id));
        PlayerSpells.editBar(p, ResourceLocation.parse(id), true);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(id.equals(PlayerSpells.current(p).selected()), "V did not select " + id);
    }

    @GameTest(template = "gametest_exodus")
    public static void splashPulseFiltersWallsRangeAndNonLiving(GameTestHelper h) {
        var p = caster(h);
        var rim = mob(h, CENTER.west(6));
        var outside = mob(h, CENTER.east(7));
        var blocked = mob(h, CENTER.south(4));
        var target = mob(h, CENTER.east(3));
        var above = mob(h, CENTER.above(7));
        h.setBlock(CENTER.south(2), Blocks.STONE);
        h.setBlock(CENTER.south(2).above(), Blocks.STONE);
        var arrow = h.spawn(EntityType.ARROW, CENTER.west(2));
        var stand = h.spawn(EntityType.ARMOR_STAND, CENTER.east(2));
        var drop = new ItemEntity(h.getLevel(), arrow.getX(), arrow.getY(), arrow.getZ(), new ItemStack(Items.STICK));
        h.getLevel().addFreshEntity(drop);
        var velocity = target.getDeltaMovement();
        chant(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(!WaterFilm.wet(target) && p.getData(PlayerMana.MANA) == 100, "Interrupted splash leaked");
        chant(p, 160);
        h.assertTrue(WaterFilm.wet(target) && WaterFilm.wet(rim) && !WaterFilm.wet(outside) && !WaterFilm.wet(above),
                "Wet radius must include the rim and exclude distant or high targets");
        h.assertTrue(!WaterFilm.wet(blocked), "Water film crossed a solid wall");
        h.assertTrue(!WaterFilm.wet(drop) && !WaterFilm.wet(arrow) && !WaterFilm.wet(stand), "Nonliving object got a film");
        h.assertTrue(p.getData(PlayerMana.MANA) == 88 && PlayerSpells.current(p).practice(Spell.School.WATER) == 1,
                "Wrong payment or water practice");
        h.assertTrue(!WaterFilm.frozen(target) && target.getHealth() == 20 && velocity.equals(target.getDeltaMovement())
                && h.getBlockState(CENTER).isAir() && h.getBlockState(CENTER.below()).is(Blocks.STONE),
                "Splash alone damaged, froze, pushed or placed water");
        outside.setPos(target.position());
        h.runAfterDelay(3, () -> {
            h.assertTrue(!WaterFilm.wet(outside), "One pulse became a lingering trigger");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky", batch = "splash_range")
    public static void splashGroundEndpointAndMiss(GameTestHelper h) {
        var p = caster(h);
        var center = Vec3.atBottomCenterOf(h.absolutePos(CENTER));
        var target = mob(h, CENTER.east(2));
        p.setPos(center.add(0, 32.001 - p.getEyeHeight(), 0));
        p.setXRot(90);
        chant(p, 160);
        h.assertTrue(!WaterFilm.wet(target) && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Miss charged or passed 32 blocks");
        p.setPos(center.add(0, 32 - (double) p.getEyeHeight(), 0));
        chant(p, 160);
        h.assertTrue(WaterFilm.wet(target) && p.getData(PlayerMana.MANA) == 88, "Missed exact 32-block endpoint");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void splashMasteryAndRecast(GameTestHelper h) {
        var p = caster(h);
        var target = mob(h, CENTER);
        p.setXRot(0);
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        chant(p, 5);
        h.assertTrue(!WaterFilm.wet(target) && PlayerChants.active(p), "Early silent pulse");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(WaterFilm.wet(target) && p.getData(PlayerMana.MANA) == 88, "Wrong silent cost or aim");
        h.runAfterDelay(19, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Silent cooldown ended early");
        });
        h.runAfterDelay(20, () -> {
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                    new ChantMastery(THRESHOLD, THRESHOLD, 0)));
            chant(p, 59);
            h.assertTrue(PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 88, "Wrong shortened timing");
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(p.getData(PlayerMana.MANA) == 76, "Shortened pulse did not complete");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 540)
    public static void splashRefreshAndIndependentExpiry(GameTestHelper h) {
        var p = caster(h);
        var first = mob(h, CENTER.east(3));
        var again = mob(h, CENTER.west(3));
        var tail = mob(h, CENTER.east(2));
        chant(p, 160);
        first.setPos(first.position().add(5, 0, 0));
        tail.setPos(tail.position().add(7, 0, 0));
        h.runAfterDelay(20, () -> chant(p, 160));
        h.runAfterDelay(479, () -> {
            h.assertTrue(WaterFilm.wet(first) && WaterFilm.wet(tail), "Film ended before 480 ticks");
            WaterFilm.freezeWet(tail);
        });
        h.runAfterDelay(480, () -> {
            h.assertTrue(!WaterFilm.wet(first) && WaterFilm.wet(again), "Expected 480-tick expiry and one refresh");
            WaterFilm.freezeWet(first);
            h.assertTrue(!WaterFilm.frozen(first) && WaterFilm.frozen(tail), "Expired film broke bind independence");
        });
        h.runAfterDelay(499, () -> h.assertTrue(WaterFilm.wet(again), "Refreshed film ended early"));
        h.runAfterDelay(500, () -> h.assertTrue(!WaterFilm.wet(again), "Refresh stacked instead of resetting"));
        h.runAfterDelay(519, () -> {
            h.assertTrue(!WaterFilm.frozen(tail), "Last-tick bind exceeded 40 ticks");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void splashFieldPriorityAndNoRefill(GameTestHelper h) {
        var p = caster(h);
        var wet = mob(h, CENTER.east(5));
        chant(p, 160);
        var dry = mob(h, CENTER.west(5));
        next(h, p, Spell.ICICLE_FIELD);
        chant(p, 160);
        h.assertTrue(FieldFreeze.trapped(wet) && !FieldFreeze.trapped(dry), "Wet target did not freeze on the first front");
        h.assertTrue(p.getData(PlayerMana.MANA) == 76 && PlayerSpells.current(p).practice(Spell.School.WATER) == 2,
                "Two successful casts must share water practice");
        h.runAfterDelay(2, () -> {
            h.assertTrue(wet.getHealth() == 19 && dry.getHealth() == 20, "Wet priority changed field damage");
            for (int y = 0; y <= 1; y++) h.setBlock(CENTER.east(5).above(y), Blocks.AIR);
            h.assertTrue(!FieldFreeze.trapped(wet), "Digging out a wet target did not free it");
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(FieldFreeze.trapped(dry) && dry.getHealth() == 19, "Normal front never reached dry target");
            h.assertTrue(!FieldFreeze.trapped(wet) && wet.getHealth() == 19, "Normal front refilled rescued wet cells");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void splashFieldRespectsPlacementVeto(GameTestHelper h) {
        var p = caster(h);
        var wet = mob(h, CENTER.west(4));
        chant(p, 160);
        next(h, p, Spell.ICICLE_FIELD);
        boolean[] protectedCell = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
            if (event.getEntity() == p && event.getReplacedBlockSnapshots().stream()
                    .anyMatch(s -> s.getPos().equals(h.absolutePos(CENTER.west(4))))) {
                protectedCell[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            chant(p, 160);
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
        }
        h.assertTrue(protectedCell[0] && !FieldFreeze.trapped(wet) && !h.getBlockState(CENTER).is(ModBlocks.FIELD_ICE.get())
                && p.getData(PlayerMana.MANA) == 88 && WaterFilm.wet(wet), "Veto failed on the first wet front");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void splashSmashBindsExactlyFortyTicks(GameTestHelper h) {
        var p = caster(h);
        var wet = mob(h, CENTER);
        p.setXRot(0);
        chant(p, 160);
        next(h, p, Spell.ICE_SMASH);
        chant(p, 100);
        var ice = h.getLevel().getEntitiesOfClass(IceSmashEntity.class, p.getBoundingBox().inflate(4)).getFirst();
        for (int i = 0; i < 14 && ice.impactTime() < 0; i++) h.getLevel().tickNonPassenger(ice);
        h.assertTrue(wet.getHealth() == 14 && WaterFilm.frozen(wet) && p.getData(PlayerMana.MANA) == 84,
                "Wet Ice Smash did not bind with the normal 6 damage");
        var anchor = wet.position();
        // NoAI villagers do not integrate velocity. Apply the same real displacement
        // before and after release and sample only after a normal entity tick.
        wet.move(MoverType.SELF, new Vec3(.2, 0, 0));
        h.assertTrue(wet.distanceToSqr(anchor) > .001, "The displacement probe never moved the victim");
        h.runAfterDelay(39, () -> h.assertTrue(WaterFilm.frozen(wet) && wet.position().distanceToSqr(anchor) < 1e-8
                && wet.getHealth() == 14 && wet.invulnerableTime == 0, "Bind moved, hurt or paused victim clock"));
        h.runAfterDelay(40, () -> {
            h.assertTrue(!WaterFilm.frozen(wet) && WaterFilm.wet(wet), "Expected independent 40-tick expiry");
            wet.move(MoverType.SELF, new Vec3(.2, 0, 0));
        });
        h.runAfterDelay(43, () -> {
            h.assertTrue(wet.distanceToSqr(anchor) > .001, "Movement remained locked after 40 ticks");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void splashEdgeOnlyBindsWetHits(GameTestHelper h) {
        var p = caster(h);
        var wet = mob(h, CENTER.east());
        var immune = mob(h, CENTER.west(2));
        immune.setInvulnerable(true);
        chant(p, 160);
        var dry = mob(h, CENTER.west());
        next(h, p, Spell.ICICLE_EDGE);
        p.setXRot(0);
        chant(p, 160);
        h.runAfterDelay(12, () -> {
            h.assertTrue(WaterFilm.frozen(wet) && wet.getHealth() == 9 && p.getData(PlayerMana.MANA) == 76,
                    "Wet Icicle Edge did not bind with the normal 11 damage");
            h.assertTrue(!WaterFilm.frozen(dry) && dry.getHealth() == 9, "Dry target bound or missed");
            h.assertTrue(WaterFilm.wet(immune) && !WaterFilm.frozen(immune) && immune.getHealth() == 20,
                    "Rejected damage applied a bind");
        });
        h.runAfterDelay(49, () -> {
            h.assertTrue(!WaterFilm.frozen(wet) && wet.getHealth() == 9, "Edge stacked damage or bind time");
            h.succeed();
        });
    }
}

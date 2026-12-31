package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class WaterArrowGameTests {
    private static final BlockPos FEET = new BlockPos(8, 5, 2);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Archer")) {
            // NeoForge fake casters otherwise reject PvP before vanilla tests the shield.
            @Override public boolean canHarmPlayer(Player other) { return true; }
        };
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        p.setXRot(0);
        p.setYRot(0);
        p.yBodyRot = 0;
        return p;
    }

    private static Mob mob(GameTestHelper h, Vec3 feet) {
        var target = EntityType.PILLAGER.create(h.getLevel());
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPos(feet);
        h.assertTrue(h.getLevel().addFreshEntity(target) && h.getLevel().getEntity(target.getId()) == target,
                "Missing indexed pillager at " + feet);
        return target;
    }

    private static WaterArrowEntity launch(GameTestHelper h, ServerPlayer caster) {
        h.assertTrue(SpellEffects.cast(SpellData.catalog().find(Spell.WATER_ARROW), caster), "Failed to cast Water Arrow");
        var shots = h.getLevel().getEntitiesOfClass(WaterArrowEntity.class, caster.getBoundingBox().inflate(2),
                b -> b.getOwner() == caster);
        h.assertTrue(shots.size() == 1, "Expected one Water Arrow");
        var shot = shots.getFirst();
        h.assertTrue(shot.position().distanceTo(CastAnchor.hand(caster, 1, 1)) < 1e-7, "Water Arrow missed the palm");
        return shot;
    }

    private static WaterImpact fly(GameTestHelper h, WaterArrowEntity shot, Float... damageEvents) {
        var impacts = new ArrayList<WaterImpact>();
        var injuries = new ArrayList<Float>();
        Consumer<WaterImpact.Hit> splash = e -> {
            if (shot.getUUID().equals(e.impact.id())) impacts.add(e.impact);
        };
        Consumer<LivingDamageEvent.Post> hurt = e -> {
            if (e.getSource().getDirectEntity() == shot) injuries.add(e.getNewDamage());
        };
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(WaterImpact.Hit.class, splash);
        bus.addListener(LivingDamageEvent.Post.class, hurt);
        try {
            for (int i = 0; i < 20 && !shot.isRemoved(); i++) h.getLevel().tickNonPassenger(shot);
        } finally {
            bus.unregister(hurt);
            bus.unregister(splash);
        }
        h.assertTrue(shot.isRemoved() && impacts.size() == 1 && impacts.getFirst().point().distanceTo(shot.position()) < 1e-7,
                "Water Arrow needs one splash at first contact " + impacts);
        // A successful vanilla shield block posts one event for zero, a pane posts none.
        h.assertTrue(injuries.equals(List.of(damageEvents)),
                "Water Arrow expected " + List.of(damageEvents) + " post-armour events, got " + injuries);
        return impacts.getFirst();
    }

    @GameTest(template = "gametest_fortress")
    public static void waterArrowFirstOfTwoAndBurning(GameTestHelper h) {
        var p = caster(h);
        var rear = mob(h, p.position().add(0, 0, 5));
        var front = mob(h, p.position().add(0, 0, 4));
        rear.setRemainingFireTicks(120);
        front.setRemainingFireTicks(120);
        var shot = launch(h, p);
        p.setYRot(90);
        var impact = fly(h, shot, 6f);
        h.assertTrue(Math.abs(impact.point().z - front.getBoundingBox().minZ) < 1e-7
                && Math.abs(impact.point().x - front.getX()) < 1e-6 && impact.block() == null,
                "Water Arrow missed crosshair contact " + impact.point());
        h.assertTrue(front.getHealth() == front.getMaxHealth() - 6 && !front.isOnFire()
                && rear.getHealth() == rear.getMaxHealth() && rear.isOnFire(), "Water Arrow must only hurt and douse the first mob");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void waterArrowPaneStopsBeforeMobInSameStep(GameTestHelper h) {
        var p = caster(h);
        var pane = FEET.above().south(3);
        var front = mob(h, p.position().add(0, 0, 3.7));
        var shot = launch(h, p);
        // Add cover AFTER aiming. Both the 1/8-block pane and the entity are in the second tick.
        h.setBlock(pane, Blocks.GLASS_PANE);
        var hit = fly(h, shot);
        var pos = h.absolutePos(pane);
        h.assertTrue(pos.equals(hit.block()) && hit.face() == Direction.NORTH
                && Math.abs(hit.point().z - pos.getZ() - 7.0 / 16) < 1e-7 && shot.tickCount == 2
                && front.getHealth() == front.getMaxHealth() && h.getBlockState(pane).is(Blocks.GLASS_PANE),
                "Water Arrow missed first pane face " + hit);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void waterArrowPlayerShieldBothDirections(GameTestHelper h) {
        var p = caster(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(p.position().add(0, 0, 5));
        player.setNoGravity(true);
        h.assertTrue(h.getLevel().addFreshEntity(player), "Missing shield player");
        var shield = new ItemStack(Items.SHIELD);
        player.setItemInHand(InteractionHand.MAIN_HAND, shield);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        for (int i = 0; i < 6; i++) player.tick();
        for (boolean facing : new boolean[]{true, false}) {
            player.setYRot(facing ? 180 : 0);
            player.setYHeadRot(player.getYRot());
            h.assertTrue(player.isBlocking(), "Shield is down");
            var hit = fly(h, launch(h, p), facing ? 0f : 6f);
            h.assertTrue(Math.abs(hit.point().z - player.getBoundingBox().minZ) < 1e-7
                    && player.getHealth() == (facing ? 20 : 14) && shield.getDamageValue() == 7,
                    "Water Arrow shield facing=" + facing + " health=" + player.getHealth() + " wear=" + shield.getDamageValue());
        }
        player.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void waterArrowDirectFireOnlyAndLava(GameTestHelper h) {
        var p = caster(h);
        var cell = FEET.above().south(4);
        var back = mob(h, p.position().add(0, 0, 7));
        for (var fire : new net.minecraft.world.level.block.Block[]{Blocks.FIRE, Blocks.SOUL_FIRE}) {
            var support = fire == Blocks.FIRE ? Blocks.NETHERRACK : Blocks.SOUL_SOIL;
            h.setBlock(cell.below(), support);
            h.setBlock(cell.east().below(), support);
            h.setBlock(cell, fire);
            h.setBlock(cell.east(), fire);
            var hit = fly(h, launch(h, p));
            h.assertTrue(h.absolutePos(cell).equals(hit.block()) && h.getBlockState(cell).isAir()
                    && h.getBlockState(cell.east()).is(fire) && back.getHealth() == back.getMaxHealth(),
                    "Water Arrow must douse only the first fire " + fire);
        }
        h.setBlock(cell, Blocks.LAVA);
        fly(h, launch(h, p), 6f);
        h.assertTrue(h.getBlockState(cell).is(Blocks.LAVA) && back.getHealth() == back.getMaxHealth() - 6,
                "Water Arrow must leave lava unchanged");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void waterArrowObliqueAimAndPalmCover(GameTestHelper h) {
        var p = caster(h);
        p.setYRot(-23);
        p.setXRot(-12);
        p.yBodyRot = -23;
        var focus = p.getEyePosition().add(p.getLookAngle().scale(8));
        var target = mob(h, focus.add(0, -.9, 0));
        var entry = target.getBoundingBox().clip(p.getEyePosition(), focus).orElseThrow();
        var hit = fly(h, launch(h, p), 6f);
        h.assertTrue(hit.point().distanceTo(entry) < 1e-6, "Water Arrow missed the pitched and yawed sight ray");
        target.discard();
        p.setXRot(0);
        p.setYRot(0);
        p.yBodyRot = 0;
        var cover = FEET.above().south();
        h.setBlock(cover, Blocks.STONE);
        var flashes = new ArrayList<WaterImpact>();
        Consumer<WaterImpact.Hit> splash = e -> flashes.add(e.impact);
        NeoForge.EVENT_BUS.addListener(WaterImpact.Hit.class, splash);
        try {
            h.assertTrue(WaterArrowEntity.launch(p), "Blocked launch failed");
        } finally {
            NeoForge.EVENT_BUS.unregister(splash);
        }
        h.assertTrue(flashes.size() == 1 && h.absolutePos(cover).equals(flashes.getFirst().block())
                && flashes.getFirst().face() == Direction.NORTH && h.getBlockState(cover).is(Blocks.STONE),
                "Water Arrow escaped a wall between the eye and palm");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void waterArrowAndBallSharePracticeNotCooldown(GameTestHelper h) {
        var p = caster(h);
        var catalog = SpellData.catalog();
        for (String id : List.of(Spell.WATER_ARROW, Spell.WATER)) {
            SpellCommands.grant(p, catalog.find(id));
            PlayerSpells.editBar(p, net.minecraft.resources.ResourceLocation.parse(id), true);
        }
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        for (String id : List.of(Spell.WATER_ARROW, Spell.WATER)) {
            h.assertTrue(id.equals(PlayerSpells.current(p).selected()), "Unexpected water slot " + id);
            PlayerChants.start(p);
            for (int i = 0; i < 5; ++i) PlayerChants.tick(new PlayerTickEvent.Post(p));
            PlayerSpells.select(p, java.util.Optional.empty());
        }
        var area = p.getBoundingBox().inflate(3);
        var arrows = h.getLevel().getEntitiesOfClass(WaterArrowEntity.class, area, s -> s.getOwner() == p);
        var balls = h.getLevel().getEntitiesOfClass(WaterBallEntity.class, area, s -> s.getOwner() == p);
        PlayerChants.start(p);
        h.assertTrue(arrows.size() == 1 && balls.size() == 1 && !PlayerChants.active(p)
                && p.getData(PlayerMana.MANA) == 92 && PlayerSpells.current(p).mastery(Spell.School.WATER).silent() == THRESHOLD + 2,
                "Water spells must keep separate shots and cooldowns, sharing only practice");
        arrows.getFirst().discard();
        balls.getFirst().discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterArrowRangeIsFromPalm(GameTestHelper h) {
        var p = caster(h);
        for (double extra : new double[]{.001, 0}) {
            var shot = launch(h, p);
            var origin = shot.position();
            var tip = origin.add(shot.getDeltaMovement().normalize().scale(32));
            h.assertTrue(h.getBounds().contains(tip) && h.getLevel().isPositionEntityTicking(BlockPos.containing(tip)),
                    "Water Arrow range outside ticking structure");
            var target = mob(h, tip.add(0, -1, 0));
            target.setPos(target.position().add(0, 0, tip.z - target.getBoundingBox().minZ + extra));
            for (int i = 1; i <= 20; i++) {
                h.assertTrue(!shot.isRemoved(), "Water Arrow expired before tick " + i);
                h.getLevel().tickNonPassenger(shot);
                h.assertTrue(Math.abs(origin.distanceTo(shot.position()) - 1.6 * i) < 1e-6, "Water Arrow wrong step " + i);
            }
            h.assertTrue(shot.isRemoved() && target.getHealth() == target.getMaxHealth() - (extra == 0 ? 6 : 0),
                    "Water Arrow range endpoint failed at 32 + " + extra);
            target.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterArrowModesAndDebits(GameTestHelper h) {
        for (int duration : new int[]{100, 40, 5}) {
            var p = caster(h);
            ManaCapGameTests.run(p, "mushoku spell learn @s water_water_arrow");
            var before = PlayerSpells.current(p);
            h.assertTrue(Spell.WATER_ARROW.equals(before.selected()), "Missing starter selection");
            var practice = duration == 100 ? ChantMastery.EMPTY :
                    new ChantMastery(THRESHOLD, THRESHOLD, duration == 40 ? 0 : THRESHOLD);
            p.setData(PlayerSpells.KNOWN, before.withMastery(Spell.School.WATER, practice));
            PlayerMana.set(p, 3);
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Underpaid Water Arrow");
            PlayerMana.set(p, 10);
            for (boolean cancel : new boolean[]{true, false}) {
                PlayerChants.start(p);
                for (int i = 1; i < duration; ++i) PlayerChants.tick(new PlayerTickEvent.Post(p));
                h.assertTrue(PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 10, "Early Water Arrow release");
                if (cancel) PlayerChants.interrupt(p, false);
                else PlayerChants.tick(new PlayerTickEvent.Post(p));
            }
            var shots = h.getLevel().getEntitiesOfClass(WaterArrowEntity.class, p.getBoundingBox().inflate(2),
                    shot -> shot.getOwner() == p);
            h.assertTrue(shots.size() == 1 && p.getData(PlayerMana.MANA) == 6
                    && PlayerSpells.current(p).mastery(Spell.School.WATER).total() == practice.total() + 1,
                    "Missing or duplicate Water Arrow cast at " + duration);
            shots.getFirst().discard();
            int cd = duration == 100 ? 0 : duration == 40 ? 4 : 10;
            if (cd > 0) h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Short Water Arrow cooldown " + cd);
            });
            Runnable available = () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Long Water Arrow cooldown " + cd);
                PlayerChants.interrupt(p, false);
                if (cd == 10) h.succeed();
            };
            if (cd == 0) available.run();
            else h.runAfterDelay(cd, available);
        }
    }
}

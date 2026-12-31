package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class WindBlastGameTests {
    private static final BlockPos FEET = new BlockPos(6, 3, 5);

    private static ServerPlayer caster(GameTestHelper h, ChantMastery mastery) {
        return player(h, Vec3.atBottomCenterOf(h.absolutePos(FEET)), Spell.WIND_BLAST, mastery);
    }

    private static void launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(SpellEffects.cast(SpellData.catalog().find(Spell.WIND_BLAST), p), "Launch failed");
    }

    // FakePlayer is invulnerable. Check the actual event sent to vanilla's fall damage formula.
    private static float landing(ServerPlayer p, float distance) {
        var fall = new LivingFallEvent(p, distance, 1);
        NeoForge.EVENT_BUS.post(fall);
        return fall.getDistance();
    }

    @GameTest(template = "gametest_fortress")
    public static void cancelOrInsufficientManaCannotRescue(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        p.fallDistance = 11;
        var downward = new Vec3(0, -.9, 0);
        p.setDeltaMovement(downward);
        PlayerMana.set(p, 11);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Below cost");
        PlayerMana.fill(p);
        PlayerChants.start(p);
        advance(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(p.getDeltaMovement().equals(downward) && p.fallDistance == 11 && landing(p, 11) == 11
                && p.getData(PlayerMana.MANA) == 100 && PlayerSpells.current(p).practice(Spell.School.WIND) == 0,
                "Cancelled or rejected launch changed flight, practice or price");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void timingsUseReleaseAimAndOnePayment(GameTestHelper h) {
        for (int time : new int[]{160, 60, 6}) {
            var p = caster(h, time == 160 ? ChantMastery.EMPTY :
                    time == 60 ? new ChantMastery(THRESHOLD, THRESHOLD, 0) : SILENT);
            long before = PlayerSpells.current(p).practice(Spell.School.WIND);
            p.setDeltaMovement(1, -.9, -1);
            p.fallDistance = 10;
            PlayerChants.start(p);
            advance(p, time - 1);
            h.assertTrue(PlayerChants.active(p) && p.fallDistance == 10, "Premature launch " + time);
            p.setXRot(time == 60 ? 37 : -53);
            p.setYRot(135);
            var aim = p.getLookAngle().normalize();
            advance(p, 1);
            h.assertTrue(!PlayerChants.active(p) && p.hurtMarked && p.getDeltaMovement().normalize().dot(aim) > .999999
                    && p.fallDistance == 0 && p.getData(PlayerMana.MANA) == 88
                    && PlayerSpells.current(p).practice(Spell.School.WIND) == before + 1, "Wrong launch " + time);
            int cd = time == 6 ? 20 : 10;
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Cooldown too short");
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Cooldown too long");
                PlayerChants.interrupt(p, false);
                if (time == 6) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void lastLaunchReplacesHigherOrLowerOrigins(GameTestHelper h) {
        for (int first : new int[]{2, 12}) {
            var p = caster(h, SILENT);
            var floor = p.position();
            p.setXRot(-90);
            p.setPos(floor.add(0, first, 0));
            launch(h, p);
            p.setPos(floor.add(0, 6, 0));
            p.fallDistance = 4;
            p.setDeltaMovement(0, -.8, 0);
            launch(h, p);
            h.assertTrue(p.fallDistance == 0 && p.getDeltaMovement().y > 1.18, "Did not arrest a fall");
            p.setPos(floor);
            float remaining = landing(p, 14);
            h.assertTrue(remaining == 6, "Latest launch must leave six blocks, got " + remaining);
            h.assertTrue(landing(p, 14) == 14, "Allowance leaked into the next fall");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void lowCeilingCannotGrantEightFreeBlocks(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setXRot(-90);
        var start = p.position().add(0, 5, 0);
        p.setPos(start);
        h.setBlock(FEET.above(8), Blocks.STONE);
        launch(h, p);
        for (int i = 0; i < 4; i++) p.move(MoverType.SELF, p.getDeltaMovement());
        double rise = p.getY() - start.y;
        h.assertTrue(Math.abs(rise - 1.2) < .01, "Expected actual headroom, got " + rise);
        p.setPos(start.add(0, -5, 0));
        h.assertTrue(landing(p, (float) (rise + 5)) == 5, "Used a fixed free height under a low ceiling");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void noBorrowingAnotherPlayersFlightOrGroundedAllowance(GameTestHelper h) {
        var p = caster(h, SILENT);
        var other = caster(h, SILENT);
        p.setXRot(-90);
        launch(h, p);
        h.assertTrue(landing(other, 8) == 8 && landing(p, 8) == 0, "Wrong player protected");
        launch(h, p);
        p.setOnGround(true);
        p.tickCount += 20;
        WindBlastCast.tick(new PlayerTickEvent.Pre(p));
        h.assertTrue(landing(p, 8) == 8, "Grounded launch carried over");
        launch(h, p);
        PlayerChants.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        h.assertTrue(landing(p, 8) == 8, "Flight survived logout");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void sealInterruptsNextChantButNotPreviousLaunch(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setXRot(-90);
        launch(h, p);
        PlayerChants.start(p);
        advance(p, 2);
        h.assertTrue(PlayerChants.active(p), "Missing second chant");
        var barrier = seal(h, p.position(), p.getUUID());
        try {
            advance(p, 1);
            h.assertTrue(!PlayerChants.active(p) && ConfinementData.inside(p) != null, "Seal should interrupt");
            h.assertTrue(landing(p, 8) == 0, "Seal interruption erased the previous lift");
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Strong wind escaped from inside a seal");
        } finally {
            remove(h, barrier);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void selfOnlyThenSwitchToAnAttack(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setOnGround(true);
        var mob = pig(h, p.position().add(0, 0, 1));
        var wall = FEET.south(3);
        h.setBlock(wall, Blocks.GLASS);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.SONIC_BOOM));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.SONIC_BOOM), true);
        PlayerChants.start(p);
        advance(p, 6);
        h.assertTrue(p.getDeltaMovement().z > 2.5 && mob.getHealth() == mob.getMaxHealth()
                && mob.getDeltaMovement().equals(Vec3.ZERO), "Expected only the caster to be pushed");
        p.move(MoverType.SELF, p.getDeltaMovement());
        h.assertTrue(p.horizontalCollision && h.getBlockState(wall).is(Blocks.GLASS), "Removed or crossed the wall");
        PlayerSpells.select(p, Optional.empty());
        PlayerChants.start(p);
        advance(p, 6);
        h.assertTrue(Spell.SONIC_BOOM.equals(PlayerSpells.current(p).selected()) && p.getData(PlayerMana.MANA) == 73
                && !p.level().getEntitiesOfClass(SonicBoomEntity.class, p.getBoundingBox().inflate(4)).isEmpty(),
                "Dash cooldown or effect leaked into Sonic Boom");
        h.succeed();
    }
}

package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class FireballGameTests {
    private static final BlockPos FEET = new BlockPos(7, 4, 3);
    private static final ResourceLocation ID = ResourceLocation.parse(Spell.FIREBALL);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "FireballCaster"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static void learn(GameTestHelper h, ServerPlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FIRE_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(p, InteractionHand.MAIN_HAND, ID) == SpellUiPackets.Outcome.LEARNED,
                "A new reader could not learn Fireball");
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static List<FireballEntity> shots(ServerPlayer p) {
        return p.level().getEntitiesOfClass(FireballEntity.class, p.getBoundingBox().inflate(26), b -> b.getOwner() == p);
    }

    private static FireballEntity launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(FireballEntity.launch(p), "Failed to spawn Fireball");
        return shots(p).getFirst();
    }

    // The level advances tickCount and records old positions before the projectile ticks.
    private static void fly(GameTestHelper h, FireballEntity shot, int ticks) {
        for (int i = 0; i < ticks && !shot.isRemoved(); i++) h.getLevel().tickNonPassenger(shot);
    }

    @GameTest(template = "gametest_fortress")
    public static void fireballFirstBookCostCancelAndRepeat(GameTestHelper h) {
        var p = caster(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WATER_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(p, InteractionHand.MAIN_HAND, ID) == SpellUiPackets.Outcome.WRONG_BOOK,
                "Water book taught Fireball");
        learn(h, p);
        var progress = PlayerSpells.current(p);
        var entry = SpellView.of(SpellData.catalog(), progress).find(Spell.FIREBALL).orElseThrow();
        h.assertTrue(entry.learned() && entry.school() == Spell.School.FIRE && entry.rank() == Spell.Rank.BEGINNER
                && entry.mana() == 3 && entry.chantTicks() == 100 && entry.recoveryTicks() == 0
                && progress.bar().equals(List.of(Spell.FIREBALL)) && Spell.FIREBALL.equals(progress.selected()),
                "Wrong entry or starter bar");
        PlayerMana.set(p, 2);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Started without enough mana");
        PlayerMana.set(p, 6);
        PlayerChants.start(p);
        advance(p, 99);
        PlayerChants.interrupt(p);
        h.assertTrue(shots(p).isEmpty() && p.getData(PlayerMana.MANA) == 6
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 0, "Cancellation charged or launched");
        for (int i = 1; i <= 2; ++i) {
            PlayerChants.start(p);
            advance(p, 100);
            h.assertTrue(shots(p).size() == i && p.getData(PlayerMana.MANA) == 6 - 3 * i
                    && PlayerSpells.current(p).practice(Spell.School.FIRE) == i, "Wrong cost or repeated cast");
        }
        for (var shot : shots(p)) {
            h.assertTrue(shot.getBbWidth() == .5f && shot.getBbHeight() == .5f, "Wrong physical diameter");
            shot.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void fireballShortenedSilentAndCooldowns(GameTestHelper h) {
        for (int duration : new int[]{40, 5}) {
            var p = caster(h);
            p.setXRot(-90);
            learn(h, p);
            int cd = duration == 40 ? 4 : 10;
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE,
                    new ChantMastery(THRESHOLD, THRESHOLD, duration == 40 ? 0 : THRESHOLD)));
            PlayerChants.start(p);
            advance(p, duration - 1);
            h.assertTrue(PlayerChants.active(p) && shots(p).isEmpty(), "Early release at " + duration);
            advance(p, 1);
            h.assertTrue(shots(p).size() == 1 && p.getData(PlayerMana.MANA) == 97, "Wrong release at " + duration);
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Cooldown shorter than " + cd);
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Cooldown longer than " + cd);
                PlayerChants.interrupt(p, false);
                shots(p).forEach(FireballEntity::discard);
                if (cd == 10) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void fireballStopsAtFirstTargetAndDealsDamageOnlyOnce(GameTestHelper h) {
        var p = caster(h);
        var front = h.spawn(EntityType.VILLAGER, FEET.south(4));
        var rear = h.spawn(EntityType.VILLAGER, FEET.south(5));
        var side = h.spawn(EntityType.VILLAGER, FEET.south(4).east());
        var shot = launch(h, p);
        fly(h, shot, 4);
        h.assertTrue(shot.impactTime() >= 0 && front.getHealth() == front.getMaxHealth() - 6
                && front.getRemainingFireTicks() == 40, "Expected one hit for 6 damage and 40 fire ticks, got "
                + front.getHealth() + "/" + front.getRemainingFireTicks());
        front.clearFire();
        front.invulnerableTime = 0;
        fly(h, shot, 2);
        h.assertTrue(!front.isOnFire() && front.getHealth() == front.getMaxHealth() - 6, "Flash repeated damage");
        for (var other : List.of(rear, side, p))
            h.assertTrue(!other.isOnFire() && other.getHealth() == other.getMaxHealth(), "Splash hit " + other);
        shot.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void fireballQuenchesAndCannotPassThinGlassOrIgniteWood(GameTestHelper h) {
        var p = caster(h);
        var target = h.spawn(EntityType.VILLAGER, FEET.south(5));
        var obstacle = FEET.south(2).above();
        h.setBlock(obstacle, Blocks.WATER);
        var wet = launch(h, p);
        fly(h, wet, 3);
        h.assertTrue(wet.isRemoved() && wet.impactTime() < 0 && h.getBlockState(obstacle).is(Blocks.WATER),
                "Water did not quench cleanly");
        h.setBlock(obstacle, Blocks.GLASS_PANE);
        h.setBlock(obstacle.below().north(), Blocks.OAK_PLANKS);
        p.setPos(p.position().add(.22, 0, 0)); // Only the rim touches the glass.
        var blocked = launch(h, p);
        fly(h, blocked, 6);
        h.assertTrue(blocked.impactTime() >= 0 && blocked.getZ() < h.absolutePos(obstacle).getZ() + .5
                && h.getBlockState(obstacle).is(Blocks.GLASS_PANE) && h.getBlockState(obstacle.north()).isAir()
                && h.getBlockState(obstacle.below().north()).is(Blocks.OAK_PLANKS)
                && !target.isOnFire() && target.getHealth() == target.getMaxHealth(), "Rim missed pane or changed terrain");
        blocked.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void fireballRespectsProtectionAndFrontalShield(GameTestHelper h) {
        var p = caster(h);
        var target = h.spawn(EntityType.VILLAGER, FEET.south(4));
        target.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        var resisted = launch(h, p);
        fly(h, resisted, 5);
        h.assertTrue(resisted.impactTime() >= 0 && target.getHealth() == target.getMaxHealth() && !target.isOnFire(),
                "Fire resistance ignored");
        resisted.discard();
        target.discard();
        var guard = h.spawn(EntityType.ZOMBIE, FEET.south(4));
        guard.setNoAi(true);
        guard.setNoGravity(true);
        guard.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        guard.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        guard.startUsingItem(InteractionHand.MAIN_HAND);
        for (int i = 0; i < 6; i++) guard.tick();
        guard.setYRot(180);
        guard.setYHeadRot(180);
        h.assertTrue(guard.isBlocking(), "Missing shield setup");
        var blocked = launch(h, p);
        fly(h, blocked, 5);
        h.assertTrue(blocked.impactTime() >= 0 && guard.getHealth() == guard.getMaxHealth() && !guard.isOnFire(),
                "A blocked fireball still caused damage or ignition");
        blocked.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void fireballSwingsIntoARisingLance(GameTestHelper h) {
        var p = caster(h);
        var base = FEET.south(6);
        var rise = new EarthRise(h.getLevel().dimension().location(), UUID.randomUUID(), h.absolutePos(base),
                Direction.SOUTH, EarthRise.Form.LANCE, 0, LancePlan.COLUMNS, 0, LancePlan.TICKS, ChantPackets.Phase.CHANTING);
        var wall = new EarthCollision(h.getLevel(), rise);
        try {
            wall.update(LancePlan.TICKS - 1);
            var face = base.north().above();
            h.assertTrue(h.getBlockState(face).isAir(), "Expected temporary collision");
            var shot = launch(h, p);
            fly(h, shot, 7);
            h.assertTrue(shot.impactTime() >= 0 && Math.abs(shot.getZ() + .25 - h.absolutePos(face).getZ()) < .001,
                    "Shot went through rising earth");
            shot.discard();
        } finally {
            wall.close();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", skyAccess = true)
    public static void fireballExpiresAtTwentyFourWithoutDetonating(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        var shot = launch(h, p);
        fly(h, shot, 22);
        h.assertTrue(!shot.isRemoved() && shot.impactTime() < 0, "Short range");
        fly(h, shot, 1);
        double distance = shot.getBoundingBox().maxY - p.getEyeY();
        h.assertTrue(shot.isRemoved() && shot.impactTime() < 0 && Math.abs(distance - 24) < .001,
                "Projectile front expired at " + distance);
        h.succeed();
    }
}

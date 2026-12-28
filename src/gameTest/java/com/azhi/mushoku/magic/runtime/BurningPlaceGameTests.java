package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class BurningPlaceGameTests {
    private static final BlockPos FOOT = new BlockPos(6, 4, 6);

    private static ServerPlayer prepare(GameTestHelper h) {
        var caster = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "FireCaster"));
        caster.setPos(Vec3.atBottomCenterOf(h.absolutePos(FOOT)));
        var hand = InteractionHand.MAIN_HAND;
        var id = ResourceLocation.parse(Spell.BURNING_PLACE);
        caster.setItemInHand(hand, ModItems.WATER_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(caster, hand, id) == SpellUiPackets.Outcome.WRONG_BOOK, "Wrong school");
        caster.setItemInHand(hand, ModItems.FIRE_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(caster, hand, id) == SpellUiPackets.Outcome.LEARNED, "Fire textbook");
        return caster;
    }

    private static void chant(ServerPlayer caster, int ticks) {
        PlayerChants.start(caster);
        for (int i = 0; i < ticks; ++i) PlayerChants.tick(new PlayerTickEvent.Post(caster));
    }

    @GameTest(template = "gametest_fortress")
    public static void burningPlaceCancelCostAndRefresh(GameTestHelper h) {
        var p = prepare(h);
        var entry = SpellView.of(SpellData.catalog(), PlayerSpells.current(p)).find(Spell.BURNING_PLACE).orElseThrow();
        h.assertTrue(entry.school() == Spell.School.FIRE && entry.rank() == Spell.Rank.BEGINNER && entry.learned()
                && entry.mana() == 10 && entry.chantTicks() == 100 && entry.recoveryTicks() == 0, "Wrong panel values");
        var pig = h.spawn(EntityType.PIG, FOOT.south());
        chant(p, 99);
        PlayerChants.interrupt(p);
        h.assertTrue(BurningPlace.current(p) == null && p.getData(PlayerMana.MANA) == 100 && !pig.isOnFire(),
                "Early release settled");
        chant(p, 99);
        PlayerMana.set(p, 9);
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(BurningPlace.current(p) == null && p.getData(PlayerMana.MANA) == 9 && !pig.isOnFire(),
                "Lost mana during chant");
        PlayerMana.set(p, 30);
        chant(p, 100);
        var first = BurningPlace.current(p);
        h.assertTrue(first != null && !PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 20
                && pig.getHealth() == pig.getMaxHealth() - 2 && pig.getRemainingFireTicks() == 40, "First burst");
        for (int i = 0; i < 110; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(p.getData(PlayerMana.MANA) == 20 && PlayerSpells.current(p).practice(Spell.School.FIRE) == 1,
                "Holding repeated cast");
        chant(p, 1);
        h.assertTrue(PlayerChants.active(p), "Unexpected recovery");
        PlayerChants.interrupt(p);
        h.assertTrue(BurningPlace.current(p) == first, "Interrupt removed paid ring");
        chant(p, 100);
        h.assertTrue(BurningPlace.current(p) != first && p.getData(PlayerMana.MANA) == 10
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 2
                && pig.getHealth() == pig.getMaxHealth() - 2, "Refresh stacked or double charged");
        BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
        pig.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void burningPlaceChecksWallsRadiusResistanceAndDamageVeto(GameTestHelper h) {
        var p = prepare(h);
        var edge = h.spawn(EntityType.PIG, FOOT.south(3));
        var outside = h.spawn(EntityType.PIG, FOOT.offset(-2, 0, 3));
        var resistant = h.spawn(EntityType.PIG, FOOT.west());
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80));
        var immune = h.spawn(EntityType.BLAZE, FOOT.north());
        var behind = h.spawn(EntityType.PIG, FOOT.east(2));
        var vetoed = h.spawn(EntityType.PIG, FOOT.south());
        h.setBlock(FOOT.east(), Blocks.GLASS);
        Consumer<LivingIncomingDamageEvent> veto = e -> {
            if (e.getEntity() == vetoed) e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try { chant(p, 100); }
        finally { NeoForge.EVENT_BUS.unregister(veto); }
        h.assertTrue(edge.isOnFire() && edge.getHealth() == edge.getMaxHealth() - 2, "Missed 3-block boundary");
        for (var target : List.of(p, outside, resistant, immune, behind, vetoed))
            h.assertTrue(!target.isOnFire() && target.getHealth() == target.getMaxHealth(), "Bad contact: " + target);
        h.assertTrue(h.getBlockState(FOOT.east()).is(Blocks.GLASS) && h.getBlockState(FOOT).isAir(), "Changed terrain");
        BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", timeoutTicks = 230)
    public static void burningPlaceFollowsCasterUntilExpiry(GameTestHelper h) {
        var p = prepare(h);
        var next = h.spawn(EntityType.PIG, FOOT.east(5));
        next.setNoAi(true);
        next.setNoGravity(true);
        chant(p, 100);
        h.assertTrue(!next.isOnFire(), "Outside at start");
        p.setPos(p.position().add(3, 0, 0));
        h.runAfterDelay(4, () -> {
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(next.isOnFire(), "Ring did not follow moving caster");
            next.discard();
        });
        h.runAfterDelay(199, () -> {
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(BurningPlace.current(p) != null, "Ring ended early");
        });
        h.runAfterDelay(200, () -> {
            var late = h.spawn(EntityType.PIG, FOOT.east(4));
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(!late.isOnFire() && BurningPlace.current(p) == null, "Ring survived expiry");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void burningPlaceSnapshotAndCleanup(GameTestHelper h) {
        var p = prepare(h);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            for (boolean ended : List.of(false, true)) {
                var view = new BurningPlaceView(p.level().dimension().location(), p.getUUID(), 123456789L, ended);
                BurningPlaceView.CODEC.encode(buf, view);
                h.assertTrue(view.equals(BurningPlaceView.CODEC.decode(buf)) && !buf.isReadable(), "Bad ring payload");
            }
        } finally { buf.release(); }
        List<Runnable> endings = List.of(
                () -> BurningPlace.death(new LivingDeathEvent(p, p.damageSources().generic())),
                () -> BurningPlace.travel(new PlayerEvent.PlayerChangedDimensionEvent(p, p.level().dimension(), Level.NETHER)),
                () -> BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(p)));
        for (var finish : endings) {
            chant(p, 100);
            h.assertTrue(BurningPlace.current(p) != null, "Missing ring");
            finish.run();
            h.assertTrue(BurningPlace.current(p) == null, "Leaked ring");
        }
        h.succeed();
    }
}

package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.WaterBallFlight;
import com.azhi.mushoku.registry.ModItems;
import com.azhi.mushoku.registry.ModCreativeTabs;
import net.minecraft.world.item.CreativeModeTab;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class PlayerSpellGameTests {
    private static ServerPlayer player(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SpellTest"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 5, 1))));
        return player;
    }

    private static void advance(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    @GameTest(template = "gametest_empty")
    public static void creativeBooksMatchShippedCatalogInOrder(GameTestHelper h) {
        var level = h.getLevel();
        var tab = ModCreativeTabs.MAIN.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess()));
        var books = tab.getDisplayItems().stream().map(ItemStack::getItem).toList();
        var expected = List.of(Spell.ICE_SMASH, Spell.WATER, Spell.DEEP_MIST, Spell.FLOOD,
                Spell.ICICLE_BREAK, Spell.ICICLE_EDGE, Spell.ICICLE_FIELD, Spell.BLIZZARD, Spell.STORM, Spell.LIGHTNING,
                Spell.BURNING_PLACE, Spell.FIREBALL, Spell.FLAME_SLICE, Spell.HEAT_HAND, Spell.EX_FLAME, Spell.FLAMETHROWER, Spell.EXODUS,
                Spell.SONIC_BOOM, Spell.SONIC_BLAST,
                Spell.ROCK_BULLET, Spell.LANCE, Spell.PILLAR, Spell.STONE_CANNON,
                Spell.FORTRESS, Spell.HEDGEHOG, Spell.SANDSTORM, Spell.HEALING, Spell.PHYSICAL_SHIELD, Spell.CONFINEMENT);
        h.assertTrue(books.size() == expected.size() && books.size() == ModItems.ITEMS.getEntries().size(),
                "Expected precisely one creative item per shipped spell");
        h.assertTrue(tab.getIconItem().is(books.get(expected.indexOf(Spell.WATER))), "Tab icon must be Water Ball");
        h.assertTrue(tab.getSearchTabDisplayItems().stream().map(ItemStack::getItem).toList().equals(books),
                "Creative search and the textbook shelf differ");
        for (int i = 0; i < expected.size(); ++i) {
            var spell = SpellData.catalog().find(expected.get(i));
            var item = books.get(i);
            h.assertTrue(spell != null && item instanceof SpellBook book && book.spellId().equals(spell.id())
                    && book.school() == spell.school(), "Textbook order or binding at slot " + i + " expected " + expected.get(i));
            h.assertTrue(BuiltInRegistries.ITEM.getKey(item).getPath().equals("spell_book_" +
                    ResourceLocation.parse(spell.id()).getPath()), "Mislabeled book " + spell.id());
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void retiredBooksAndCraftingAreAbsent(GameTestHelper h) {
        var level = h.getLevel();
        for (String school : List.of("water", "fire", "wind", "earth", "healing", "detoxification", "barrier")) {
            var old = ResourceLocation.parse("mushoku_tensei_reborn:spell_book_" + school);
            h.assertTrue(!BuiltInRegistries.ITEM.containsKey(old) && level.getRecipeManager().byKey(old).isEmpty(),
                    "Retired school book still present " + school);
        }
        for (var recipe : level.getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            h.assertTrue(!(recipe.value().getResultItem(level.registryAccess()).getItem() instanceof SpellBook),
                    "Unexpected crafting route " + recipe.id());
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void bothHandsReadOnlyEvenWithFullPractice(GameTestHelper h) {
        var reader = player(h);
        var trained = SpellProgress.EMPTY;
        for (var school : Spell.School.values())
            trained = trained.withMastery(school, new com.azhi.mushoku.magic.core.ChantMastery(365, 365, 365));
        for (var hand : InteractionHand.values()) {
            var before = hand == InteractionHand.MAIN_HAND ? SpellProgress.EMPTY : trained;
            reader.setData(PlayerSpells.KNOWN, before);
            for (var item : ModItems.TEXTBOOKS) {
                var stack = item.toStack();
                reader.setItemInHand(hand, stack);
                var result = reader.gameMode.useItem(reader, reader.level(), stack, hand);
                h.assertTrue(result.consumesAction() && reader.getItemInHand(hand).is(item.get()) && stack.getCount() == 1,
                        "Reader could not open or keep " + item.getId());
                h.assertTrue(PlayerSpells.current(reader).equals(before) && reader.getData(PlayerMana.MANA) == 10,
                        "Reading granted a spell or changed progress " + item.getId());
            }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void newReaderNeedsBothAGrantAndEnoughMana(GameTestHelper h) {
        var reader = player(h);
        var login = new PlayerEvent.PlayerLoggedInEvent(reader);
        PlayerMana.onLogin(login);
        PlayerSpells.login(login);
        var book = ModItems.TEXTBOOKS.stream().filter(item -> item.get().spellId().equals(Spell.DEEP_MIST))
                .findFirst().orElseThrow().toStack();
        reader.setItemInHand(InteractionHand.MAIN_HAND, book);
        reader.gameMode.useItem(reader, reader.level(), book, InteractionHand.MAIN_HAND);
        var grant = "mushoku spell learn @s water_deep_mist";
        reader.getServer().getCommands().performPrefixedCommand(reader.createCommandSourceStack().withPermission(1), grant);
        h.assertTrue(PlayerSpells.current(reader).known().isEmpty(), "Reading or permission 1 granted Deep Mist");

        ManaCapGameTests.run(reader, grant);
        h.assertTrue(Spell.DEEP_MIST.equals(PlayerSpells.current(reader).selected()), "No selection after the first grant");
        PlayerChants.start(reader);
        h.assertTrue(!PlayerChants.active(reader) && reader.getData(PlayerMana.MANA) == 10 && PlayerMana.cap(reader) == 10,
                "A grant must not pay the 15-point cost or raise the default cap");
        ManaCapGameTests.run(reader, "mushoku mana max @s 15");
        ManaCapGameTests.run(reader, "mushoku mana fill @s");
        PlayerChants.start(reader);
        advance(reader, 160);
        h.assertTrue(DeepMistField.current(reader).size() == 1 && reader.getData(PlayerMana.MANA) == 0
                && PlayerSpells.current(reader).practice(Spell.School.WATER) == 1
                && reader.getMainHandItem().is(book.getItem()) && book.getCount() == 1,
                "Expected one paid mist and one intact book");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void personalViewPacketRoundTrip(GameTestHelper h) {
        var sample = new SpellUiPackets.View(com.azhi.mushoku.magic.core.SpellView.of(SpellData.catalog(), SpellProgress.LEGACY));
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            SpellUiPackets.View.CODEC.encode(buf, sample);
            h.assertTrue(sample.equals(SpellUiPackets.View.CODEC.decode(buf)) && !buf.isReadable(), "Personal view wire round trip");
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void learningAndInheritance(GameTestHelper h) {
        var a = player(h);
        var b = player(h);
        PlayerChants.start(a);
        h.assertTrue(!PlayerChants.active(a), "Fresh player started a chant");
        ManaCapGameTests.run(a, "mushoku spell learn @s water_waterball");
        h.assertTrue(PlayerSpells.current(a).equals(SpellProgress.LEGACY) && PlayerSpells.current(b).equals(SpellProgress.EMPTY),
                "Grant must affect only the target");
        ManaCapGameTests.run(a, "mushoku spell learn @s " + SpellTestContent.WIND);
        PlayerSpells.editBar(a, ResourceLocation.parse(SpellTestContent.WIND), true);
        PlayerSpells.select(a, Optional.of(ResourceLocation.parse(SpellTestContent.WIND)));
        PlayerChants.start(a);
        PlayerSpells.select(a, Optional.empty());
        advance(a, 19);
        h.assertTrue(a.getData(PlayerMana.MANA) == 10 && PlayerChants.active(a), "Wind finished early");
        advance(a, 2);
        var progress = PlayerSpells.current(a);
        h.assertTrue(progress.selected().equals(SpellTestContent.WIND) && progress.practice(Spell.School.WIND) == 1
                && a.getData(PlayerMana.MANA) == 7 && PlayerSpells.current(b).practice(Spell.School.WIND) == 0, "Locked wind failed to settle exactly once");
        PlayerSpells.select(a, Optional.of(ResourceLocation.parse("sample:missing")));
        h.assertTrue(progress.equals(PlayerSpells.current(a)), "Invalid request changed selection");
        var unknown = new SpellProgress(Map.of("gone:spell", new SpellProgress.Practice(Spell.School.WATER, 23)), "gone:spell");
        for (var sample : List.of(progress, SpellProgress.EMPTY, unknown)) {
            var nbt = PlayerSpells.CODEC.encodeStart(NbtOps.INSTANCE, sample).getOrThrow();
            h.assertTrue(PlayerSpells.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow().equals(sample), "NBT round trip: " + nbt);
        }
        var clone = player(h);
        clone.restoreFrom(a, false);
        h.assertTrue(progress.equals(PlayerSpells.current(clone)) && clone.getData(PlayerMana.MANA) == 10, "Death inheritance");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void legacyLoadAndInitializedEmpty(GameTestHelper h) {
        for (boolean legacy : List.of(false, true)) {
            var first = player(h);
            PlayerMana.setCap(first, 125);
            PlayerMana.set(first, 37);
            if (!legacy) PlayerSpells.login(new PlayerEvent.PlayerLoggedInEvent(first));
            CompoundTag saved = first.saveWithoutId(new CompoundTag());
            for (int login = 0; login < 2; login++) {
                var next = player(h);
                next.load(saved);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new PlayerEvent.LoadFromFile(next, new java.io.File("."), next.getStringUUID()));
                PlayerSpells.login(new PlayerEvent.PlayerLoggedInEvent(next));
                h.assertTrue(PlayerSpells.current(next).equals(SpellProgress.EMPTY)
                        && PlayerMana.cap(next) == 125 && next.getData(PlayerMana.MANA) == 37, "Migration on login " + login + " legacy=" + legacy);
                saved = next.saveWithoutId(new CompoundTag());
            }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void savedGrantAndPracticeSurviveRelog(GameTestHelper h) {
        var first = player(h);
        ManaCapGameTests.run(first, "mushoku spell learn @s water_waterball");
        var before = PlayerSpells.current(first).recordCast(SpellData.catalog().find(Spell.WATER));
        first.setData(PlayerSpells.KNOWN, before);
        var next = player(h);
        next.load(first.saveWithoutId(new CompoundTag()));
        PlayerSpells.login(new PlayerEvent.PlayerLoggedInEvent(next));
        h.assertTrue(PlayerSpells.current(next).equals(before), "Login changed saved grants or practice");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void movingAndSwappingBothHandsKeepsOneContinuousCast(GameTestHelper h) {
        var caster = player(h);
        SpellTestContent.prepareCaster(caster);
        SpellCommands.grant(caster, SpellData.catalog().find(Spell.WATER));
        PlayerMana.set(caster, 37);
        PlayerChants.start(caster);
        for (int tick = 0; tick < 100; tick++) {
            boolean airborne = tick % 20 < 9;
            caster.setOnGround(!airborne);
            caster.setSprinting(tick < 45);
            caster.setShiftKeyDown(tick >= 45 && tick < 80);
            caster.setDeltaMovement(.16, airborne ? .42 - .09 * (tick % 20) : 0, 0);
            caster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tick < 50 ? Items.BOW : Items.SHIELD));
            caster.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(tick < 50 ? Items.SHIELD : Items.CROSSBOW));
            h.assertTrue(PlayerChants.active(caster) && caster.getData(PlayerMana.MANA) == 37, "Lost cast at " + tick);
            advance(caster, 1);
        }
        advance(caster, 10);
        h.assertTrue(!PlayerChants.active(caster) && caster.getData(PlayerMana.MANA) == 33
                && PlayerSpells.current(caster).practice(Spell.School.WATER) == 1, "Cast did not settle once");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void interruptedChantsNeverSettle(GameTestHelper h) {
        var p = player(h);
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.WATER));
        List<Runnable> endings = List.of(() -> PlayerChants.interrupt(p), () -> PlayerMana.set(p, 0),
                () -> PlayerChants.death(new LivingDeathEvent(p, p.damageSources().generic())),
                () -> PlayerChants.logout(new PlayerEvent.PlayerLoggedOutEvent(p)),
                () -> PlayerChants.dimensionChanged(new PlayerEvent.PlayerChangedDimensionEvent(p, p.level().dimension(), net.minecraft.world.level.Level.NETHER)));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        for (var end : endings) {
            PlayerMana.set(p, 37);
            PlayerChants.start(p);
            advance(p, 99);
            end.run();
            int balance = p.getData(PlayerMana.MANA);
            advance(p, 2);
            h.assertTrue(!PlayerChants.active(p) && PlayerSpells.current(p).practice(Spell.School.WATER) == 0
                    && p.getData(PlayerMana.MANA) == balance, "Interrupted cast settled");
        }
        h.succeed();
    }

    // GameTest guarantees entity ticking only in chunks intersecting its template.
    // The old 3x3 arena could leave the target three blocks south outside the entity index.
    private static BlockPos waterLane(GameTestHelper h) {
        var origin = h.absolutePos(new BlockPos(1, 12, 1));
        for (int distance : new int[]{0, 3, (int) WaterBallFlight.RANGE}) {
            var pos = origin.above().south(distance);
            h.assertTrue(h.getBounds().contains(Vec3.atCenterOf(pos)) && h.getLevel().isPositionEntityTicking(pos),
                    "Water Ball lane outside the ticking template at distance " + distance + ": " + pos);
        }
        return origin;
    }

    @GameTest(template = "gametest_exodus")
    public static void shieldBlockCountsOnce(GameTestHelper h) {
        var p = player(h);
        p.setPos(Vec3.atBottomCenterOf(waterLane(h)));
        p.setYRot(0); p.setXRot(0);
        var target = EntityType.ZOMBIE.create(h.getLevel());
        target.setPos(p.position().add(0, 0, 3));
        target.setNoAi(true); target.setNoGravity(true);
        target.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
        target.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        h.assertTrue(h.getLevel().addFreshEntity(target) && h.getLevel().getEntity(target.getId()) == target,
                "Shield target absent from entity index at " + target.blockPosition());
        target.startUsingItem(InteractionHand.MAIN_HAND);
        for (int i = 0; i < 6; i++) target.tick();
        target.setYRot(180); target.setYHeadRot(180);
        h.assertTrue(target.isBlocking(), "Shield not raised");
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.WATER));
        PlayerChants.start(p);
        advance(p, 101);
        var balls = h.getLevel().getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(3), b -> b.getOwner() == p);
        h.assertTrue(balls.size() == 1, "Missing water ball");
        var ball = balls.getFirst();
        for (int i = 0; i < 6 && !ball.isRemoved(); i++) ball.tick();
        h.assertTrue(ball.isRemoved() && target.getHealth() == target.getMaxHealth() && p.getData(PlayerMana.MANA) == 96
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Blocked shot did not settle exactly once");
        target.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void hitMissAndWallEachSettleOnce(GameTestHelper h) {
        var p = player(h);
        var level = h.getLevel();
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.WATER));
        PlayerMana.set(p, 37);
        var origin = waterLane(h);
        for (int stage = 0; stage < 3; stage++) {
            p.setPos(Vec3.atBottomCenterOf(origin));
            p.setYRot(0); p.setYHeadRot(0); p.setXRot(0);
            var pig = EntityType.PIG.create(level);
            if (stage == 1) {
                pig.setPos(p.position().add(0, 1, 3));
                h.assertTrue(level.addFreshEntity(pig) && level.getEntity(pig.getId()) == pig,
                        "Water Ball target absent from entity index at " + pig.blockPosition());
            }
            if (stage == 2) {
                p.setPos(p.position().add(0, 0, 0.45));
                level.setBlockAndUpdate(origin.above().south(), Blocks.STONE.defaultBlockState());
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var release = CastAnchor.hand(p, 1, 1);
            PlayerChants.start(p);
            advance(p, 95);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            advance(p, 4);
            h.assertTrue(release.equals(CastAnchor.hand(p, 1, 1)), "Held items moved the origin");
            h.assertTrue(p.getData(PlayerMana.MANA) == 37 - 4 * stage, "Early debit");
            advance(p, 2);
            var balls = level.getEntitiesOfClass(WaterBallEntity.class, new AABB(origin).inflate(3), b -> b.getOwner() == p);
            h.assertTrue(balls.size() == (stage == 2 ? 0 : 1), "Spawn count " + balls.size() + " stage " + stage);
            for (var ball : balls) {
                var start = ball.position();
                for (int i = 0; i < 27 && !ball.isRemoved(); i++) ball.tick();
                // The palm is ahead of the eye. A full-range miss can finish in the next cell.
                if (stage == 0) {
                    h.assertTrue(ball.isRemoved() && Math.abs(start.distanceTo(ball.position()) - WaterBallFlight.RANGE) < 1e-6,
                            "Miss did not fly the full range from the palm");
                    h.assertTrue(h.getBounds().contains(ball.position()) && level.isPositionEntityTicking(ball.blockPosition()),
                            "Water Ball miss ended outside the ticking template at " + ball.position());
                }
            }
            if (stage == 1) h.assertTrue(pig.getHealth() == 4, "Pig not hit");
            pig.discard();
            h.assertTrue(p.getData(PlayerMana.MANA) == 33 - 4 * stage && PlayerSpells.current(p).practice(Spell.School.WATER) == stage + 1, "Duplicate or missing settlement");
        }
        level.removeBlock(origin.above().south(), false);
        h.succeed();
    }
}

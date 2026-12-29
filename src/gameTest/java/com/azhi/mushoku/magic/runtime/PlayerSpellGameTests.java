package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellCatalog;
import com.azhi.mushoku.magic.core.SpellProgress;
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

    private static void readBook(ServerPlayer player, ItemStack book, String spell) {
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        player.gameMode.useItem(player, player.level(), book, InteractionHand.MAIN_HAND);
        PlayerSpells.learnFromBook(player, InteractionHand.MAIN_HAND, ResourceLocation.parse(spell));
    }

    private static void advance(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    private record TextbookSample(String id, Spell.School school,
                                  net.neoforged.neoforge.registries.DeferredItem<SpellBook> item,
                                  net.minecraft.world.item.Item dye) {}

    @GameTest(template = "gametest_empty")
    public static void textbookLearnsEachWaterChapterAndRejectsWind(GameTestHelper h) {
        var reader = player(h);
        var hand = InteractionHand.OFF_HAND;
        reader.setItemInHand(hand, ModItems.WATER_BOOK.toStack());
        var additional = ResourceLocation.parse("mushoku_tensei_reborn:waterball_test_chapter");
        h.assertTrue(PlayerSpells.learnFromBook(reader, hand, additional) == SpellUiPackets.Outcome.LEARNED, "Second water chapter unavailable");
        h.assertTrue(PlayerSpells.learnFromBook(reader, hand, ResourceLocation.parse(Spell.WATER)) == SpellUiPackets.Outcome.LEARNED, "Original chapter unavailable");
        var progress = PlayerSpells.current(reader);
        h.assertTrue(progress.known().size() == 2 && additional.toString().equals(progress.selected()), "Learning changed the selected chapter");
        h.assertTrue(PlayerSpells.learnFromBook(reader, hand, ResourceLocation.parse(SpellTestContent.WIND)) == SpellUiPackets.Outcome.WRONG_BOOK, "Water textbook taught wind");
        h.assertTrue(PlayerSpells.learnFromBook(reader, hand, ResourceLocation.parse("test:removed")) == SpellUiPackets.Outcome.UNAVAILABLE, "Accepted removed definition");
        h.assertTrue(progress.equals(PlayerSpells.current(reader)), "Rejected request changed the reader's progress");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void creativeTabContainsRegisteredModItems(GameTestHelper h) {
        var level = h.getLevel();
        var tab = ModCreativeTabs.MAIN.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess()));
        var displayed = tab.getDisplayItems().stream().map(ItemStack::getItem).toList();
        h.assertTrue(tab.getIconItem().is(ModItems.WATER_BOOK.get()), "Creative tab icon");
        h.assertTrue(displayed.size() == ModItems.ITEMS.getEntries().size()
                && ModItems.ITEMS.getEntries().stream().allMatch(item -> displayed.contains(item.get())), "Creative tab contents");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void allSchoolTextbooksHaveRecipesAndSchoolIdentity(GameTestHelper h) {
        var level = h.getLevel();
        var samples = List.of(
                new TextbookSample("barrier", Spell.School.BARRIER, ModItems.BARRIER_BOOK, Items.PURPLE_DYE),
                new TextbookSample("fire", Spell.School.FIRE, ModItems.FIRE_BOOK, Items.RED_DYE),
                new TextbookSample("wind", Spell.School.WIND, ModItems.WIND_BOOK, Items.WHITE_DYE),
                new TextbookSample("earth", Spell.School.EARTH, ModItems.EARTH_BOOK, Items.BROWN_DYE),
                new TextbookSample("healing", Spell.School.HEALING, ModItems.HEALING_BOOK, Items.PINK_DYE),
                new TextbookSample("detoxification", Spell.School.DETOXIFICATION, ModItems.DETOXIFICATION_BOOK, Items.GREEN_DYE));
        for (var sample : samples) {
            var stack = sample.item().toStack();
            h.assertTrue(stack.getItem() instanceof SpellBook book && book.school() == sample.school(),
                    "Wrong school on " + sample.id() + " textbook");
            var key = ResourceLocation.parse("mushoku_tensei_reborn:spell_book_" + sample.id());
            var recipe = level.getRecipeManager().byKey(key).orElseThrow().value();
            var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1,
                    List.of(new ItemStack(Items.BOOK), new ItemStack(sample.dye())));
            h.assertTrue(recipe instanceof net.minecraft.world.item.crafting.CraftingRecipe crafting
                    && crafting.matches(input, level)
                    && crafting.assemble(input, level.registryAccess()).is(sample.item().get()),
                    "Recipe failed for " + sample.id() + " textbook");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void bookClickRechecksTheHeldBookAndReader(GameTestHelper h) {
        var a = player(h);
        var b = player(h);
        var book = ModItems.WATER_BOOK.toStack();
        var id = ResourceLocation.parse(Spell.WATER);
        var hand = InteractionHand.OFF_HAND;
        PlayerMana.set(a, 0);
        a.setItemInHand(hand, book);
        a.gameMode.useItem(a, a.level(), book, hand);
        h.assertTrue(PlayerSpells.current(a).equals(SpellProgress.EMPTY), "Opening the reader learned a spell");
        h.assertTrue(PlayerSpells.learnFromBook(a, InteractionHand.MAIN_HAND, id) == SpellUiPackets.Outcome.WRONG_BOOK, "Accepted wrong hand");
        a.setItemInHand(hand, ItemStack.EMPTY);
        h.assertTrue(PlayerSpells.learnFromBook(a, hand, id) == SpellUiPackets.Outcome.WRONG_BOOK, "Accepted a removed book");
        a.setItemInHand(hand, book);
        h.assertTrue(PlayerSpells.learnFromBook(a, hand, id) == SpellUiPackets.Outcome.LEARNED, "First click failed");
        h.assertTrue(PlayerSpells.learnFromBook(a, hand, id) == SpellUiPackets.Outcome.ALREADY_KNOWN, "Duplicate learned twice");
        h.assertTrue(a.getData(PlayerMana.MANA) == 0 && a.getItemInHand(hand) == book, "Learning cost mana or the book");
        a.setItemInHand(hand, ItemStack.EMPTY);
        b.setItemInHand(hand, book);
        h.assertTrue(PlayerSpells.current(b).equals(SpellProgress.EMPTY), "Book transferred the owner's progress");
        h.assertTrue(PlayerSpells.learnFromBook(b, hand, id) == SpellUiPackets.Outcome.LEARNED, "Second reader failed");
        h.assertTrue(PlayerSpells.current(a).equals(SpellProgress.LEGACY) && PlayerSpells.current(b).equals(SpellProgress.LEGACY), "Unexpected practice or selection");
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
        var book = ModItems.WATER_BOOK.toStack();
        PlayerChants.start(a);
        h.assertTrue(!PlayerChants.active(a), "Fresh player started a chant");
        readBook(a, book, Spell.WATER);
        readBook(a, book, Spell.WATER);
        a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        readBook(b, book, Spell.WATER);
        h.assertTrue(b.getMainHandItem() == book && book.getCount() == 1, "Book consumed or replaced");
        h.assertTrue(PlayerSpells.current(a).equals(SpellProgress.LEGACY) && PlayerSpells.current(b).equals(SpellProgress.LEGACY), "Independent learning failed");
        readBook(a, new ItemStack(BuiltInRegistries.ITEM.get(SpellTestContent.BOOK)), SpellTestContent.WIND);
        PlayerSpells.editBar(a, ResourceLocation.parse(SpellTestContent.WIND), true);
        PlayerSpells.select(a, Optional.of(ResourceLocation.parse(SpellTestContent.WIND)));
        PlayerChants.start(a);
        PlayerSpells.select(a, Optional.empty());
        advance(a, 19);
        h.assertTrue(a.getData(PlayerMana.MANA) == 100 && PlayerChants.active(a), "Wind finished early");
        advance(a, 2);
        var progress = PlayerSpells.current(a);
        h.assertTrue(progress.selected().equals(SpellTestContent.WIND) && progress.practice(Spell.School.WIND) == 1
                && a.getData(PlayerMana.MANA) == 97 && PlayerSpells.current(b).practice(Spell.School.WIND) == 0, "Locked wind failed to settle exactly once");
        PlayerSpells.select(a, Optional.of(ResourceLocation.parse("sample:missing")));
        h.assertTrue(progress.equals(PlayerSpells.current(a)), "Invalid request changed selection");
        var unknown = new SpellProgress(Map.of("gone:spell", new SpellProgress.Practice(Spell.School.WATER, 23)), "gone:spell");
        for (var sample : List.of(progress, SpellProgress.EMPTY, unknown)) {
            var nbt = PlayerSpells.CODEC.encodeStart(NbtOps.INSTANCE, sample).getOrThrow();
            h.assertTrue(PlayerSpells.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow().equals(sample), "NBT round trip: " + nbt);
        }
        var clone = player(h);
        clone.restoreFrom(a, false);
        h.assertTrue(progress.equals(PlayerSpells.current(clone)) && clone.getData(PlayerMana.MANA) == 100, "Death inheritance");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void legacyLoadAndInitializedEmpty(GameTestHelper h) {
        for (boolean legacy : List.of(false, true)) {
            var first = player(h);
            PlayerMana.set(first, 37);
            if (!legacy) PlayerSpells.login(new PlayerEvent.PlayerLoggedInEvent(first));
            CompoundTag saved = first.saveWithoutId(new CompoundTag());
            for (int login = 0; login < 2; login++) {
                var next = player(h);
                next.load(saved);
                PlayerSpells.loaded(new PlayerEvent.LoadFromFile(next, new java.io.File("."), next.getStringUUID()));
                PlayerSpells.login(new PlayerEvent.PlayerLoggedInEvent(next));
                h.assertTrue(PlayerSpells.current(next).equals(legacy ? SpellProgress.LEGACY : SpellProgress.EMPTY)
                        && next.getData(PlayerMana.MANA) == 37, "Migration on login " + login + " legacy=" + legacy);
                saved = next.saveWithoutId(new CompoundTag());
            }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void higherRankStillRequiresReading(GameTestHelper h) {
        Spell water = SpellData.catalog().find(Spell.WATER);
        Spell high = new Spell("test:advanced", "test.advanced", Spell.School.WATER, Spell.Rank.ADVANCED, 1, 5, 0, "chant", water.effect());
        var catalog = new SpellCatalog(List.of(water, high), Map.of(new Spell.Cell(high.school(), high.rank()), 3L));
        for (long count : List.of(2L, 3L, 4L)) {
            var p = player(h);
            var known = new SpellProgress(Map.of(water.id(), new SpellProgress.Practice(water.school(), count),
                    SpellTestContent.WIND, new SpellProgress.Practice(Spell.School.WIND, 99)), water.id());
            p.setData(PlayerSpells.KNOWN, known);
            h.assertTrue(known.title(high.school(), catalog).orElseThrow() == Spell.Rank.BEGINNER, "Practice alone changed title");
            PlayerSpells.read(p, high.school(), high.id(), catalog);
            var result = p.getData(PlayerSpells.KNOWN);
            h.assertTrue(result.knows(high) == (count >= 3), "Wrong threshold at " + count);
            h.assertTrue(result.title(high.school(), catalog).orElseThrow() == (count < 3 ? water.rank() : high.rank()), "Wrong title");
            PlayerSpells.read(p, high.school(), high.id(), catalog);
            h.assertTrue(p.getData(PlayerSpells.KNOWN).equals(result) && result.practice(high.school()) == count, "Repeat counted");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void movingAndSwappingBothHandsKeepsOneContinuousCast(GameTestHelper h) {
        var caster = player(h);
        readBook(caster, ModItems.WATER_BOOK.toStack(), Spell.WATER);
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
        h.assertTrue(!PlayerChants.active(caster) && caster.getData(PlayerMana.MANA) == 36
                && PlayerSpells.current(caster).practice(Spell.School.WATER) == 1, "Cast did not settle once");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void interruptedChantsNeverSettle(GameTestHelper h) {
        var p = player(h);
        readBook(p, ModItems.WATER_BOOK.toStack(), Spell.WATER);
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

    @GameTest(template = "gametest_empty")
    public static void shieldBlockCountsOnce(GameTestHelper h) {
        var p = player(h);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 14, 1))));
        p.setYRot(0); p.setXRot(0);
        var target = EntityType.ZOMBIE.create(h.getLevel());
        target.setPos(p.position().add(0, 0, 3));
        target.setNoAi(true); target.setNoGravity(true);
        target.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
        target.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        h.getLevel().addFreshEntity(target);
        target.startUsingItem(InteractionHand.MAIN_HAND);
        for (int i = 0; i < 6; i++) target.tick();
        target.setYRot(180); target.setYHeadRot(180);
        h.assertTrue(target.isBlocking(), "Shield not raised");
        readBook(p, ModItems.WATER_BOOK.toStack(), Spell.WATER);
        PlayerChants.start(p);
        advance(p, 101);
        var balls = h.getLevel().getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(3), b -> b.getOwner() == p);
        h.assertTrue(balls.size() == 1, "Missing water ball");
        var ball = balls.getFirst();
        for (int i = 0; i < 6 && !ball.isRemoved(); i++) ball.tick();
        h.assertTrue(ball.isRemoved() && target.getHealth() == target.getMaxHealth() && p.getData(PlayerMana.MANA) == 99
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Blocked shot did not settle exactly once");
        target.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void shapelessPrimer(GameTestHelper h) {
        var recipe = h.getLevel().getRecipeManager().byKey(ResourceLocation.parse("mushoku_tensei_reborn:spell_book_water")).orElseThrow().value();
        var crafting = (net.minecraft.world.item.crafting.CraftingRecipe) recipe;
        var plain = new ItemStack(net.minecraft.world.item.Items.BOOK);
        var dye = new ItemStack(net.minecraft.world.item.Items.LIGHT_BLUE_DYE);
        for (var grid : List.of(List.of(plain, dye), List.of(dye, plain))) {
            var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, grid);
            var result = crafting.assemble(input, h.getLevel().registryAccess());
            h.assertTrue(crafting.matches(input, h.getLevel()) && result.is(ModItems.WATER_BOOK.get()) && result.getCount() == 1, "Shapeless result");
        }
        for (var wrongDye : List.of(net.minecraft.world.item.Items.BLUE_DYE, net.minecraft.world.item.Items.RED_DYE)) {
            var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(plain, new ItemStack(wrongDye)));
            h.assertTrue(!crafting.matches(input, h.getLevel()), "Unexpected dye accepted: " + wrongDye);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void hitMissAndWallEachSettleOnce(GameTestHelper h) {
        var p = player(h);
        var level = h.getLevel();
        readBook(p, ModItems.WATER_BOOK.toStack(), Spell.WATER);
        PlayerMana.set(p, 37);
        var origin = h.absolutePos(new BlockPos(1, 12, 1));
        for (int stage = 0; stage < 3; stage++) {
            p.setPos(Vec3.atBottomCenterOf(origin));
            p.setYRot(0); p.setYHeadRot(0); p.setXRot(0);
            var pig = EntityType.PIG.create(level);
            if (stage == 1) {
                pig.setPos(p.position().add(0, 1, 3));
                level.addFreshEntity(pig);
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
            h.assertTrue(p.getData(PlayerMana.MANA) == 37 - stage, "Early debit");
            advance(p, 2);
            var balls = level.getEntitiesOfClass(WaterBallEntity.class, new AABB(origin).inflate(3), b -> b.getOwner() == p);
            h.assertTrue(balls.size() == (stage == 2 ? 0 : 1), "Spawn count " + balls.size() + " stage " + stage);
            for (var ball : balls) for (int i = 0; i < 27 && !ball.isRemoved(); i++) ball.tick();
            if (stage == 1) h.assertTrue(pig.getHealth() == 4, "Pig not hit");
            pig.discard();
            h.assertTrue(p.getData(PlayerMana.MANA) == 36 - stage && PlayerSpells.current(p).practice(Spell.School.WATER) == stage + 1, "Duplicate or missing settlement");
        }
        level.removeBlock(origin.above().south(), false);
        h.succeed();
    }
}

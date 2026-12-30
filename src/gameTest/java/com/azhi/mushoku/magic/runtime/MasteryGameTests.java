package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import io.netty.buffer.Unpooled;
import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.core.Spell.School.*;
import static com.azhi.mushoku.magic.runtime.ManaCapGameTests.player;
import static com.azhi.mushoku.magic.runtime.ManaCapGameTests.run;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class MasteryGameTests {
    private static final String ATTACHMENT = "mushoku_tensei_reborn:known_spells";

    private static CompoundTag oldEntry(String school, long count) {
        var entry = new CompoundTag();
        entry.putString("school", school);
        entry.putLong("casts", count);
        return entry;
    }

    private static ServerPlayer load(GameTestHelper h, CompoundTag saved) {
        var p = player(h, "Returning");
        p.load(saved);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new PlayerEvent.LoadFromFile(p, new File("."), p.getStringUUID()));
        PlayerSpells.login(new PlayerEvent.PlayerLoggedInEvent(p));
        return p;
    }

    @GameTest(template = "gametest_empty")
    public static void legacyPlayerMigratesOnceUsingSavedSchools(GameTestHelper h) {
        var first = player(h, "Legacy");
        first.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY);
        var saved = first.saveWithoutId(new CompoundTag());
        var known = new CompoundTag();
        known.put(Spell.WATER, oldEntry("water", 14));
        known.put(Spell.DEEP_MIST, oldEntry("water", 6));
        known.put("gone:removed", oldEntry("wind", 7));
        known.put(Spell.BURNING_PLACE, oldEntry("earth", 9)); // definition changed school
        var legacy = new CompoundTag();
        legacy.put("known", known);
        legacy.putString("selected", Spell.DEEP_MIST);
        saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).put(ATTACHMENT, legacy);
        for (int login = 0; login < 2; login++) {
            var p = load(h, saved);
            var progress = PlayerSpells.current(p);
            h.assertTrue(Spell.DEEP_MIST.equals(progress.selected()) && progress.known().size() == 4
                    && progress.knows(SpellData.catalog().find(Spell.WATER)), "Lost learning or selection on login " + login);
            h.assertTrue(progress.mastery(WATER).equals(new ChantMastery(20, 0, 0))
                    && progress.practice(WIND) == 7 && progress.practice(EARTH) == 9 && progress.practice(FIRE) == 0
                    && !progress.knows(SpellData.catalog().find(Spell.BURNING_PLACE)), "Regrouped under live school: " + progress);
            var plan = ChantPlan.forCaster(Spell.Rank.INTERMEDIATE, progress.mastery(WATER));
            h.assertTrue(!plan.canShorten() && !plan.canSilence(), "Legacy 20 casts unlocked a shorter mode");
            saved = p.saveWithoutId(new CompoundTag());
            var data = saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).getCompound(ATTACHMENT);
            h.assertTrue(!data.contains("known") && data.getCompound("learned").getString(Spell.WATER).equals("water")
                    && data.getCompound("mastery").getCompound("water").getLong("full") == 20, "Unexpected save format " + data);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void allThreeCountersSurviveRespawnDimensionAndLoginAndReachThePersonalView(GameTestHelper h) {
        var original = player(h, "Learner");
        var expected = SpellProgress.LEGACY.withMastery(WATER, new ChantMastery(THRESHOLD + 2, THRESHOLD + 3, THRESHOLD + 4))
                .withMastery(WIND, new ChantMastery(17, 0, 0))
                .withMastery(SUMMONING, new ChantMastery(Long.MAX_VALUE, 1, 0));
        original.setData(PlayerSpells.KNOWN, expected);
        var clone = player(h, "Clone");
        clone.restoreFrom(original, false);
        PlayerSpells.respawn(new PlayerEvent.PlayerRespawnEvent(clone, false));
        PlayerChants.dimensionChanged(new PlayerEvent.PlayerChangedDimensionEvent(clone, clone.level().dimension(), Level.NETHER));
        var actual = PlayerSpells.current(load(h, clone.saveWithoutId(new CompoundTag())));
        h.assertTrue(expected.equals(actual), "Lost progress after respawn, dimension event or login: " + actual);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var packet = new SpellUiPackets.View(SpellView.of(SpellData.catalog(), actual));
            SpellUiPackets.View.CODEC.encode(buf, packet);
            var decoded = SpellUiPackets.View.CODEC.decode(buf);
            var ball = decoded.data().find(Spell.WATER).orElseThrow();
            h.assertTrue(decoded.equals(packet) && !buf.isReadable() && ball.chantTicks() == 5 && ball.recoveryTicks() == 10
                    && decoded.data().practice(WATER).mastery().equals(expected.mastery(WATER)), "Bad personal totals or timing");
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void spellBarMigrationEditingAndEmptySaveRoundTrip(GameTestHelper h) {
        var catalog = SpellData.catalog();
        var p = player(h, "Bar");
        var water = ResourceLocation.parse(Spell.WATER);
        var mist = ResourceLocation.parse(Spell.DEEP_MIST);
        p.setData(PlayerSpells.KNOWN, SpellProgress.LEGACY.grant(catalog.find(Spell.DEEP_MIST), catalog));
        PlayerSpells.select(p, Optional.of(mist));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.BLIZZARD), true);
        h.assertTrue(PlayerSpells.current(p).bar().equals(List.of(Spell.WATER))
                && Spell.WATER.equals(PlayerSpells.current(p).selected()), "Selected outside bar or added unlearned spell");
        var old = p.saveWithoutId(new CompoundTag());
        old.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).getCompound(ATTACHMENT).remove("bar");
        p = load(h, old);
        h.assertTrue(PlayerSpells.current(p).bar().size() == 2 && Spell.WATER.equals(PlayerSpells.current(p).selected()),
                "Missing bar on pre-upgrade save");
        PlayerChants.start(p);
        PlayerSpells.editBar(p, water, false);
        h.assertTrue(PlayerChants.active(p) && PlayerSpells.current(p).bar().size() == 2, "Edited mid-chant");
        PlayerChants.interrupt(p, false);
        PlayerSpells.editBar(p, water, false);
        PlayerSpells.editBar(p, mist, false);
        p = load(h, p.saveWithoutId(new CompoundTag()));
        PlayerSpells.select(p, Optional.empty());
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p) && PlayerSpells.current(p).selected() == null
                && PlayerSpells.current(p).bar().isEmpty() && PlayerSpells.current(p).known().size() == 2, "Empty bar refilled");
        PlayerSpells.editBar(p, water, true);
        PlayerSpells.editBar(p, mist, true);
        PlayerSpells.editBar(p, mist, true);
        var clone = player(h, "BarClone");
        clone.restoreFrom(p, false);
        var saved = PlayerSpells.current(load(h, clone.saveWithoutId(new CompoundTag())));
        h.assertTrue(saved.bar().equals(List.of(Spell.WATER, Spell.DEEP_MIST))
                && Spell.WATER.equals(saved.selected()), "Edited order did not persist");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var edit = new SpellUiPackets.EditBar(mist, false);
            var cd = new SpellUiPackets.Cooldown(mist, 100, 20);
            var view = new SpellUiPackets.View(SpellView.of(catalog, saved));
            SpellUiPackets.EditBar.CODEC.encode(buf, edit);
            SpellUiPackets.Cooldown.CODEC.encode(buf, cd);
            SpellUiPackets.View.CODEC.encode(buf, view);
            h.assertTrue(edit.equals(SpellUiPackets.EditBar.CODEC.decode(buf))
                    && cd.equals(SpellUiPackets.Cooldown.CODEC.decode(buf))
                    && view.equals(SpellUiPackets.View.CODEC.decode(buf)) && !buf.isReadable()
                    && view.data().bar().equals(saved.bar()), "Bar payloads changed in transit");
            h.assertTrue(cd.fraction(79) == 1 && cd.fraction(90) == 0.5f && cd.fraction(100) == 0,
                    "Cooldown bar must drain until the deadline");
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void operatorCanEditOneStageOrOneSchoolWithoutGrantingSpells(GameTestHelper h) {
        var p = player(h, "Trainer");
        for (var school : Spell.School.values()) {
            var id = school.name().toLowerCase(Locale.ROOT);
            run(p, "mushoku mastery set @s " + id + " all 20");
            h.assertTrue(PlayerSpells.current(p).mastery(school).equals(new ChantMastery(20, 20, 20)), "set all " + id);
        }
        run(p, "mushoku mastery set @s water full 41");
        run(p, "mushoku mastery set @s water shortened 25");
        run(p, "mushoku mastery set @s water silent 3");
        run(p, "mushoku mastery set @s water full -1");
        run(p, "mushoku mastery reset @s wind");
        var lines = run(p, "mushoku mastery get @s water");
        var progress = PlayerSpells.current(p);
        h.assertTrue(lines.size() == 1 && lines.getFirst().contains("Trainer") && lines.getFirst().contains("69")
                && lines.getFirst().contains("41") && lines.getFirst().contains("25")
                && lines.getFirst().contains(Long.toString(THRESHOLD)), "Missing command feedback: " + lines);
        h.assertTrue(progress.known().isEmpty() && progress.mastery(WATER).equals(new ChantMastery(41, 25, 3))
                && progress.mastery(WIND).equals(ChantMastery.EMPTY) && progress.practice(FIRE) == 60, "Invalid edit " + progress);
        h.assertTrue(PlayerSpells.current(player(h, "Other")).equals(SpellProgress.EMPTY), "Shared mastery between players");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void loweringShorteningRelocksSilentCastsWithoutErasingProgress(GameTestHelper h) {
        var p = player(h, "Relearn");
        p.setData(PlayerSpells.KNOWN, SpellProgress.LEGACY);
        run(p, "mushoku mastery set @s water all " + THRESHOLD);
        run(p, "mushoku mastery set @s water shortened " + (THRESHOLD - 1));
        var lowered = PlayerSpells.current(p);
        var view = SpellView.of(SpellData.catalog(), lowered);
        var mastery = view.practice(WATER).mastery();
        h.assertTrue(mastery.equals(new ChantMastery(THRESHOLD, THRESHOLD - 1, THRESHOLD)) && mastery.training() == ChantMode.SHORTENED
                && view.find(Spell.WATER).orElseThrow().chantTicks() == 100, "Invalid suspended stage");
        PlayerChants.start(p);
        for (int i = 0; i < 5; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(PlayerChants.active(p), "Silent cast still automatic");
        PlayerChants.interrupt(p, true);
        h.assertTrue(!PlayerChants.busy(p) && p.getData(PlayerMana.MANA) == 10 && lowered.equals(PlayerSpells.current(p)),
                "Silent window still open");
        run(p, "mushoku mastery set @s water shortened " + THRESHOLD);
        h.assertTrue(PlayerSpells.current(p).mastery(WATER).automatic() == ChantMode.SILENT, "Silent progress lost");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void masteryRequiresPermissionTwoAndRejectsEditsWhileChanting(GameTestHelper h) {
        var p = player(h, "NoEdit");
        var commands = p.getServer().getCommands();
        var mastery = commands.getDispatcher().getRoot().getChild("mushoku").getChild("mastery");
        var source = p.createCommandSourceStack();
        h.assertTrue(!mastery.canUse(source.withPermission(1)) && mastery.canUse(source.withPermission(2)), "Permission boundary");
        commands.performPrefixedCommand(source.withPermission(1), "mushoku mastery set @s water all 77");
        h.assertTrue(PlayerSpells.current(p).equals(SpellProgress.EMPTY), "Privilege bypass");
        p.setData(PlayerSpells.KNOWN, SpellProgress.LEGACY);
        run(p, "mushoku mastery set @s water full 20");
        PlayerChants.start(p);
        run(p, "mushoku mastery reset @s water");
        run(p, "mushoku mastery set @s water all 33");
        h.assertTrue(PlayerChants.active(p) && PlayerSpells.current(p).mastery(WATER).equals(new ChantMastery(20, 0, 0)),
                "Command changed an active cast");
        PlayerChants.interrupt(p, false);
        run(p, "mushoku mastery reset @s water");
        h.assertTrue(PlayerSpells.current(p).equals(SpellProgress.LEGACY), "Reset removed learning or selection");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void releasedLanceKeepsPracticeLockedUntilItLands(GameTestHelper h) {
        var p = player(h, "Landing");
        SpellTestContent.prepareCaster(p);
        var foot = new BlockPos(6, 3, 6);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(foot)));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            h.setBlock(foot.offset(x, -1, z), Blocks.STONE);
        run(p, "mushoku spell learn @s earth_lance");
        run(p, "mushoku mastery set @s earth full " + THRESHOLD);
        PlayerChants.start(p);
        for (int i = 0; i < 60; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        PlayerChants.interrupt(p, true);
        run(p, "mushoku mastery reset @s earth");
        h.assertTrue(!PlayerChants.active(p) && PlayerChants.busy(p) && PlayerSpells.current(p).practice(EARTH) == THRESHOLD,
                "Changed training before landing");
        for (int i = 0; i < 20; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(!PlayerChants.busy(p) && PlayerSpells.current(p).mastery(EARTH).equals(new ChantMastery(THRESHOLD, 1, 0)),
                "Shortened landing did not train exactly once");
        run(p, "mushoku mastery reset @s earth");
        h.assertTrue(PlayerSpells.current(p).practice(EARTH) == 0, "Cannot reset after landing");
        h.succeed();
    }
}

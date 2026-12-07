package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SpellCommandGameTests {
    @GameTest(template = "gametest_empty")
    public static void learnOneByIdOrPathThenAll(GameTestHelper h) {
        var a = ManaCapGameTests.player(h, "GrantA");
        h.assertTrue(PlayerSpells.current(a).known().isEmpty(), "Fresh player already knows spells");
        var lines = ManaCapGameTests.run(a, "mushoku spell learn @s water_cumulonimbus");
        var progress = PlayerSpells.current(a);
        h.assertTrue(progress.knows(SpellData.catalog().find(Spell.STORM)) && Spell.STORM.equals(progress.selected()),
                "Short ID did not grant and select the cumulonimbus: " + lines);
        h.assertTrue(progress.practice(Spell.School.WATER) == 0, "Grant added practice");
        h.assertTrue(progress.title(Spell.School.WATER, SpellData.catalog()).orElseThrow() == Spell.Rank.SAINT, "Title not saint");
        lines = ManaCapGameTests.run(a, "mushoku spell learn @s " + Spell.STORM);
        h.assertTrue(lines.size() == 1 && PlayerSpells.current(a).equals(progress), "Repeat grant changed progress: " + lines);
        ManaCapGameTests.run(a, "mushoku spell learn @s nonsense:spell");
        h.assertTrue(PlayerSpells.current(a).equals(progress), "Unknown spell changed progress");
        lines = ManaCapGameTests.run(a, "mushoku spell learn @s all");
        var all = PlayerSpells.current(a);
        h.assertTrue(SpellData.catalog().all().stream().allMatch(all::knows), "learn all missed a spell: " + lines);
        h.assertTrue(Spell.STORM.equals(all.selected()), "learn all changed the selection");
        var before = all;
        ManaCapGameTests.run(a, "mushoku spell learn @s all");
        h.assertTrue(PlayerSpells.current(a).equals(before), "Second learn all changed progress");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void ordinaryPlayersCannotGrant(GameTestHelper h) {
        var a = ManaCapGameTests.player(h, "GrantLow");
        var source = a.createCommandSourceStack().withPermission(0);
        a.getServer().getCommands().performPrefixedCommand(source, "mushoku spell learn @s all");
        h.assertTrue(PlayerSpells.current(a).known().isEmpty(), "Permission 0 could grant spells");
        h.succeed();
    }
}

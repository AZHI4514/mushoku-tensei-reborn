package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SandstormBarrierGameTests {
    private static Mob exposed(GameTestHelper h, BlockPos point) {
        var mob = h.spawn(EntityType.PIG, point);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        return mob;
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "sandstorm_seal", timeoutTicks = 120)
    public static void sandCrossesBothSidesWithoutOpeningTheSeal(GameTestHelper h) {
        var level = h.getLevel();
        var pos = new BlockPos(8, 80, 5);
        var centre = Vec3.atBottomCenterOf(h.absolutePos(pos));
        var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                centre, level.getGameTime() - 1000, Stage.SEALED, -1, 0);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SandVisitor"));
        SpellTestContent.prepareCaster(caster);
        SpellCommands.grant(caster, SpellData.catalog().find(Spell.SANDSTORM));
        caster.setData(PlayerSpells.KNOWN, PlayerSpells.current(caster).withMastery(Spell.School.EARTH,
                new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        caster.setPos(centre);
        ConfinementData.publish(level, seal);
        PlayerChants.start(caster);
        h.assertTrue(!PlayerChants.active(caster) && caster.getData(PlayerMana.MANA) == 100,
                "Saint sandstorm started inside confinement");

        var far = exposed(h, pos.east(6));
        caster.setPos(centre.add(-7, 0, 0));
        caster.setYRot(-90);
        caster.setXRot((float) Math.toDegrees(Math.atan2(caster.getEyeHeight() - .45, 13)));
        PlayerChants.start(caster);
        for (int i = 0; i < 10; ++i) PlayerChants.tick(new PlayerTickEvent.Post(caster));
        h.assertTrue(caster.getData(PlayerMana.MANA) == 37 && SandstormField.current(caster).size() == 1
                && SandstormField.current(caster).getFirst().origin().equals(far.position()),
                "Sandstorm stopped at a seal instead of locking beyond both walls");
        var inside = exposed(h, pos);
        h.runAfterDelay(90, () -> {
            try {
                h.assertTrue(inside.getHealth() == 8 && far.getHealth() == 8, "Sand failed to blow into the seal");
                h.assertTrue(seal.equals(ConfinementData.inside(inside)), "Saint sandstorm broke confinement");
            } finally {
                ConfinementData.publish(level, seal.stage(Stage.REMOVE));
            }
            h.succeed();
        });
    }
}

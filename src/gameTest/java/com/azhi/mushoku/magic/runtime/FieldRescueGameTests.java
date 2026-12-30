package com.azhi.mushoku.magic.runtime;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class FieldRescueGameTests {
    @GameTest(template = "gametest_exodus")
    public static void pickupRequiresBreakingOccupiedIce(GameTestHelper h) {
        var level = h.getLevel();
        var center = h.absolutePos(new BlockPos(12, 4, 15));
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Rescuer"));
        var point = Vec3.atBottomCenterOf(center);
        p.setPos(point.add(0, 0, -10));
        p.setYRot(0);
        level.setBlockAndUpdate(center.below(), Blocks.STONE.defaultBlockState());
        var drop = new ItemEntity(level, point.x, point.y, point.z, new ItemStack(Items.DIAMOND));
        drop.setNoPickUpDelay();
        drop.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(drop);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight() - .1, 10)));
        h.assertTrue(IcicleFieldCast.activate(p) && FieldFreeze.trapped(drop), "Ice missed drop");
        p.setPos(point.add(0, 0, -.85));
        drop.playerTouch(p);
        h.assertTrue(drop.isAlive() && !p.getInventory().contains(new ItemStack(Items.DIAMOND)),
                "Picked up a frozen drop through solid ice");
        level.destroyBlock(center, false);
        drop.playerTouch(p);
        h.assertTrue(!drop.isAlive() && p.getInventory().contains(new ItemStack(Items.DIAMOND)),
                "Mining did not restore normal pickup");
        h.succeed();
    }
}

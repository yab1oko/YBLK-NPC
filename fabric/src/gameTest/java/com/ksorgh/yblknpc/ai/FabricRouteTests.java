package com.ksorgh.yblknpc.ai;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;

public final class FabricRouteTests implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void checkPathSurface(GameTestHelper helper) {
        for (int x=0; x<=6; x++) helper.setBlock(x,1,2,Blocks.DIRT_PATH);
        var walker=helper.spawn(EntityType.VILLAGER,1,2,2);
        var start=helper.absolutePos(new BlockPos(1,2,2));
        walker.setPos(start.getX()+0.5,start.getY()-0.0625,start.getZ()+0.5);
        var end=walker.position().add(5,0.0625,0);
        helper.assertTrue(new FlatWalkSegment(walker).allows(end),"level path must be traversable");
        helper.setBlock(4,1,2,Blocks.AIR);
        helper.assertTrue(!new FlatWalkSegment(walker).allows(end),"gap must break the shortcut");
        helper.succeed();
    }
}

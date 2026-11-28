package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.ai.combat.ranged.CrossbowWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_npc")
@PrefixGameTestTemplate(false)
public final class R4GameTests {
    @GameTest(template="r4")
    public static void dirtCorridor(GameTestHelper h) {
        for (int x = 1; x <= 21; x++) h.setBlock(x, 1, 2, Blocks.DIRT_PATH);
        var npc = h.spawn(ModEntities.NPC.get(), 1, 2, 2);
        var start = h.absolutePos(new BlockPos(1, 2, 2));
        npc.setPos(start.getX()+0.5, start.getY()-0.0625, start.getZ()+0.5);
        Vec3 end = npc.position().add(20, 0.0625, 0);
        h.assertTrue(new FlatWalkSegment(npc).allows(end), "20-block dirt path rejected");
        h.setBlock(10, 1, 2, Blocks.AIR);
        h.assertTrue(!new FlatWalkSegment(npc).allows(end), "gap incorrectly accepted");
        h.succeed();
    }

    @GameTest(template="r4", timeoutTicks=450)
    public static void walkTwentyBlocks(GameTestHelper h) {
        walk(h, false);
    }

    @GameTest(template="r4", timeoutTicks=450)
    public static void walkPastCorner(GameTestHelper h) {
        walk(h, true);
    }

    private static void walk(GameTestHelper h, boolean obstacle) {
        for (int x = 0; x < 23; x++)
            for (int z = 0; z < 5; z++) h.setBlock(x, 1, z, Blocks.DIRT_PATH);
        var npc = h.spawn(ModEntities.NPC.get(), 1, 2, 2);
        var start = h.absolutePos(new BlockPos(1, 2, 2));
        npc.setPos(start.getX()+0.5, start.getY()-0.0625, start.getZ()+0.5);
        if (obstacle) {
            for (int y = 2; y <= 4; y++) {
                h.setBlock(11, y, 2, Blocks.STONE);
                h.setBlock(11, y, 3, Blocks.STONE);
            }
        }
        npc.behavior().movement = BehaviorData.Movement.PATH;
        npc.behavior().pathMode = BehaviorData.PathMode.ONCE;
        npc.behavior().waypoints.add(new BehaviorData.Waypoint(start.east(20), 0));
        var speeds = new java.util.ArrayList<Double>();
        double[] prev = {npc.getX(), npc.getZ()};
        int[] firstAttempts = {-1};
        for (int tick = 1; tick < 445; tick++) {
            h.runAtTickTime(tick, () -> {
                double progress = npc.getX() - start.getX() - 0.5;
                double speed = Math.hypot(npc.getX()-prev[0], npc.getZ()-prev[1]);
                prev[0] = npc.getX();
                prev[1] = npc.getZ();
                if (progress >= 2 && progress <= 17) {
                    if (firstAttempts[0] < 0) firstAttempts[0] = npc.pathRequests().attempts();
                    speeds.add(speed);
                    if (!obstacle) h.assertTrue(npc.pathRequests().attempts() == firstAttempts[0], "mid-route repath");
                }
                if (npc.pathState().finished) {
                    h.assertTrue(progress > 18 && !speeds.isEmpty(), "missed endpoint");
                    var sorted = speeds.stream().sorted().toList();
                    double cruise = sorted.get(sorted.size()/2);
                    int slow = 0, longest = 0;
                    for (double v : speeds) {
                        slow = v < 0.4 * cruise ? slow+1 : 0;
                        longest = Math.max(longest,slow);
                    }
                    System.out.println("R4 route obstacle="+obstacle+" cruise="+cruise+" min="+sorted.get(0)+" slowTicks="+longest+" attemptsSinceEntry="+(npc.pathRequests().attempts()-firstAttempts[0]));
                    h.assertTrue(cruise > 0 && (obstacle || longest <= 2), "mid-route pause");
                    h.succeed();
                }
            });
        }
    }
    @GameTest(template="r4", timeoutTicks=140)
    public static void twoBolts(GameTestHelper h) {
        var npc = h.spawn(ModEntities.NPC.get(), 2, 2, 2);
        var target = h.spawn(EntityType.IRON_GOLEM, 9, 2, 2);
        npc.setNoAi(true);
        target.setNoAi(true);
        npc.setTarget(target);
        npc.inventorySettings().infiniteAmmo = false;
        var bow = new ItemStack(Items.CROSSBOW);
        npc.setItemInHand(InteractionHand.MAIN_HAND, bow);
        npc.inventory().setItem(0, new ItemStack(Items.ARROW, 2));
        var weapon = new CrossbowWeapon();
        var state = new RangedState();
        int[] shots = {0};
        long[] lastShot = {-1};
        for (int tick = 1; tick < 135; tick++) {
            h.runAtTickTime(tick, () -> {
                long previous = state.nextShot;
                if (weapon.isUsable(npc, bow)) weapon.tick(npc, bow, target, state, true);
                if (state.nextShot > previous) {
                    h.assertTrue(!h.getLevel().getEntitiesOfClass(AbstractArrow.class, npc.getBoundingBox().inflate(3),
                            arrow -> arrow.getOwner() == npc).isEmpty(), "shot without a projectile");
                    if (lastShot[0] >= 0) {
                        long spacing = npc.level().getGameTime()-lastShot[0];
                        h.assertTrue(spacing >= npc.combat().rangedCooldown, "shot cooldown bypassed");
                        System.out.println("R4 crossbow spacing="+spacing+" ammo="+npc.inventory().getItem(0).getCount());
                    }
                    lastShot[0] = npc.level().getGameTime();
                    if (++shots[0] == 2) {
                        h.assertTrue(!weapon.isUsable(npc, bow), "empty crossbow still usable");
                        h.succeed();
                    }
                }
            });
        }
    }
}

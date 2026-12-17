package com.ksorgh.yblknpc.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.NpcTeleport;

/** Movement helpers shared by the NPC goals. */
public final class NpcMovement {
    private NpcMovement() {
    }

    public static double horizontalDistanceSqr(NpcEntity npc, BlockPos pos) {
        double dx = npc.getX() - (pos.getX() + 0.5);
        double dz = npc.getZ() - (pos.getZ() + 0.5);
        return dx * dx + dz * dz;
    }

    /** Close enough to count as standing on the block: within a block sideways and two blocks up or down. */
    public static boolean isAt(NpcEntity npc, BlockPos pos, double tolerance) {
        return horizontalDistanceSqr(npc, pos) <= tolerance * tolerance && Math.abs(npc.getY() - pos.getY()) < 2.0;
    }

    /**
     * Walks to the block. While the NPC is in the air (jumping up a step) no path can be made; the current one is
     * kept then instead of being dropped, which would stop the NPC mid-jump.
     */
    public static boolean moveTo(NpcEntity npc, BlockPos pos, double speedModifier) {
        return npc.pathRequests().moveTo(NpcMovement.class, pos, 1, speedModifier);
    }

    /** Teleports next to a position, like tamed animals catching up with their owner. */
    public static boolean teleportNear(NpcEntity npc, Vec3 target) {
        if (com.ksorgh.yblknpc.role.ShipOrders.aboard(npc)) return false;
        BlockPos center = BlockPos.containing(target);
        for (int i = 0; i < 12; i++) {
            int x = center.getX() + Mth.randomBetweenInclusive(npc.getRandom(), -3, 3);
            int y = center.getY() + Mth.randomBetweenInclusive(npc.getRandom(), -1, 1);
            int z = center.getZ() + Mth.randomBetweenInclusive(npc.getRandom(), -3, 3);
            if (Math.abs(x - center.getX()) < 2 && Math.abs(z - center.getZ()) < 2) {
                continue;
            }
            BlockPos pos = new BlockPos(x, y, z);
            if(!npc.level().isLoaded(pos))continue;
            if (WalkNodeEvaluator.getBlockPathTypeStatic(npc.level(), pos.mutable()) != BlockPathTypes.WALKABLE) {
                continue;
            }
            if (npc.level().noCollision(npc, npc.getBoundingBox().move(pos.getX() + 0.5 - npc.getX(), pos.getY() - npc.getY(),
                    pos.getZ() + 0.5 - npc.getZ()))) {
                if (npc.level() instanceof ServerLevel level) {
                    NpcTeleport.teleport(npc, level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, npc.getYRot(), true);
                }
                return true;
            }
        }
        return false;
    }

    public static double speed(NpcEntity npc) {
        var scheduled=NpcScheduleGoal.active(npc);if(scheduled!=null)return scheduled.speed;
        return npc.behavior().walkSpeed;
    }
}

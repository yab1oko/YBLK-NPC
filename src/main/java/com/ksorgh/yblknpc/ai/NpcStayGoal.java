package com.ksorgh.yblknpc.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.goal.Goal;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;

/** "Stand still": walks back to its post (home, or where a follower was told to stay) and faces the same way again. */
public class NpcStayGoal extends Goal {
    private final NpcEntity npc;

    public NpcStayGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        BlockPos post = npc.post();
        return hasPostDuty(post) && !NpcMovement.isAt(npc, post, 1.2);
    }

    @Override
    public boolean canContinueToUse() {
        BlockPos post = npc.post();
        if (!hasPostDuty(post)) return false;
        return !NpcMovement.isAt(npc, post, 0.5)
                || Math.abs(Mth.wrapDegrees(npc.postYaw() - npc.getYRot())) > 1.0F
                || Math.abs(Mth.wrapDegrees(npc.postYaw() - npc.yHeadRot)) > 1.0F
                || Math.abs(Mth.wrapDegrees(npc.postYaw() - npc.yBodyRot)) > 1.0F;
    }

    private boolean hasPostDuty(BlockPos post) {
        // Non-patrol schedule entries also present as STAND. Only the schedule owns their point and look action.
        return post != null && npc.movement() == BehaviorData.Movement.STAND && NpcScheduleGoal.active(npc) == null
                && (npc.hire() != null || npc.behavior().returnHome) && !npc.isFrozen() && npc.canResumeRoutineMovement();
    }

    @Override
    public void tick() {
        BlockPos home = npc.post();
        if (home != null && NpcMovement.isAt(npc, home, 0.5)) {
            if (npc.getNavigation().isInProgress()) npc.getNavigation().stop();
            float facing = npc.postYaw();
            float speed = 15.0F;
            npc.setYRot(Mth.approachDegrees(npc.getYRot(), facing, speed));
            npc.setYBodyRot(Mth.approachDegrees(npc.yBodyRot, facing, speed));
            Vec3 direction = Vec3.directionFromRotation(0.0F, facing);
            npc.getLookControl().setLookAt(npc.getX() + direction.x, npc.getEyeY(),
                    npc.getZ() + direction.z, speed, speed);
            return;
        }
        if (home != null) npc.pathRequests().moveTo(this, home, 0, NpcMovement.speed(npc));
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
    }
}

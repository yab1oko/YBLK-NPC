package com.ksorgh.yblknpc.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;

/** "Wander": strolls to random spots that stay within the radius around home. */
public class NpcWanderGoal extends Goal {
    private final NpcEntity npc;
    private int cooldown;
    @Nullable
    private Vec3 target;

    public NpcWanderGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        BehaviorData behavior = npc.behavior();
        if (npc.movement() != BehaviorData.Movement.WANDER || npc.isFrozen() || !npc.canResumeRoutineMovement()) {
            return false;
        }
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 60 + npc.getRandom().nextInt(140);
        target = pickTarget(behavior);
        return target != null;
    }

    @Nullable
    private Vec3 pickTarget(BehaviorData behavior) {
        BlockPos home = npc.post() != null ? npc.post() : npc.blockPosition();
        Vec3 center = Vec3.atBottomCenterOf(home);
        int radius = behavior.wanderRadius;
        if (npc.position().distanceToSqr(center) > (double) radius * radius) {
            // Strayed too far, e.g. after a fight: head back towards home first.
            cooldown = 0;
            return LandRandomPos.getPosTowards(npc, Math.min(radius, 10), 7, center);
        }
        for (int attempt = 0; attempt < 10; attempt++) {
            Vec3 candidate = LandRandomPos.getPos(npc, Math.min(radius, 10), 7);
            if (candidate != null && candidate.distanceToSqr(center) <= (double) radius * radius) {
                return candidate;
            }
        }
        return null;
    }

    @Override
    public void start() {
        if (target != null) {
            npc.pathRequests().moveTo(this, target, NpcMovement.speed(npc) * 0.8);
        }
    }

    @Override
    public boolean canContinueToUse() {
        return !npc.getNavigation().isDone() && npc.movement() == BehaviorData.Movement.WANDER && npc.canResumeRoutineMovement();
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
    }
}

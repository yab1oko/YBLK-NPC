package com.ksorgh.yblknpc.ai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import com.ksorgh.yblknpc.role.SquadFormation;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;

/** Follows the NPC's follow target (a named player or, for hired NPCs, the employer), teleporting if left behind. */
public class NpcFollowGoal extends Goal {
    private static final double TELEPORT_DISTANCE = 24.0;

    private final NpcEntity npc;
    @Nullable
    private LivingEntity target;
    private int teleportRetry;

    public NpcFollowGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (npc.isFrozen() || !npc.canResumeRoutineMovement()) return false;
        LivingEntity found = npc.followTarget();
        if (found == null || atFollowDistance(found, true)) return false;
        target = found;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (target == null || !target.isAlive() || target.level() != npc.level() || npc.isFrozen()
                || !npc.canResumeRoutineMovement()) return false;
        LivingEntity nearest = npc.followTarget();
        if (nearest != target) {
            // Named players, owners and formation leaders always take effect immediately. For
            // automatic nearest-player selection, a near tie shouldn't reverse a moving NPC.
            if (nearest == null || npc.hire() != null || !npc.behavior().followPlayer.isBlank()
                    || !(target instanceof Player player) || player.isSpectator() || npc.distanceTo(target) > 16.0
                    || npc.distanceTo(nearest) + 1.0 < npc.distanceTo(target)) return false;
        }
        return !atFollowDistance(target, false);
    }

    private boolean atFollowDistance(LivingEntity entity, boolean starting) {
        boolean formation = SquadFormation.leader(npc) != null;
        double radius = formation ? (starting ? 1.2 : 0.8) : npc.followDistance() + (starting ? 0.5 : 0.0);
        return npc.position().distanceToSqr(SquadFormation.destination(npc, entity)) <= radius * radius;
    }

    @Override
    public void start() {
        teleportRetry = 0;
    }

    @Override
    public void stop() {
        target = null;
        npc.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (target == null) {
            return;
        }
        npc.getLookControl().setLookAt(target, 10.0F, npc.getMaxHeadXRot());
        var point = SquadFormation.destination(npc, target);
        if (npc.position().distanceToSqr(point) > TELEPORT_DISTANCE * TELEPORT_DISTANCE && npc.followTeleports()) {
            if (--teleportRetry <= 0) {
                teleportRetry = 10;
                NpcMovement.teleportNear(npc, point);
            }
        } else {
            npc.pathRequests().follow(this, target, point, NpcMovement.speed(npc) * 1.15);
        }
    }

}

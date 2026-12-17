package com.ksorgh.yblknpc.ai;

import net.minecraft.world.entity.ai.goal.FloatGoal;
import com.ksorgh.yblknpc.ai.combat.NpcAbilityGoal;
import com.ksorgh.yblknpc.ai.combat.NpcDefendOwnerGoal;
import com.ksorgh.yblknpc.ai.combat.NpcGuardGoal;
import com.ksorgh.yblknpc.ai.combat.NpcMeleeGoal;
import com.ksorgh.yblknpc.ai.combat.NpcRangedGoal;
import com.ksorgh.yblknpc.ai.combat.NpcRetaliateGoal;
import com.ksorgh.yblknpc.ai.combat.NpcRetreatGoal;
import com.ksorgh.yblknpc.ai.combat.NpcTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * Builds an NPC's goals from its settings. Priorities: 0 swimming, 1 doors, 2-4 combat, 5 movement,
 * 8-9 looking around. Movement goals check the movement mode themselves, so only one of them ever runs.
 */
public final class NpcGoals {
    public static final int PRIORITY_COMBAT = 2;
    public static final int PRIORITY_MOVEMENT = 5;

    private NpcGoals() {
    }

    public static void rebuild(NpcEntity npc) {
        // removeAllGoals leaves running goals locked in their flags, so a removed movement goal would block its
        // replacement (same priority) forever: stop them first.
        npc.goals().getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).toList().forEach(WrappedGoal::stop);
        npc.targets().getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).toList().forEach(WrappedGoal::stop);
        npc.goals().removeAllGoals(goal -> true);
        npc.targets().removeAllGoals(goal -> true);
        BehaviorData behavior = npc.behavior();
        if (behavior.aiDisabled) {
            // No AI: no movement, combat or looking around (NpcEntity holds the fixed look direction).
            npc.getNavigation().stop();
            npc.setTarget(null);
            return;
        }
        if (npc.getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(behavior.openDoors);
            ground.setCanFloat(behavior.canSwim);
        }
        if (behavior.canSwim && !(npc.appearance().mob.enabled && npc.appearance().mob.aquatic)) {
            npc.goals().addGoal(0, new FloatGoal(npc));
        }
        npc.goals().addGoal(1, new NpcDoorGoal(npc));
        if (npc.combat().enabled) {
            npc.goals().addGoal(PRIORITY_COMBAT, new NpcRetreatGoal(npc));
            com.ksorgh.yblknpc.compat.CompatHooks.addSpellGoal(npc);
            npc.goals().addGoal(PRIORITY_COMBAT, new NpcAbilityGoal(npc));
            npc.goals().addGoal(PRIORITY_COMBAT, new com.ksorgh.yblknpc.ai.combat.NpcDisguiseLeapGoal(npc));
            npc.goals().addGoal(PRIORITY_COMBAT + 1, new NpcRangedGoal(npc));
            npc.goals().addGoal(PRIORITY_COMBAT, new com.ksorgh.yblknpc.ai.combat.NpcTankGoal(npc));
            npc.goals().addGoal(PRIORITY_COMBAT, new com.ksorgh.yblknpc.ai.combat.NpcRoleGoal(npc));
            npc.goals().addGoal(PRIORITY_COMBAT + 1, new com.ksorgh.yblknpc.ai.combat.NpcSonicBoomGoal(npc));
            npc.goals().addGoal(PRIORITY_COMBAT + 1, new NpcMeleeGoal(npc));
            npc.goals().addGoal(PRIORITY_COMBAT+1,new com.ksorgh.yblknpc.ai.combat.NpcAssignedObjectGoal(npc));
            npc.targets().addGoal(1, new NpcRetaliateGoal(npc));
            npc.targets().addGoal(1, new NpcDefendOwnerGoal(npc));
            npc.targets().addGoal(2, new NpcGuardGoal(npc));
            npc.targets().addGoal(2, new NpcTargetGoal(npc));
        }
        npc.goals().addGoal(PRIORITY_MOVEMENT-1, new NpcRainCoverGoal(npc));
        npc.goals().addGoal(PRIORITY_MOVEMENT, new NpcScheduleGoal(npc));
        npc.goals().addGoal(PRIORITY_MOVEMENT, new NpcStayGoal(npc));
        npc.goals().addGoal(PRIORITY_MOVEMENT, new NpcWanderGoal(npc));
        npc.goals().addGoal(PRIORITY_MOVEMENT, new NpcPathGoal(npc));
        npc.goals().addGoal(PRIORITY_MOVEMENT, new NpcFollowGoal(npc));
        if (behavior.lookAtPlayers) {
            npc.goals().addGoal(7, new com.ksorgh.yblknpc.dialog.DialogLookGoal(npc));
            npc.goals().addGoal(8, new LookAtPlayerGoal(npc, Player.class, behavior.lookRange));
        }
        npc.goals().addGoal(9, new RandomLookAroundGoal(npc));
    }
}

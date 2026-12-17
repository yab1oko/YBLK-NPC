package com.ksorgh.yblknpc.platform;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public final class MobGoalAccess {
    public static boolean griefing(Mob mob) { return mob.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING); }
    private MobGoalAccess() {}
    public static GoalSelector goals(Mob mob) { return mob.goalSelector; }
    public static double reach(MeleeAttackGoal goal, LivingEntity target) { return Math.pow((goal.mob.getAttackBoundingBox().getXsize() + target.getBbWidth()) / 2.0D,2); }
}

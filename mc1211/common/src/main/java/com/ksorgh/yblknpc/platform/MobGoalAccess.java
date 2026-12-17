package com.ksorgh.yblknpc.platform;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public final class MobGoalAccess {
    public static boolean griefing(Mob mob) { return net.neoforged.neoforge.event.EventHooks.canEntityGrief(mob.level(),mob); }
    private MobGoalAccess() {}
    public static GoalSelector goals(Mob mob) {
        return net.neoforged.fml.util.ObfuscationReflectionHelper.getPrivateValue(Mob.class, mob, "goalSelector");
    }
    public static double reach(MeleeAttackGoal goal, LivingEntity target) throws ReflectiveOperationException {
        Mob source=net.neoforged.fml.util.ObfuscationReflectionHelper.getPrivateValue(MeleeAttackGoal.class,goal,"mob");
        var bounds=(net.minecraft.world.phys.AABB)net.neoforged.fml.util.ObfuscationReflectionHelper
                .findMethod(Mob.class, "getAttackBoundingBox").invoke(source);
        double reach=(bounds.getXsize()+target.getBbWidth())/2;
        return reach*reach;
    }
}

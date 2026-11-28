package com.ksorgh.yblknpc.platform;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public final class MobGoalAccess {
    public static boolean griefing(Mob mob) { return net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(mob.level(),mob); }
    private MobGoalAccess() {}
    public static GoalSelector goals(Mob mob) {
        return net.minecraftforge.fml.util.ObfuscationReflectionHelper.getPrivateValue(Mob.class, mob, "f_21345_");
    }
    public static double reach(MeleeAttackGoal goal, LivingEntity target) throws ReflectiveOperationException {
        return (double)net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod(MeleeAttackGoal.class, "m_6639_", LivingEntity.class).invoke(goal, target);
    }
}

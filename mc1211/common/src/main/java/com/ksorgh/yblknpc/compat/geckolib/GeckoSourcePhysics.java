package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.data.ModelMobData;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import com.ksorgh.yblknpc.platform.MobGoalAccess;

/** Passive attributes/dimensions and reach getters; no goal is started or ticked. */
final class GeckoSourcePhysics {
    private GeckoSourcePhysics(){ }
    static ModelMobData capture(LivingEntity source){
        var result=new ModelMobData();result.enabled=true;result.width=source.getBbWidth();result.height=source.getBbHeight();result.eyeHeight=source.getEyeHeight();
        result.flying=source instanceof FlyingMob||source instanceof net.minecraft.world.entity.animal.FlyingAnimal||source instanceof Mob mob&&mob.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
        result.aquatic=source instanceof net.minecraft.world.entity.animal.WaterAnimal||source instanceof Mob mob&&mob.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
        var speed=source.getAttribute(result.flying?Attributes.FLYING_SPEED:Attributes.MOVEMENT_SPEED);result.speed=speed==null?.25:speed.getValue();
        result.reach=Math.max(.5,Math.sqrt(4*result.width*result.width+.6)-.3);
        if(source instanceof Mob mob&&!source.level().isClientSide){
            LivingEntity target=EntityType.ZOMBIE.create(source.level());
            try{
                GoalSelector selector=MobGoalAccess.goals(mob);
                for(var wrapped:selector.getAvailableGoals()){
                    var goal=wrapped.getGoal();java.lang.reflect.Method getter=null;
                    if(goal instanceof MeleeAttackGoal melee && target != null) {
                        double squared = MobGoalAccess.reach(melee, target);
                        if (Double.isFinite(squared) && squared > 0 && squared <= 4096) {
                            result.reach = Math.max(.1, Math.sqrt(squared) - target.getBbWidth()/2);
                            break;
                        }
                    }
                    else for(var method:goal.getClass().getDeclaredMethods())if(method.getReturnType()==double.class&&java.util.Arrays.equals(method.getParameterTypes(),new Class<?>[]{LivingEntity.class})&&method.getName().toLowerCase(java.util.Locale.ROOT).matches(".*(attackdistance|attackreach).*")){getter=method;break;}
                    if(getter!=null&&target!=null){getter.setAccessible(true);double squared=(double)getter.invoke(goal,target);if(Double.isFinite(squared)&&squared>0&&squared<=4096){result.reach=Math.max(.1,Math.sqrt(squared)-target.getBbWidth()/2);break;}}
                }
            }catch(ReflectiveOperationException failure){LogUtils.getLogger().debug("Source reach uses vanilla dimension fallback: {}",failure.toString());}
            finally{if(target!=null)target.discard();}
        }
        return result;
    }
}

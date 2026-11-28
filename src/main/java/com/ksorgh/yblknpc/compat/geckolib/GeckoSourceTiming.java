package com.ksorgh.yblknpc.compat.geckolib;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.lang.reflect.*;
import java.util.*;

/** Reads a narrow provable countdown-to-damage pattern. Does not tick a foreign goal or execute its attack. */
final class GeckoSourceTiming {
    record Timing(int duration,int hit,String evidence) { }
    private GeckoSourceTiming(){ }
    static Timing inspect(LivingEntity source,int animationDuration){
        int duration=animationDuration;
        for(Class<?> c=source.getClass();c!=null&&!c.getName().startsWith("net.minecraft.");c=c.getSuperclass())for(var f:c.getDeclaredFields())if(f.getType()==int.class&&f.getName().toLowerCase(Locale.ROOT).matches(".*attack.*(animation.*duration|duration).*"))try{f.setAccessible(true);int n=f.getInt(source);if(n>0&&n<=1200)duration=n;}catch(ReflectiveOperationException failure){LogUtils.getLogger().debug("Cannot inspect source attack duration {}",f.getName());}
        if(source instanceof Mob mob)try{
            GoalSelector goals=ObfuscationReflectionHelper.getPrivateValue(Mob.class,mob,"f_21345_");
            for(var wrapped:goals.getAvailableGoals()){
                var goal=wrapped.getGoal();String path="/"+goal.getClass().getName().replace('.','/')+".class";
                // The verified vanilla class does not require runtime class-resource exposure.
                if(goal.getClass()==MeleeAttackGoal.class)return new Timing(duration,0,"vanilla-melee-goal");
                boolean immediate=false;
                try(var stream=goal.getClass().getResourceAsStream(path)){
                    if(stream==null)continue;var node=new ClassNode();new ClassReader(stream).accept(node,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
                    for(var method:node.methods){
                        var insns=method.instructions.toArray();
                        for(int i=0;i<insns.length;i++)if(insns[i] instanceof MethodInsnNode call&&(call.name.equals("doHurtTarget")||call.name.equals("m_7327_"))){
                            immediate=true;
                            for(int j=i-1;j>=Math.max(0,i-24);j--)if(insns[j] instanceof JumpInsnNode jump&&jump.getOpcode()==Opcodes.IF_ICMPNE){
                                var constant=previous(jump);var read=previous(constant);Integer threshold=integer(constant);
                                if(threshold==null||!(read instanceof FieldInsnNode timer)||timer.getOpcode()!=Opcodes.GETFIELD||!timer.desc.equals("I")||!countsDown(node,timer.name))continue;
                                var field=goal.getClass().getDeclaredField(timer.name);field.setAccessible(true);int initial=field.getInt(goal);
                                if(initial>0&&initial<=1200&&threshold>=0&&threshold<=initial)return new Timing(Math.max(duration,initial),initial-threshold,"verified-countdown:"+goal.getClass().getSimpleName()+"."+timer.name);
                            }
                        }
                    }
                }
                if(goal instanceof MeleeAttackGoal&&(goal.getClass()==MeleeAttackGoal.class||immediate))return new Timing(duration,0,"vanilla-melee-goal");
            }
        }catch(Exception failure){LogUtils.getLogger().debug("Source timing uses animation marker fallback: {}",failure.toString());}
        return new Timing(duration,-1,"animation-marker-or-midpoint");
    }
    private static boolean countsDown(ClassNode node,String field){for(var method:node.methods)for(var insn:method.instructions)if(insn instanceof FieldInsnNode put&&put.getOpcode()==Opcodes.PUTFIELD&&put.name.equals(field)){var sub=previous(put);var one=previous(sub);var get=previous(one);if(sub!=null&&sub.getOpcode()==Opcodes.ISUB&&Objects.equals(integer(one),1)&&get instanceof FieldInsnNode read&&read.name.equals(field))return true;}return false;}
    private static AbstractInsnNode previous(AbstractInsnNode node){if(node==null)return null;do{node=node.getPrevious();}while(node!=null&&node.getOpcode()<0);return node;}
    private static Integer integer(AbstractInsnNode node){if(node==null)return null;int op=node.getOpcode();if(op>=Opcodes.ICONST_M1&&op<=Opcodes.ICONST_5)return op-Opcodes.ICONST_0;if(node instanceof IntInsnNode n)return n.operand;if(node instanceof LdcInsnNode n&&n.cst instanceof Integer value)return value;return null;}
}

package com.ksorgh.yblknpc.compat.irons;

import com.ksorgh.yblknpc.ai.combat.*;
import com.ksorgh.yblknpc.data.*;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class NpcSpellGoal extends Goal {
    public record Plan(AbstractSpell spell,int level,int slot,MagicConfigData.Spell config,LivingEntity target,int priority) { }
    private final SpellcastingNpc npc;private Plan plan;private long nextSearch;
    public NpcSpellGoal(SpellcastingNpc npc){this.npc=npc;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    @Override public boolean canUse(){if(!npc.magic().enabled||npc.isRetreating()||npc.itemUser().isConsuming())return false;if(npc.isCasting())return true;if(npc.level().getGameTime()<nextSearch)return false;nextSearch=npc.level().getGameTime()+10;plan=choose();return plan!=null;}
    @Override public boolean canContinueToUse(){return npc.magic().enabled&&!npc.isRetreating()&&(npc.isCasting()||plan!=null);}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void stop(){npc.cancelCast();npc.getNavigation().stop();plan=null;}
    @Override public void tick(){if(npc.isCasting()){npc.getNavigation().stop();return;}if(plan==null)return;var target=plan.target();if(target!=null&&!target.isAlive()){plan=null;return;}double range=target==null?0:npc.distanceTo(target);var purpose=purpose(plan.config());double maximum=purpose==MagicConfigData.Purpose.HEAL_ALLIES?Math.min(3,plan.config().maxRange):plan.config().maxRange;
        if(range>maximum||target!=null&&!npc.getSensing().hasLineOfSight(target)){if(!npc.isFrozen())npc.pathRequests().moveTo(this,target,npc.combat().chaseSpeed);return;}npc.getNavigation().stop();npc.begin(plan);plan=null;}
    private Plan choose(){List<Plan> plans=new ArrayList<>();for(var choice:sources(npc)){var spell=choice.spell();if(spell==SpellRegistry.none()||!spell.isEnabled()||npc.cooldown(spell.getSpellId())>npc.level().getGameTime()||npc.getMagicData().getMana()<spell.getManaCost(choice.level()))continue;var purpose=purpose(choice.config());LivingEntity target=null;int priority=10;
        if(purpose==MagicConfigData.Purpose.HEAL_SELF){if(npc.getHealth()>=npc.getMaxHealth()*npc.combat().role.healThreshold)continue;target=npc;priority=0;}
        else if(purpose==MagicConfigData.Purpose.HEAL_ALLIES){target=npc.level().getEntitiesOfClass(LivingEntity.class,npc.getBoundingBox().inflate(Math.min(32,choice.config().maxRange)),e->e.isAlive()&&NpcCombatRoles.canHeal(npc,e)&&e.getHealth()<e.getMaxHealth()*npc.combat().role.healThreshold).stream().min(Comparator.comparingDouble(e->e.getHealth()/e.getMaxHealth())).orElse(null);if(target==null)continue;priority=1;}
        else if(purpose==MagicConfigData.Purpose.DEFENSE){if(npc.getTarget()==null||npc.getHealth()>npc.getMaxHealth()*.8)continue;target=npc;priority=2;}
        else {target=npc.getTarget();if(target==null||!target.isAlive()||NpcTargeting.isAlly(npc,target))continue;double distance=npc.distanceTo(target);if(distance<choice.config().minRange||distance>choice.config().maxRange)continue;if(purpose==MagicConfigData.Purpose.MOVEMENT){if(distance>4&&distance<npc.combat().role.distance+4)continue;priority=3;}else if(npc.magic().avoidAllies&&npc.level().getEntitiesOfClass(LivingEntity.class,target.getBoundingBox().inflate(4),e->e!=npc&&e.isAlive()&&NpcTargeting.isAlly(npc,e)).size()>0)continue;}
        plans.add(new Plan(spell,choice.level(),choice.slot(),choice.config(),target,priority));}
        if(plans.isEmpty())return null;int best=plans.stream().mapToInt(Plan::priority).min().orElse(10);var eligible=plans.stream().filter(p->p.priority()==best).toList();return eligible.get(npc.getRandom().nextInt(eligible.size()));
    }
    public static MagicConfigData.Purpose purpose(MagicConfigData.Spell config){if(config.purpose!=MagicConfigData.Purpose.AUTO)return config.purpose;String id=config.id.substring(config.id.indexOf(':')+1);if(Set.of("heal","greater_heal").contains(id))return MagicConfigData.Purpose.HEAL_SELF;if(id.equals("healing_circle"))return MagicConfigData.Purpose.HEAL_ALLIES;if(Set.of("shield","oakskin","fortify","evasion","heartstop","ascension").contains(id))return MagicConfigData.Purpose.DEFENSE;if(Set.of("teleport","frost_step","blood_step","burning_dash").contains(id))return MagicConfigData.Purpose.MOVEMENT;return MagicConfigData.Purpose.ATTACK;}
    public static List<Plan> sources(SpellcastingNpc npc){List<Plan> result=new ArrayList<>();var config=npc.magic();if(config.source==MagicConfigData.Source.MANUAL){for(var row:config.spells){var spell=IronsBridge.spell(row.id);if(spell!=SpellRegistry.none())result.add(new Plan(spell,Math.min(spell.getMaxLevel(),row.level),-1,row,null,10));}}
        else if(config.source==MagicConfigData.Source.SCROLLS){for(int i=0;i<npc.inventory().activeSize();i++){var stack=npc.inventory().getItem(i);if(stack.getItem() instanceof io.redspace.ironsspellbooks.item.Scroll)add(result,stack,i);}}
        else {var book=npc.curios().get("spellbook",0);if(!(book.getItem() instanceof io.redspace.ironsspellbooks.api.item.ISpellbook)&&config.bookSlot<npc.inventory().activeSize())book=npc.inventory().getItem(config.bookSlot);if(book.getItem() instanceof io.redspace.ironsspellbooks.api.item.ISpellbook)add(result,book,-1);}
        return result.stream().limit(64).toList();
    }
    private static void add(List<Plan> result,ItemStack stack,int index){if(!ISpellContainer.isSpellContainer(stack))return;var container=ISpellContainer.get(stack);if(container==null)return;for(var slot:container.getActiveSpells()){if(slot.getSpell()==SpellRegistry.none())continue;var config=new MagicConfigData.Spell();config.id=slot.getSpell().getSpellId();config.level=Math.max(1,Math.min(slot.getSpell().getMaxLevel(),slot.getLevel()));result.add(new Plan(slot.getSpell(),config.level,index,config,null,10));}}
    public static boolean sourceStillValid(SpellcastingNpc npc,Plan plan){return sources(npc).stream().anyMatch(p->p.slot()==plan.slot()&&p.spell()==plan.spell()&&p.level()==plan.level());}
}

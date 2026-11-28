package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.api.MobMovesets;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import java.util.*;

/** Assigned, attackable non-living entities (boats, minecarts...) cannot be a vanilla Mob's LivingEntity target. */
public final class NpcAssignedObjectGoal extends Goal {
    private final NpcEntity npc;private Entity target;private long nextScan,nextAttack,hit=-1;
    public NpcAssignedObjectGoal(NpcEntity npc){this.npc=npc;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    private boolean enemy(Entity entity){if(entity instanceof LivingEntity||!entity.isAlive()||!entity.isPickable())return false;var factions=FactionManager.get(npc.getServer());return factions.mobs().isMapped(entity.getType())&&factions.relation(npc.factionId(),factions.mobFaction(entity))==Relation.ENEMY;}
    @Override public boolean canUse(){if(!npc.combat().enabled||npc.getTarget()!=null||npc.isRetreating()||npc.itemUser().isConsuming()||npc.level().getGameTime()<nextScan)return false;nextScan=npc.level().getGameTime()+20;target=npc.level().getEntities(npc,npc.getBoundingBox().inflate(npc.combat().aggroRadius,8,npc.combat().aggroRadius),this::enemy).stream().filter(e->npc.hasLineOfSight(e)).min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);return target!=null;}
    @Override public boolean canContinueToUse(){return npc.combat().enabled&&!npc.itemUser().isConsuming()&&npc.getTarget()==null&&target!=null&&enemy(target)&&npc.distanceToSqr(target)<4096&&!npc.isRetreating();}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void stop(){npc.getNavigation().stop();npc.setAggressive(false);npc.cancelModelAttack();target=null;hit=-1;}
    @Override public void tick(){npc.setAggressive(true);npc.getLookControl().setLookAt(target,30,30);long now=npc.level().getGameTime();double reach=2+target.getBbWidth()/2;
        if(hit>=0&&now>=hit){hit=-1;if(enemy(target)&&npc.distanceTo(target)<=reach&&npc.hasLineOfSight(target))npc.doHurtTarget(target);}
        if(npc.distanceTo(target)>reach){if(!npc.isFrozen())npc.pathRequests().moveTo(this,target,npc.combat().chaseSpeed);return;}npc.getNavigation().stop();
        if(hit<0&&now>=nextAttack){int interval=NpcCombat.modelInterval(npc);var attack=MobMovesets.verifiedDefault(npc,interval);if(attack==null)attack=new MobMovesets.Attack(0,interval,(byte)0,"","");npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);attack=npc.beginModelAttack(attack,false,target);hit=now+attack.hitTick();nextAttack=now+Math.max(interval,attack.duration());}
        if(hit>=0&&now>=hit){hit=-1;if(enemy(target)&&npc.hasLineOfSight(target))npc.doHurtTarget(target);}
    }
}

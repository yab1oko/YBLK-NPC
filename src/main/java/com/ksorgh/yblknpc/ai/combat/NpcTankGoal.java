package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.data.CombatRoleData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ShieldItem;

public final class NpcTankGoal extends Goal {
    private final NpcEntity npc;private long nextTaunt;
    public NpcTankGoal(NpcEntity npc){this.npc=npc;}
    @Override public boolean canUse(){return npc.combat().enabled&&!npc.itemUser().isConsuming()&&npc.combat().role.kind==CombatRoleData.Kind.TANK&&npc.getTarget()!=null&&npc.getTarget().isAlive();}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void tick(){
        var role=npc.combat().role;var target=npc.getTarget();
        if(role.shield&&npc.inventorySettings().useShield&&(!npc.isUsingItem()||npc.getUsedItemHand()==InteractionHand.OFF_HAND)&&npc.getOffhandItem().getItem() instanceof ShieldItem&&npc.distanceTo(target)<6)npc.itemUser().block(20);
        else if(npc.isUsingItem()&&npc.getUsedItemHand()==InteractionHand.OFF_HAND&&npc.getUseItem().getItem() instanceof ShieldItem)npc.stopUsingItem();
        if(npc.level().getGameTime()<nextTaunt)return;nextTaunt=npc.level().getGameTime()+role.tauntCooldown;
        for(var mob:npc.level().getEntitiesOfClass(Mob.class,npc.getBoundingBox().inflate(role.tauntRadius,8,role.tauntRadius)))if(mob!=npc&&!NpcTargeting.isAlly(npc,mob)&&(mob==target||NpcTargeting.isEnemy(npc,mob)||mob.getTarget()!=null&&NpcTargeting.isAlly(npc,mob.getTarget())))mob.setTarget(npc);
    }
    @Override public void stop(){if(npc.isUsingItem()&&npc.getUseItem().getItem() instanceof ShieldItem)npc.stopUsingItem();}
}

package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.phys.HitResult;

/** Only allied targets receive this potion; healing and harm inversion never damages an ally. */
public final class NpcHealingPotion extends ThrownPotion {
    private float amount=6;
    public NpcHealingPotion(net.minecraft.world.entity.EntityType<? extends NpcHealingPotion> type,net.minecraft.world.level.Level level){super(type,level);}
    NpcHealingPotion(NpcEntity npc,float amount){this(com.ksorgh.yblknpc.registry.ModEntities.HEALING_POTION.get(),npc.level());setOwner(npc);setPos(npc.getX(),npc.getEyeY()-.1,npc.getZ());this.amount=amount;setItem(net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.SPLASH_POTION,Potions.HEALING));}
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){super.addAdditionalSaveData(tag);tag.putFloat("Healing",amount);}
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){super.readAdditionalSaveData(tag);amount=com.ksorgh.yblknpc.data.NbtUtil.getFloat(tag,"Healing",6,.5F,1000);}
    @Override protected void onHit(HitResult hit){
        if(!level().isClientSide){
            if(getOwner() instanceof NpcEntity npc)for(var target:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(3,2,3)))if(target.isAlive()&&target.distanceToSqr(this)<9&&NpcCombatRoles.canHeal(npc,target))target.heal(amount*(float)Math.max(.25,1-target.distanceTo(this)/4));
            level().levelEvent(2002,blockPosition(),0xF82423);discard();
        }
    }
}

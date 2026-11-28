package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.core.registries.BuiltInRegistries;

/** Vanilla tracked snowball transport with an original, faction-aware magic hit. No extra dependency. */
public final class NpcMagicBolt extends Snowball {
    private float power=6;private String effect="minecraft:slowness";
    public NpcMagicBolt(net.minecraft.world.entity.EntityType<? extends NpcMagicBolt> type,net.minecraft.world.level.Level level){super(type,level);}
    NpcMagicBolt(NpcEntity npc,float power,String effect){this(com.ksorgh.yblknpc.registry.ModEntities.MAGIC_BOLT.get(),npc.level());setOwner(npc);setPos(npc.getX(),npc.getEyeY()-.1,npc.getZ());this.power=power;this.effect=effect;setItem(new ItemStack(Items.AMETHYST_SHARD));}
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){super.addAdditionalSaveData(tag);tag.putFloat("Power",power);tag.putString("Effect",effect);}
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){super.readAdditionalSaveData(tag);power=com.ksorgh.yblknpc.data.NbtUtil.getFloat(tag,"Power",6,.1F,1000);effect=com.ksorgh.yblknpc.data.NbtUtil.getString(tag,"Effect","minecraft:slowness",128);}
    @Override protected void onHitEntity(EntityHitResult hit){
        if(!level().isClientSide&&getOwner() instanceof NpcEntity npc&&hit.getEntity() instanceof LivingEntity victim&&victim!=npc&&!NpcTargeting.isAlly(npc,victim)){
            if(victim.hurt(npc.damageSources().indirectMagic(this,npc),power)){var id=ResourceLocation.tryParse(effect);var status=id==null?null:BuiltInRegistries.MOB_EFFECT.getOptional(id).orElse(null);if(status!=null)victim.addEffect(new MobEffectInstance(status,60,0),npc);}
        }
    }
    @Override protected boolean canHitEntity(net.minecraft.world.entity.Entity entity){return super.canHitEntity(entity)&&!(getOwner() instanceof NpcEntity npc&&entity instanceof LivingEntity living&&NpcTargeting.isAlly(npc,living));}
}

package com.ksorgh.yblknpc.entity;

import net.minecraft.world.entity.LivingEntity;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=com.ksorgh.yblknpc.YblkNpc.MODID)
public final class ForgeBossEvents {
    @net.minecraftforge.eventbus.api.SubscribeEvent public static void target(net.minecraftforge.event.entity.living.LivingChangeTargetEvent event){if(event.getNewTarget()!=null&&NpcBoss.encounterAlly(event.getEntity(),event.getNewTarget()))event.setCanceled(true);}
    @net.minecraftforge.eventbus.api.SubscribeEvent public static void damage(net.minecraftforge.event.entity.living.LivingHurtEvent event){if(event.getSource().getEntity() instanceof LivingEntity minion&&NpcBoss.encounterAlly(minion,event.getEntity()))event.setCanceled(true);}
}

package com.ksorgh.yblknpc.entity;

import net.minecraft.world.entity.LivingEntity;

@net.neoforged.fml.common.EventBusSubscriber(modid=com.ksorgh.yblknpc.YblkNpc.MODID)
public final class ForgeBossEvents {
    @net.neoforged.bus.api.SubscribeEvent public static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){if(event.getNewAboutToBeSetTarget()!=null&&NpcBoss.encounterAlly(event.getEntity(),event.getNewAboutToBeSetTarget()))event.setCanceled(true);}
    @net.neoforged.bus.api.SubscribeEvent public static void damage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){if(event.getSource().getEntity() instanceof LivingEntity minion&&NpcBoss.encounterAlly(minion,event.getEntity()))event.setCanceled(true);}
}

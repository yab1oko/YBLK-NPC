package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.YblkNpc;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgePersonalityEvents {
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent event) { NpcPersonality.damage(event.getEntity(),event.getSource(),event.getAmount()); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { NpcPersonality.death(event.getEntity(),event.getSource()); }
}

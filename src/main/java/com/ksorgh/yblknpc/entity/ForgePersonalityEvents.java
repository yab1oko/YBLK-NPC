package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgePersonalityEvents {
    @SubscribeEvent public static void damage(LivingDamageEvent event) { NpcPersonality.damage(event.getEntity(),event.getSource(),event.getAmount()); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { NpcPersonality.death(event.getEntity(),event.getSource()); }
}

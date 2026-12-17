package com.ksorgh.yblknpc.entity;

import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.minecraft.world.item.Items;

@net.neoforged.fml.common.EventBusSubscriber(modid=com.ksorgh.yblknpc.YblkNpc.MODID)
public final class ForgeMountEvents {
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) { if(e.getEntity() instanceof net.minecraft.world.entity.LivingEntity living) NpcExtras.onLivingTick(living); }
    @SubscribeEvent public static void drops(LivingDropsEvent e) {
        if (NpcExtras.denyLoot(e.getEntity())) e.setCanceled(true);
        else if(e.getEntity().getTags().contains(NpcExtras.MOUNT_TAG)) e.getDrops().removeIf(drop->drop.getItem().is(Items.SADDLE));
    }
    @SubscribeEvent public static void xp(LivingExperienceDropEvent e) { if (NpcExtras.denyLoot(e.getEntity())) e.setCanceled(true); }
}

package com.ksorgh.yblknpc.entity;

import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.item.Items;

@Mod.EventBusSubscriber(modid=com.ksorgh.yblknpc.YblkNpc.MODID)
public final class ForgeMountEvents {
    @SubscribeEvent public static void tick(LivingEvent.LivingTickEvent e) { NpcExtras.onLivingTick(e.getEntity()); }
    @SubscribeEvent public static void drops(LivingDropsEvent e) {
        if (NpcExtras.denyLoot(e.getEntity())) e.setCanceled(true);
        else if(e.getEntity().getTags().contains(NpcExtras.MOUNT_TAG)) e.getDrops().removeIf(drop->drop.getItem().is(Items.SADDLE));
    }
    @SubscribeEvent public static void xp(LivingExperienceDropEvent e) { if (NpcExtras.denyLoot(e.getEntity())) e.setCanceled(true); }
}

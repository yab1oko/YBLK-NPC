package com.ksorgh.yblknpc.spawn;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=com.ksorgh.yblknpc.YblkNpc.MODID)
public final class ForgeSpawnEvents {
    @net.minecraftforge.eventbus.api.SubscribeEvent public static void tick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if(e.phase==net.minecraftforge.event.TickEvent.Phase.END) {
            NpcRespawns.onServerTick(e.getServer()); NaturalSpawner.onServerTick(e.getServer());
        }
    }
}

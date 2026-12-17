package com.ksorgh.yblknpc.spawn;

@net.neoforged.fml.common.EventBusSubscriber(modid=com.ksorgh.yblknpc.YblkNpc.MODID)
public final class ForgeSpawnEvents {
    @net.neoforged.bus.api.SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
        {
            NpcRespawns.onServerTick(e.getServer()); NaturalSpawner.onServerTick(e.getServer());
        }
    }
}

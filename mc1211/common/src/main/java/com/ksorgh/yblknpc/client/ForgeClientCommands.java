package com.ksorgh.yblknpc.client;

import com.ksorgh.yblknpc.YblkNpc;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class ForgeClientCommands {
    @SubscribeEvent public static void register(RegisterClientCommandsEvent event) {
        ClientCommands.register(event.getDispatcher());
    }
}

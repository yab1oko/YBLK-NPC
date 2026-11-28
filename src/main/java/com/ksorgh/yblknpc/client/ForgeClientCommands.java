package com.ksorgh.yblknpc.client;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class ForgeClientCommands {
    @SubscribeEvent public static void register(RegisterClientCommandsEvent event) {
        ClientCommands.register(event.getDispatcher());
    }
}

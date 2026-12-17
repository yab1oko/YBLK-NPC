package com.ksorgh.yblknpc.debug;

import com.ksorgh.yblknpc.YblkNpc;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeDebugEvents {
    @SubscribeEvent
    public static void login(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
            com.ksorgh.yblknpc.mail.MailManager.onLogin(player);
    }

    @SubscribeEvent
    public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        NpcDebug.onServerTick(event.getServer());
    }
}

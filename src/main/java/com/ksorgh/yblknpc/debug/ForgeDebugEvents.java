package com.ksorgh.yblknpc.debug;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeDebugEvents {
    @SubscribeEvent
    public static void login(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
            com.ksorgh.yblknpc.mail.MailManager.onLogin(player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) NpcDebug.onServerTick(event.getServer());
    }
}

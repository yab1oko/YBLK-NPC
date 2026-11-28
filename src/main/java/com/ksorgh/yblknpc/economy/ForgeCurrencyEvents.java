package com.ksorgh.yblknpc.economy;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.server.ServerLifecycleHooks;
import com.ksorgh.yblknpc.YblkNpc;

@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeCurrencyEvents {
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CurrencySync.sendTo(player);
        }
    }

    /** Mod bus: the server config file was edited by hand. */
    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (event.getConfig().getType() == ModConfig.Type.SERVER && event.getConfig().getModId().equals(YblkNpc.MODID) && server != null) {
            server.execute(() -> CurrencySync.broadcast(server));
        }
    }
}

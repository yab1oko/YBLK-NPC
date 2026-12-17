package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.command.MoneyCommand;
import com.ksorgh.yblknpc.economy.CurrencySync;
import com.ksorgh.yblknpc.registry.ModItems;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeModConfigEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.fml.config.ModConfig;

public final class FabricEconomy {
    private static volatile MinecraftServer server;

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.accept(ModItems.COIN.get()));
        CurrencySync.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> MoneyCommand.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTED.register(running -> server = running);
        ServerLifecycleEvents.SERVER_STOPPED.register(stopped -> server = null);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, running) -> CurrencySync.sendTo(handler.player));
        NeoForgeModConfigEvents.reloading(YblkNpc.MODID).register(config -> {
            var running = server;
            if (config.getType() == ModConfig.Type.SERVER && running != null) running.execute(() -> CurrencySync.broadcast(running));
        });
    }
}

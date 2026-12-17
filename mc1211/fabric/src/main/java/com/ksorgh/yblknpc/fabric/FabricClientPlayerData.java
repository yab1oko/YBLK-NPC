package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.network.NbtTransfer;
import net.minecraft.client.Minecraft;

public final class FabricClientPlayerData {
    public static void register() {
        NbtTransfer.registerClient(com.ksorgh.yblknpc.economy.CurrencySync.CHANNEL_SYNC, com.ksorgh.yblknpc.economy.Currency::setClientView);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> com.ksorgh.yblknpc.economy.Currency.clearClientView());
        NbtTransfer.registerClient(com.ksorgh.yblknpc.faction.FactionManager.CHANNEL_SYNC, com.ksorgh.yblknpc.client.ClientFactions::onFactions);
        NbtTransfer.registerClient(FabricPlayerData.CHANNEL, tag -> {
            com.ksorgh.yblknpc.client.ClientFactions.onPlayerData(tag);
            var player = Minecraft.getInstance().player;
            if (player != null) PlayerNpcData.get(player).load(tag);
        });
    }
}

package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.data.PlayerDataAccess;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.network.NbtTransfer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

public final class FabricPlayerData {
    public static final String CHANNEL = "player_data";

    public static void register() {
        PlayerDataAccess.register();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((original, replacement, alive) -> sync(replacement));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> sync(player));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (PlayerNpcData.get(player).consumeDirty()) sync(player);
            }
        });
    }

    private static void sync(ServerPlayer player) {
        PlayerNpcData data = PlayerNpcData.get(player);
        data.consumeDirty();
        NbtTransfer.sendToPlayer(player, CHANNEL, data.clientTag());
    }
}

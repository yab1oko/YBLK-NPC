package com.ksorgh.yblknpc.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class NbtTransport {
    public static void register() {
        ModNetwork.register();
        ServerPlayNetworking.registerGlobalReceiver(ModNetwork.CHUNK,(payload,context) ->
                NbtTransfer.receiveOnServer(context.player(),payload.packet()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> NbtTransfer.forget(handler.player.getUUID()));
    }
    static void toClient(ServerPlayer player, NbtChunkPacket chunk) {
        ServerPlayNetworking.send(player,new ModNetwork.Data<>(ModNetwork.CHUNK,chunk));
    }
    static void toServer(NbtChunkPacket chunk) { ClientNbtTransport.send(chunk); }
}

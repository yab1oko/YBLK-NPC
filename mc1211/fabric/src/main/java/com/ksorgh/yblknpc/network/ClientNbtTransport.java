package com.ksorgh.yblknpc.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ClientNbtTransport {
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.CHUNK,(payload,context) ->
                NbtTransfer.receiveOnClient(payload.packet()));
    }
    static void send(NbtChunkPacket chunk) {
        ClientPlayNetworking.send(new ModNetwork.Data<>(ModNetwork.CHUNK,chunk));
    }
}

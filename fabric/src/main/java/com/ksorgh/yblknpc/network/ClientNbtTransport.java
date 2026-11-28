package com.ksorgh.yblknpc.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ClientNbtTransport {
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(NbtTransport.CHANNEL,(client,handler,buf,reply) -> {
            var chunk = NbtChunkPacket.decode(buf);
            client.execute(() -> NbtTransfer.receiveOnClient(chunk));
        });
    }
    static void send(NbtChunkPacket chunk) {
        ClientPlayNetworking.send(NbtTransport.CHANNEL,NbtTransport.encode(chunk));
    }
}

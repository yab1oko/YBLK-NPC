package com.ksorgh.yblknpc.network;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class NbtTransport {
    static final ResourceLocation CHANNEL = new ResourceLocation("yblk_npc", "nbt_v9");
    static FriendlyByteBuf encode(NbtChunkPacket chunk) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        chunk.encode(buf);
        return buf;
    }
    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(CHANNEL,(server, player, handler, buf, reply) -> {
            var chunk = NbtChunkPacket.decode(buf);
            server.execute(() -> NbtTransfer.receiveOnServer(player,chunk));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> NbtTransfer.forget(handler.player.getUUID()));
    }
    static void toClient(ServerPlayer player, NbtChunkPacket chunk) {
        ServerPlayNetworking.send(player, CHANNEL, encode(chunk));
    }
    static void toServer(NbtChunkPacket chunk) { ClientNbtTransport.send(chunk); }
}

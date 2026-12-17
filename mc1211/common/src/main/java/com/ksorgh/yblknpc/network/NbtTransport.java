package com.ksorgh.yblknpc.network;

import net.minecraft.server.level.ServerPlayer;

final class NbtTransport {
    static void toServer(NbtChunkPacket chunk) { ModNetwork.sendToServer(chunk); }
    static void toClient(ServerPlayer player, NbtChunkPacket chunk) { ModNetwork.sendTo(player,new NbtChunkPacket.ToClient(chunk)); }
}

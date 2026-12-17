package com.ksorgh.yblknpc.network;

import net.minecraft.nbt.CompoundTag;

public final class ClientNpcActions {
    private ClientNpcActions() {}
    public static void send(int id, String action, CompoundTag data) {
        ModNetwork.sendToServer(new NpcActionPacket(id, action, data));
    }
}

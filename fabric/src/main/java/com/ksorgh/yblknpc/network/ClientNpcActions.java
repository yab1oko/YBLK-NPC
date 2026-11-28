package com.ksorgh.yblknpc.network;

import net.minecraft.nbt.CompoundTag;

public final class ClientNpcActions {
    private ClientNpcActions() {}
    public static void send(int id, String action, CompoundTag data) {
        var tag = new CompoundTag();
        tag.putInt("Entity", id);
        tag.putString("Action", action);
        tag.put("Data", data);
        NbtTransfer.sendToServer("editor_action", tag);
    }
}

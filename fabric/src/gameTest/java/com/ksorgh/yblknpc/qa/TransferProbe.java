package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.network.NbtTransfer;
import net.minecraft.nbt.CompoundTag;

public final class TransferProbe {
    static CompoundTag payload() {
        byte[] bytes = new byte[90000];
        new java.util.Random(42).nextBytes(bytes);
        var result = new CompoundTag();
        result.putByteArray("Payload", bytes);
        return result;
    }
    public static void server() {
        NbtTransfer.registerServer("qa_roundtrip", (player,tag) -> {
            if (payload().equals(tag)) NbtTransfer.sendToPlayer(player,"qa_roundtrip",tag);
        });
    }
}

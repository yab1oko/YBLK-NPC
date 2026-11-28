package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.network.NbtTransfer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public final class ClientTransferProbe {
    public static void init() {
        int[] ticks = {0};
        NbtTransfer.registerClient("qa_roundtrip", tag -> {
            if (!TransferProbe.payload().equals(tag)) throw new AssertionError("Corrupt NBT echo");
            System.out.println("PASS: Fabric client/server NBT round trip, 90000 bytes");
            Minecraft.getInstance().stop();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++ticks[0] > 2400) throw new AssertionError("Fabric NBT echo timeout");
            if (client.player != null && !client.player.getTags().contains("qa_sent")) {
                client.player.addTag("qa_sent");
                NbtTransfer.sendToServer("qa_roundtrip", TransferProbe.payload());
            }
        });
    }
}

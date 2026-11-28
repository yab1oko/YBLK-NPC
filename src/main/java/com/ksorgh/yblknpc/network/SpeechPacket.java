package com.ksorgh.yblknpc.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;


import java.util.function.Consumer;


/** An NPC says a line: shown as a speech bubble (or in chat, if the player turned bubbles off). */
public record SpeechPacket(int entity, Component text, int ticks) {
    private static Consumer<SpeechPacket> clientHandler = packet -> {
    };

    /** Set by the client setup, so this common class never refers to client code. */
    public static void setClientHandler(Consumer<SpeechPacket> handler) {
        clientHandler = handler;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeComponent(text);
        buf.writeVarInt(ticks);
    }

    public static SpeechPacket decode(FriendlyByteBuf buf) {
        return new SpeechPacket(buf.readVarInt(), buf.readComponent(), Math.min(buf.readVarInt(), 20 * 60));
    }

    public static void handle(SpeechPacket packet) {
        clientHandler.accept(packet);
    }
}

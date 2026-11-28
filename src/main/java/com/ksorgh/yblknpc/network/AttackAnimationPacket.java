package com.ksorgh.yblknpc.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * An NPC starts a Better Combat attack: which of Better Combat's animations to play, with which hand, how long the
 * attack takes (ticks) and how much of it is the upswing - the same values Better Combat sends for players.
 */
public record AttackAnimationPacket(int entity, String animation, boolean offHand, boolean twoHanded, float length, float upswing) {
    private static Consumer<AttackAnimationPacket> clientHandler = packet -> {
    };

    /** Set by the client setup when Better Combat is installed, so this common class never refers to client code. */
    public static void setClientHandler(Consumer<AttackAnimationPacket> handler) {
        clientHandler = handler;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeUtf(animation, 256);
        buf.writeBoolean(offHand);
        buf.writeBoolean(twoHanded);
        buf.writeFloat(length);
        buf.writeFloat(upswing);
    }

    public static AttackAnimationPacket decode(FriendlyByteBuf buf) {
        return new AttackAnimationPacket(buf.readVarInt(), buf.readUtf(256), buf.readBoolean(), buf.readBoolean(),
                Math.max(1.0F, Math.min(buf.readFloat(), 200.0F)), Math.max(0.0F, Math.min(buf.readFloat(), 1.0F)));
    }

    public static void handle(AttackAnimationPacket packet, Supplier<NetworkEvent.Context> context) {
        clientHandler.accept(packet);
    }
}

package com.ksorgh.yblknpc.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Plays (or stops) a sound given by id on a client: a registered sound or a user's {@code file:} sound, at an entity
 * or a position. Sounds with a key can be stopped later with the same key.
 */
public record CustomSoundPacket(String sound, SoundSource source, float volume, float pitch, int entity, double x, double y,
                                double z, String key, boolean stop) {
    private static Consumer<CustomSoundPacket> clientHandler = packet -> {
    };

    /** Set by the client setup, so this common class never refers to client code. */
    public static void setClientHandler(Consumer<CustomSoundPacket> handler) {
        clientHandler = handler;
    }

    public static CustomSoundPacket stopKey(String key) {
        return new CustomSoundPacket("", SoundSource.MASTER, 0, 0, -1, 0, 0, 0, key, true);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(sound, 256);
        buf.writeEnum(source);
        buf.writeFloat(volume);
        buf.writeFloat(pitch);
        buf.writeVarInt(entity);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeUtf(key, 64);
        buf.writeBoolean(stop);
    }

    public static CustomSoundPacket decode(FriendlyByteBuf buf) {
        return new CustomSoundPacket(buf.readUtf(256), buf.readEnum(SoundSource.class), buf.readFloat(), buf.readFloat(),
                buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readUtf(64), buf.readBoolean());
    }

    public static void handle(CustomSoundPacket packet, Supplier<NetworkEvent.Context> context) {
        clientHandler.accept(packet);
    }
}

package com.ksorgh.yblknpc.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * One piece of a compressed NBT payload; see {@link NbtTransfer}. Serverbound and clientbound chunks are separate
 * classes because a channel identifies packet types by class.
 */
public record NbtChunkPacket(String channel, int transferId, int index, int total, byte[] data) {
    // Serverbound custom payloads are capped at 32767 bytes, so chunks stay well below that.
    public static final int MAX_CHUNK = 30000;

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(channel, 64);
        buf.writeVarInt(transferId);
        buf.writeVarInt(index);
        buf.writeVarInt(total);
        buf.writeByteArray(data);
    }

    public static NbtChunkPacket decode(FriendlyByteBuf buf) {
        return new NbtChunkPacket(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readByteArray(MAX_CHUNK));
    }

    public static void handleOnServer(NbtChunkPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer sender = context.get().getSender();
        if (sender != null) {
            NbtTransfer.receiveOnServer(sender, packet);
        }
    }

    /** The clientbound twin of {@link NbtChunkPacket}. */
    public record ToClient(NbtChunkPacket chunk) {
        public void encode(FriendlyByteBuf buf) {
            chunk.encode(buf);
        }

        public static ToClient decode(FriendlyByteBuf buf) {
            return new ToClient(NbtChunkPacket.decode(buf));
        }

        public static void handle(ToClient packet, Supplier<NetworkEvent.Context> context) {
            NbtTransfer.receiveOnClient(packet.chunk());
        }
    }
}

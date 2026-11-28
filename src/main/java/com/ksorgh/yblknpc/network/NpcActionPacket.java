package com.ksorgh.yblknpc.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import com.ksorgh.yblknpc.entity.NpcActions;

import java.util.function.Supplier;

/** A small editor command for one NPC (open its inventory, set home, remove…); see {@link NpcActions}. */
public record NpcActionPacket(int entityId, String action, CompoundTag data) {
    public NpcActionPacket(int entityId, String action) {
        this(entityId, action, new CompoundTag());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeUtf(action, 64);
        buf.writeNbt(data);
    }

    public static NpcActionPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        String action = buf.readUtf(64);
        CompoundTag data = buf.readNbt();
        return new NpcActionPacket(id, action, data != null ? data : new CompoundTag());
    }

    public static void handle(NpcActionPacket packet, Supplier<NetworkEvent.Context> context) {
        ServerPlayer player = context.get().getSender();
        if (player != null) {
            NpcActions.handle(player, packet.entityId(), packet.action(), packet.data());
        }
    }
}

package com.ksorgh.yblknpc.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import com.ksorgh.yblknpc.YblkNpc;

/**
 * The mod's only channel. Bump {@link #PROTOCOL} whenever a packet layout changes: clients and servers with a
 * different version refuse to connect instead of misreading each other.
 */
public final class ModNetwork {
    public static final String PROTOCOL = "9";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            YblkNpc.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModNetwork() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(NbtChunkPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(NbtChunkPacket::encode).decoder(NbtChunkPacket::decode)
                .consumerMainThread((packet, context) -> {
                    ServerPlayer sender = context.get().getSender();
                    if (sender != null) NbtTransfer.receiveOnServer(sender, packet);
                }).add();
        CHANNEL.messageBuilder(NbtChunkPacket.ToClient.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(NbtChunkPacket.ToClient::encode).decoder(NbtChunkPacket.ToClient::decode)
                .consumerMainThread((packet, context) -> NbtTransfer.receiveOnClient(packet.chunk())).add();
        CHANNEL.messageBuilder(NpcActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(NpcActionPacket::encode).decoder(NpcActionPacket::decode)
                .consumerMainThread(NpcActionPacket::handle).add();
        CHANNEL.messageBuilder(SpeechPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SpeechPacket::encode).decoder(SpeechPacket::decode)
                .consumerMainThread((packet, context) -> SpeechPacket.handle(packet)).add();
        CHANNEL.messageBuilder(CustomSoundPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CustomSoundPacket::encode).decoder(CustomSoundPacket::decode)
                .consumerMainThread((packet, context) -> CustomSoundPacket.handle(packet)).add();
        CHANNEL.messageBuilder(AttackAnimationPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AttackAnimationPacket::encode).decoder(AttackAnimationPacket::decode)
                .consumerMainThread((packet, context) -> AttackAnimationPacket.handle(packet)).add();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendTo(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToTracking(Entity entity, Object packet) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), packet);
    }

    public static void sendToAll(Object packet) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), packet);
    }
}

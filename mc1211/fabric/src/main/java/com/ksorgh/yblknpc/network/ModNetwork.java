package com.ksorgh.yblknpc.network;

import com.ksorgh.yblknpc.YblkNpc;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class ModNetwork {
    public record Data<T>(Type<Data<T>> type,T packet) implements CustomPacketPayload {}

    public static final CustomPacketPayload.Type<Data<AttackAnimationPacket>> ATTACK = channel("attack_animation");
    public static final CustomPacketPayload.Type<Data<SpeechPacket>> SPEECH = channel("speech");
    public static final CustomPacketPayload.Type<Data<CustomSoundPacket>> SOUND = channel("custom_sound");
    static final CustomPacketPayload.Type<Data<NbtChunkPacket>> CHUNK = channel("nbt_v10");

    private static <T> CustomPacketPayload.Type<Data<T>> channel(String id) {
        return new CustomPacketPayload.Type<>(YblkNpc.id(id));
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(ATTACK,StreamCodec.of((buf,p)->p.packet.encode(buf),
                buf->new Data<>(ATTACK,AttackAnimationPacket.decode(buf))));
        PayloadTypeRegistry.playS2C().register(SPEECH,StreamCodec.of((buf,p)->p.packet.encode(buf),
                buf->new Data<>(SPEECH,SpeechPacket.decode(buf))));
        PayloadTypeRegistry.playS2C().register(SOUND,StreamCodec.of((buf,p)->p.packet.encode(buf),
                buf->new Data<>(SOUND,CustomSoundPacket.decode(buf))));
        StreamCodec<RegistryFriendlyByteBuf,Data<NbtChunkPacket>> chunk=StreamCodec.of((buf,p)->p.packet.encode(buf),
                buf->new Data<>(CHUNK,NbtChunkPacket.decode(buf)));
        PayloadTypeRegistry.playS2C().register(CHUNK,chunk);
        PayloadTypeRegistry.playC2S().register(CHUNK,chunk);
    }

    public static void sendTo(ServerPlayer player, SpeechPacket packet) {
        ServerPlayNetworking.send(player,new Data<>(SPEECH,packet));
    }
    public static void sendTo(ServerPlayer player, CustomSoundPacket packet) {
        ServerPlayNetworking.send(player,new Data<>(SOUND,packet));
    }
    public static void sendToTracking(Entity npc, AttackAnimationPacket packet) {
        var encoded = new Data<>(ATTACK,packet);
        for (var player : PlayerLookup.tracking(npc)) ServerPlayNetworking.send(player,encoded);
    }
}

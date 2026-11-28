package com.ksorgh.yblknpc.network;

import com.ksorgh.yblknpc.YblkNpc;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public final class ModNetwork {
    public static final ResourceLocation ATTACK = YblkNpc.id("attack_animation");

    public static final ResourceLocation SPEECH = YblkNpc.id("speech");
    public static void sendTo(net.minecraft.server.level.ServerPlayer player, SpeechPacket packet) {
        var buf = PacketByteBufs.create();
        packet.encode(buf);
        ServerPlayNetworking.send(player,SPEECH,buf);
    }
    public static final ResourceLocation SOUND = YblkNpc.id("custom_sound");
    public static void sendTo(net.minecraft.server.level.ServerPlayer player, CustomSoundPacket packet) {
        var buf = PacketByteBufs.create();
        packet.encode(buf);
        ServerPlayNetworking.send(player,SOUND,buf);
    }
    public static void sendToTracking(Entity npc, AttackAnimationPacket packet) {
        for (var player : PlayerLookup.tracking(npc)) {
            var buffer = PacketByteBufs.create();
            packet.encode(buffer);
            ServerPlayNetworking.send(player, ATTACK, buffer);
        }
    }
}

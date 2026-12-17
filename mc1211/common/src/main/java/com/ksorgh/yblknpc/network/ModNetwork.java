package com.ksorgh.yblknpc.network;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Separate packet types for each direction. Decoders reject messages from the wrong side. */
public final class ModNetwork {
    public static final String PROTOCOL="10";
    private ModNetwork() {}

    private record Request(Object value) implements CustomPacketPayload {
        static final Type<Request> ID=new Type<>(YblkNpc.id("request"));
        public Type<Request> type(){ return ID; }
        void write(RegistryFriendlyByteBuf out) {
            switch(value) {
                case NbtChunkPacket part -> { out.writeByte(0); part.encode(out); }
                case NpcActionPacket action -> { out.writeByte(1); action.encode(out); }
                default -> throw new IllegalArgumentException("Invalid request");
            }
        }
        static Request read(RegistryFriendlyByteBuf in) {
            return new Request(switch(in.readUnsignedByte()) {
                case 0 -> NbtChunkPacket.decode(in);
                case 1 -> NpcActionPacket.decode(in);
                default -> throw new IllegalArgumentException("Unknown request");
            });
        }
    }

    private record Update(Object value) implements CustomPacketPayload {
        static final Type<Update> ID=new Type<>(YblkNpc.id("update"));
        public Type<Update> type(){ return ID; }
        void write(RegistryFriendlyByteBuf out) {
            switch(value) {
                case NbtChunkPacket.ToClient part -> { out.writeByte(0); part.encode(out); }
                case SpeechPacket speech -> { out.writeByte(1); speech.encode(out); }
                case CustomSoundPacket sound -> { out.writeByte(2); sound.encode(out); }
                case AttackAnimationPacket animation -> { out.writeByte(3); animation.encode(out); }
                default -> throw new IllegalArgumentException("Invalid update");
            }
        }
        static Update read(RegistryFriendlyByteBuf in) {
            return new Update(switch(in.readUnsignedByte()) {
                case 0 -> NbtChunkPacket.ToClient.decode(in);
                case 1 -> SpeechPacket.decode(in);
                case 2 -> CustomSoundPacket.decode(in);
                case 3 -> AttackAnimationPacket.decode(in);
                default -> throw new IllegalArgumentException("Unknown update");
            });
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar(PROTOCOL);
        registrar.playToServer(Request.ID, StreamCodec.ofMember(Request::write,Request::read),(packet,context)->{
            ServerPlayer sender=(ServerPlayer)context.player();
            switch(packet.value) {
                case NbtChunkPacket part -> NbtTransfer.receiveOnServer(sender,part);
                case NpcActionPacket action -> NpcActionPacket.handle(action,sender);
                default -> throw new IllegalArgumentException("Unknown request");
            }
        });
        registrar.playToClient(Update.ID, StreamCodec.ofMember(Update::write,Update::read),(packet,context)->{
            switch(packet.value) {
                case NbtChunkPacket.ToClient part -> NbtTransfer.receiveOnClient(part.chunk());
                case SpeechPacket speech -> SpeechPacket.handle(speech);
                case CustomSoundPacket sound -> CustomSoundPacket.handle(sound);
                case AttackAnimationPacket animation -> AttackAnimationPacket.handle(animation);
                default -> throw new IllegalArgumentException("Unknown update");
            }
        });
    }

    public static void sendToServer(Object message) { PacketDistributor.sendToServer(new Request(message)); }
    public static void sendTo(ServerPlayer player,Object message) { PacketDistributor.sendToPlayer(player,new Update(message)); }
    public static void sendToTracking(Entity entity,Object message) { PacketDistributor.sendToPlayersTrackingEntity(entity,new Update(message)); }
    public static void sendToAll(Object message) { PacketDistributor.sendToAllPlayers(new Update(message)); }
}

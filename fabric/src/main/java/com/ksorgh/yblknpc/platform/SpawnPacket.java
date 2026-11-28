package com.ksorgh.yblknpc.platform;

public final class SpawnPacket {
    private SpawnPacket() {}
    public static net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> of(net.minecraft.world.entity.Entity entity) {
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(entity);
    }
}

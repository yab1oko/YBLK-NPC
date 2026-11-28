package com.ksorgh.yblknpc.network;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;

/**
 * Sends NBT of any size in both directions: the tag is compressed, split into {@link NbtChunkPacket}s and
 * reassembled on the other side, then handed to the handler registered for its channel name.
 * Editor saves (dialogs, scripts, trades with item NBT) easily exceed the vanilla serverbound packet limit.
 */
public final class NbtTransfer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_COMPRESSED_BYTES = 4 * 1024 * 1024;
    private static final long MAX_UNCOMPRESSED_BYTES = 32L * 1024 * 1024;
    private static final int MAX_PENDING_PER_PLAYER = 8;

    private static final AtomicInteger NEXT_ID = new AtomicInteger();
    private static final Map<String, BiConsumer<ServerPlayer, CompoundTag>> SERVER_HANDLERS = new ConcurrentHashMap<>();
    private static final Map<String, Consumer<CompoundTag>> CLIENT_HANDLERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<Integer, Partial>> SERVER_PENDING = new ConcurrentHashMap<>();
    private static final Map<Integer, Partial> CLIENT_PENDING = new HashMap<>();

    private NbtTransfer() {
    }

    public static void registerServer(String channel, BiConsumer<ServerPlayer, CompoundTag> handler) {
        SERVER_HANDLERS.put(channel, handler);
    }

    public static void registerClient(String channel, Consumer<CompoundTag> handler) {
        CLIENT_HANDLERS.put(channel, handler);
    }

    public static void sendToServer(String channel, CompoundTag tag) {
        for (NbtChunkPacket packet : split(channel, tag)) {
            ModNetwork.sendToServer(packet);
        }
    }

    public static void sendToPlayer(ServerPlayer player, String channel, CompoundTag tag) {
        for (NbtChunkPacket packet : split(channel, tag)) {
            ModNetwork.sendTo(player, new NbtChunkPacket.ToClient(packet));
        }
    }

    private static NbtChunkPacket[] split(String channel, CompoundTag tag) {
        byte[] bytes;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.writeCompressed(tag, out);
            bytes = out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not serialize NBT for " + channel, e);
        }
        int id = NEXT_ID.incrementAndGet();
        int total = Math.max(1, (bytes.length + NbtChunkPacket.MAX_CHUNK - 1) / NbtChunkPacket.MAX_CHUNK);
        NbtChunkPacket[] packets = new NbtChunkPacket[total];
        for (int i = 0; i < total; i++) {
            int from = i * NbtChunkPacket.MAX_CHUNK;
            int to = Math.min(bytes.length, from + NbtChunkPacket.MAX_CHUNK);
            packets[i] = new NbtChunkPacket(channel, id, i, total, Arrays.copyOfRange(bytes, from, to));
        }
        return packets;
    }

    static void receiveOnServer(ServerPlayer player, NbtChunkPacket packet) {
        BiConsumer<ServerPlayer, CompoundTag> handler = SERVER_HANDLERS.get(packet.channel());
        if (handler == null || !validHeader(packet)) {
            return;
        }
        Map<Integer, Partial> pending = SERVER_PENDING.computeIfAbsent(player.getUUID(), uuid -> new HashMap<>());
        if (!pending.containsKey(packet.transferId()) && pending.size() >= MAX_PENDING_PER_PLAYER) {
            LOGGER.warn("Dropping NBT transfer from {}: too many unfinished transfers", player.getGameProfile().getName());
            pending.clear();
            return;
        }
        CompoundTag tag = accept(pending, packet);
        if (tag != null) {
            try {
                handler.accept(player, tag);
            } catch (RuntimeException e) {
                LOGGER.error("Failed to handle '{}' from {}", packet.channel(), player.getGameProfile().getName(), e);
            }
        }
    }

    static void receiveOnClient(NbtChunkPacket packet) {
        Consumer<CompoundTag> handler = CLIENT_HANDLERS.get(packet.channel());
        if (handler == null || !validHeader(packet)) {
            return;
        }
        CompoundTag tag = accept(CLIENT_PENDING, packet);
        if (tag != null) {
            handler.accept(tag);
        }
    }

    public static void forget(UUID player) {
        SERVER_PENDING.remove(player);
    }

    private static boolean validHeader(NbtChunkPacket packet) {
        return packet.total() > 0 && packet.index() >= 0 && packet.index() < packet.total()
                && (long) packet.total() * NbtChunkPacket.MAX_CHUNK <= MAX_COMPRESSED_BYTES + NbtChunkPacket.MAX_CHUNK;
    }

    private static CompoundTag accept(Map<Integer, Partial> pending, NbtChunkPacket packet) {
        Partial partial = pending.computeIfAbsent(packet.transferId(), id -> new Partial(packet.channel(), packet.total()));
        if (partial.chunks.length != packet.total() || !partial.channel.equals(packet.channel())) {
            pending.remove(packet.transferId());
            return null;
        }
        if (partial.chunks[packet.index()] == null) {
            partial.chunks[packet.index()] = packet.data();
            partial.received++;
        }
        if (partial.received < partial.chunks.length) {
            return null;
        }
        pending.remove(packet.transferId());
        ByteArrayOutputStream joined = new ByteArrayOutputStream();
        for (byte[] chunk : partial.chunks) {
            joined.writeBytes(chunk);
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(new ByteArrayInputStream(joined.toByteArray()))))) {
            return NbtIo.read(in, new NbtAccounter(MAX_UNCOMPRESSED_BYTES));
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Discarding malformed NBT transfer on '{}'", packet.channel(), e);
            return null;
        }
    }

    private static final class Partial {
        final String channel;
        final byte[][] chunks;
        int received;

        Partial(String channel, int total) {
            this.channel = channel;
            this.chunks = new byte[total][];
        }
    }
}

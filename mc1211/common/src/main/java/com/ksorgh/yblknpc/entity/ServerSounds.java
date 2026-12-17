package com.ksorgh.yblknpc.entity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.network.CustomSoundPacket;
import com.ksorgh.yblknpc.network.ModNetwork;

/**
 * Plays sounds chosen in the editor: registered sounds through the level as usual, the users' {@code file:} sounds by
 * telling nearby clients to play the file (clients without it stay silent).
 */
public final class ServerSounds {
    private ServerSounds() {
    }

    /** A registered sound event for the id, or null for file sounds and unknown ids. */
    @Nullable
    public static SoundEvent registered(String id) {
        if (id.isEmpty() || FileKind.isFileId(id)) {
            return null;
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key != null ? BuiltInRegistries.SOUND_EVENT.getOptional(key).orElse(null) : null;
    }

    public static void play(Entity at, String id, SoundSource source, float volume, float pitch) {
        play(at, id, source, volume, pitch, "");
    }

    /** Plays at the entity; a non-empty key lets the sound be stopped later with {@link #stop}. */
    public static void play(Entity at, String id, SoundSource source, float volume, float pitch, String key) {
        if (id.isEmpty() || !(at.level() instanceof ServerLevel level)) {
            return;
        }
        if (!FileKind.isFileId(id)) {
            SoundEvent event = registered(id);
            if (event != null) {
                level.playSound(null, at.getX(), at.getY(), at.getZ(), event, source, volume, pitch);
            }
            return;
        }
        CustomSoundPacket packet = new CustomSoundPacket(id, source, volume, pitch, at.getId(), at.getX(), at.getY(), at.getZ(), key, false);
        double range = Math.max(16.0, 16.0 * volume);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) <= range * range) {
                ModNetwork.sendTo(player, packet);
            }
        }
    }

    public static void stop(Entity at, String key, double range) {
        if (!(at.level() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) <= range * range) {
                ModNetwork.sendTo(player, CustomSoundPacket.stopKey(key));
            }
        }
    }
}

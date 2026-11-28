package com.ksorgh.yblknpc.client.files;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.network.CustomSoundPacket;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Plays sounds given as an id: a registered sound event, or {@code file:<name>} for an OGG file of the user.
 * A missing file is requested from the server and simply not heard this time.
 */
public final class ClientSounds {
    /** Sounds started by the server, so it can stop them again (bard songs). */
    private static final Map<String, SoundInstance> KEYED = new HashMap<>();

    private ClientSounds() {
    }

    @Nullable
    public static SoundInstance create(String id, SoundSource source, float volume, float pitch, double x, double y, double z,
                                       boolean relative) {
        String fileName = FileKind.fileName(id);
        if (fileName != null) {
            Path file = ClientFiles.find(FileKind.SOUNDS, fileName);
            return file != null ? new FileSoundInstance(file, source, volume, pitch, x, y, z, relative) : null;
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        SoundEvent event = key != null ? BuiltInRegistries.SOUND_EVENT.getOptional(key).orElse(null) : null;
        if (event == null) {
            return null;
        }
        return new SimpleSoundInstance(event.getLocation(), source, volume, pitch, SoundInstance.createUnseededRandom(), false, 0,
                relative ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR, x, y, z, relative);
    }

    /** A sound heard everywhere in the interface, e.g. a preview in the file picker. */
    @Nullable
    public static SoundInstance playUi(String id, float volume) {
        return playUi(id, SoundSource.MASTER, volume);
    }

    /** As {@link #playUi(String, float)} in a given volume category, e.g. VOICE for dialog voice-overs. */
    @Nullable
    public static SoundInstance playUi(String id, SoundSource source, float volume) {
        if (id.isEmpty()) {
            return null;
        }
        SoundInstance instance = create(id, source, volume, 1.0F, 0, 0, 0, true);
        if (instance != null) {
            Minecraft.getInstance().getSoundManager().play(instance);
        }
        return instance;
    }

    public static void stop(@Nullable SoundInstance instance) {
        if (instance != null) {
            Minecraft.getInstance().getSoundManager().stop(instance);
        }
    }

    public static void onPacket(CustomSoundPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (packet.stop()) {
            stop(KEYED.remove(packet.key()));
            return;
        }
        double x = packet.x();
        double y = packet.y();
        double z = packet.z();
        if (packet.entity() >= 0) {
            Entity entity = mc.level.getEntity(packet.entity());
            if (entity != null) {
                x = entity.getX();
                y = entity.getY();
                z = entity.getZ();
            }
        }
        SoundInstance instance = create(packet.sound(), packet.source(), packet.volume(), packet.pitch(), x, y, z, false);
        if (instance == null) {
            return;
        }
        if (!packet.key().isEmpty()) {
            stop(KEYED.put(packet.key(), instance));
        }
        mc.getSoundManager().play(instance);
    }
}

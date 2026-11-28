package com.ksorgh.yblknpc.client.files;

import com.mojang.blaze3d.audio.OggAudioStream;
import net.minecraft.Util;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import com.ksorgh.yblknpc.YblkNpc;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** A sound played straight from an OGG Vorbis file of the user, streamed through the game's sound engine. */
public class FileSoundInstance extends AbstractSoundInstance {
    private static final ResourceLocation ID = YblkNpc.id("file_sound");
    private final Path file;

    public FileSoundInstance(Path file, SoundSource source, float volume, float pitch, double x, double y, double z, boolean relative) {
        super(ID, source, SoundInstance.createUnseededRandom());
        this.file = file;
        this.volume = volume;
        this.pitch = pitch;
        this.x = x;
        this.y = y;
        this.z = z;
        this.relative = relative;
        this.attenuation = relative ? Attenuation.NONE : Attenuation.LINEAR;
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        // Not a registered sound: describe the file as a streamed sound of our own.
        sound = new Sound(ID.toString(), ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1, Sound.Type.FILE, true, false,
                Math.max(16, (int) (16 * volume)));
        return new WeighedSoundEvents(ID, null);
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new OggAudioStream(new BufferedInputStream(Files.newInputStream(file)));
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor());
    }
}

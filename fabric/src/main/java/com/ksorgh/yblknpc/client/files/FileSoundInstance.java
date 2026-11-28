package com.ksorgh.yblknpc.client.files;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceLocation;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public final class FileSoundInstance extends FileSoundBase implements net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance {
    public FileSoundInstance(Path file, SoundSource source, float volume, float pitch, double x, double y, double z, boolean relative) {
        super(file,source,volume,pitch,x,y,z,relative);
    }
    @Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary buffers, ResourceLocation id, boolean looping) { return stream(); }
}

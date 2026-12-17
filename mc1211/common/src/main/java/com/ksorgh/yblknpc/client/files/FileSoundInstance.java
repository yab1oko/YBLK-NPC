package com.ksorgh.yblknpc.client.files;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceLocation;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public final class FileSoundInstance extends FileSoundBase {
    public FileSoundInstance(Path file, SoundSource source, float volume, float pitch, double x, double y, double z, boolean relative) {
        super(file,source,volume,pitch,x,y,z,relative);
    }
    @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) { return stream(); }
}

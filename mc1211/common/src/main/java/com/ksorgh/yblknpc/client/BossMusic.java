package com.ksorgh.yblknpc.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.*;

/** Stops only the music instance belonging to this encounter. */
public final class BossMusic {
    private static final Map<UUID,SimpleSoundInstance> PLAYING=new HashMap<>();
    public static void receive(CompoundTag tag){if(!tag.hasUUID("Npc"))return;var id=tag.getUUID("Npc");var manager=Minecraft.getInstance().getSoundManager();var previous=PLAYING.remove(id);if(previous!=null)manager.stop(previous);if(tag.getBoolean("Stop"))return;var key=ResourceLocation.tryParse(tag.getString("Sound"));if(key==null||!BuiltInRegistries.SOUND_EVENT.containsKey(key))return;var sound=SimpleSoundInstance.forMusic(BuiltInRegistries.SOUND_EVENT.getOptional(key).orElse(null));PLAYING.put(id,sound);manager.play(sound);}
    public static void clear(){var manager=Minecraft.getInstance().getSoundManager();PLAYING.values().forEach(manager::stop);PLAYING.clear();}
}

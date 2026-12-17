package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** World-wide numeric variables for scripts and dialogs, stored in {@code data/yblk_npc_globals.dat}. */
public final class GlobalVariables extends SavedData {
    private static final String DATA_NAME = "yblk_npc_globals";
    private static final int MAX_VARIABLES = 4096;

    private final Map<String, Double> values = new LinkedHashMap<>();

    public static GlobalVariables get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(GlobalVariables::new, (tag, registries) -> GlobalVariables.load(tag),null), DATA_NAME);
    }

    private static GlobalVariables load(CompoundTag tag) {
        GlobalVariables variables = new GlobalVariables();
        CompoundTag values = tag.getCompound("Values");
        for (String key : values.getAllKeys()) {
            variables.values.put(key, values.getDouble(key));
        }
        return variables;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        CompoundTag values = new CompoundTag();
        this.values.forEach(values::putDouble);
        tag.put("Values", values);
        return tag;
    }

    public double get(String name) {
        return values.getOrDefault(name, 0.0);
    }

    public void set(String name, double value) {
        if (values.containsKey(name) || values.size() < MAX_VARIABLES) {
            values.put(name, value);
            setDirty();
        }
    }

    public Map<String, Double> all() {
        return Collections.unmodifiableMap(values);
    }
}

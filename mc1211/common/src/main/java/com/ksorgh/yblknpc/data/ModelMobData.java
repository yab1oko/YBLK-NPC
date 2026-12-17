package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;

/** Editable physical defaults of a source mob/imported model; opt-in for old NPCs. */
public final class ModelMobData implements SectionData {
    public boolean enabled;
    public float width = 0.6F, height = 1.8F, eyeHeight = 1.62F;
    public double speed = 0.25, reach = 2;
    public int cooldown = 20;
    public boolean flying, swimming = true, aquatic;

    @Override public void save(CompoundTag tag) {
        tag.putBoolean("Enabled", enabled);
        tag.putFloat("Width", width); tag.putFloat("Height", height); tag.putFloat("Eye", eyeHeight);
        tag.putDouble("Speed", speed); tag.putDouble("Reach", reach); tag.putInt("Cooldown", cooldown);
        tag.putBoolean("Flying", flying); tag.putBoolean("Swimming", swimming); tag.putBoolean("Aquatic", aquatic);
    }

    @Override public void load(CompoundTag tag) {
        enabled = tag.getBoolean("Enabled");
        width = NbtUtil.getFloat(tag, "Width", 0.6F, 0.05F, 32);
        height = NbtUtil.getFloat(tag, "Height", 1.8F, 0.05F, 32);
        eyeHeight = NbtUtil.getFloat(tag, "Eye", 1.62F, 0.01F, height);
        speed = NbtUtil.getDouble(tag, "Speed", 0.25, 0, 4);
        reach = NbtUtil.getDouble(tag, "Reach", 2, 0.1, 64);
        cooldown = NbtUtil.getInt(tag, "Cooldown", 20, 1, 1200);
        flying = tag.getBoolean("Flying"); swimming = !tag.contains("Swimming") || tag.getBoolean("Swimming");
        aquatic = tag.getBoolean("Aquatic");
    }
}

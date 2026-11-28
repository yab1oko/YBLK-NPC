package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/**
 * Smaller extras edited on the Behavior tab: random lines, sounds per event, ambient particles and a mount.
 * Empty sound ids keep the default sound.
 */
public final class ExtrasData implements SectionData {
    public static final int MAX_LINES = 32;

    public final List<String> chatLines = new ArrayList<>();
    /** Average seconds between two random lines. */
    public int chatInterval = 30;
    /** Random lines are only said while a player is this close. */
    public float chatRange = 12.0F;

    public String idleSound = "";
    public String hurtSound = "";
    public String deathSound = "";
    public String aggroSound = "";

    public String particle = "";
    /** Particles per second. */
    public int particleRate = 2;

    public boolean mounted;
    public String mountType = "minecraft:horse";
    /** Whether the mount leaves its own loot and experience when it dies (never the saddle or anything of the NPC). */
    public boolean mountLoot;

    public ExtrasData copy() {
        ExtrasData copy = new ExtrasData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.put("ChatLines", NbtUtil.strings(chatLines));
        tag.putInt("ChatInterval", chatInterval);
        tag.putFloat("ChatRange", chatRange);
        tag.putString("IdleSound", idleSound);
        tag.putString("HurtSound", hurtSound);
        tag.putString("DeathSound", deathSound);
        tag.putString("AggroSound", aggroSound);
        tag.putString("Particle", particle);
        tag.putInt("ParticleRate", particleRate);
        tag.putBoolean("Mounted", mounted);
        tag.putString("MountType", mountType);
        tag.putBoolean("MountLoot", mountLoot);
    }

    @Override
    public void load(CompoundTag tag) {
        chatLines.clear();
        chatLines.addAll(NbtUtil.getStrings(tag, "ChatLines", MAX_LINES, 256));
        chatInterval = NbtUtil.getInt(tag, "ChatInterval", 30, 2, 3600);
        chatRange = NbtUtil.getFloat(tag, "ChatRange", 12.0F, 2.0F, 32.0F);
        idleSound = NbtUtil.getString(tag, "IdleSound", "", 128);
        hurtSound = NbtUtil.getString(tag, "HurtSound", "", 128);
        deathSound = NbtUtil.getString(tag, "DeathSound", "", 128);
        aggroSound = NbtUtil.getString(tag, "AggroSound", "", 128);
        particle = NbtUtil.getString(tag, "Particle", "", 128);
        particleRate = NbtUtil.getInt(tag, "ParticleRate", 2, 1, 20);
        mounted = tag.getBoolean("Mounted");
        mountType = NbtUtil.getString(tag, "MountType", "minecraft:horse", 128);
        mountLoot = tag.getBoolean("MountLoot");
    }
}

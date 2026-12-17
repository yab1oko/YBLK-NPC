package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;

/**
 * One editable part of an NPC's configuration (a tab of the editor). The same class is used on the server,
 * where it is stored in the entity, and on the client, where the editor works on a copy.
 * {@link #load} must accept any input and clamp it, because the server reads what clients send.
 */
public interface SectionData {
    void save(CompoundTag tag);

    void load(CompoundTag tag);

    default CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        save(tag);
        return tag;
    }
}

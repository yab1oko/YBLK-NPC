package com.ksorgh.yblknpc.api.role;

import net.minecraft.nbt.CompoundTag;

/**
 * Per-NPC settings of an addon role: edited on the Role tab of the NPC editor and stored with the NPC. The same class
 * is used on the server and in the client editor. {@link #load} must accept any input and clamp it, because the server
 * reads what editors send.
 */
public interface RoleSettings {
    /** Settings of roles without any (the built-in roles keep theirs in the Role tab's own fields). */
    RoleSettings NONE = new RoleSettings() {
        @Override
        public void load(CompoundTag tag) {
        }

        @Override
        public void save(CompoundTag tag) {
        }
    };

    void load(CompoundTag tag);

    void save(CompoundTag tag);
}

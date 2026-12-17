package com.ksorgh.yblknpc.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

public final class EntityTags {
    public static CompoundTag get(Entity entity) {
        return entity.getPersistentData();
    }
}

package com.ksorgh.yblknpc.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

import com.ksorgh.yblknpc.YblkNpc;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

public final class EntityTags {
    private static final AttachmentType<CompoundTag> DATA = AttachmentRegistry.<CompoundTag>builder()
            .initializer(CompoundTag::new).persistent(CompoundTag.CODEC).buildAndRegister(YblkNpc.id("entity_data"));
    public static void register() {}
    public static CompoundTag get(Entity entity) {
        return entity.getAttachedOrCreate(DATA);
    }
}

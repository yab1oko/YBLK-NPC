package com.ksorgh.yblknpc.data;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public abstract class PlayerDataAccess {
    private static final AttachmentType<PlayerNpcData> DATA = AttachmentRegistry.<PlayerNpcData>builder()
            .initializer(PlayerNpcData::new)
            .persistent(CompoundTag.CODEC.xmap(tag -> {
                PlayerNpcData data = new PlayerNpcData();
                data.load(tag);
                return data;
            }, PlayerNpcData::save))
            .copyOnDeath()
            .buildAndRegister(ResourceLocation.fromNamespaceAndPath("yblk_npc", "player_data"));

    public static PlayerNpcData get(Player player) {
        return player.getAttachedOrCreate(DATA);
    }

    /** Register the attachment before Minecraft reads any player saves. */
    public static void register() {
    }
}

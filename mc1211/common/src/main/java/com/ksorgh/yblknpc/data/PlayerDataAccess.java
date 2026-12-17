package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import java.util.function.Supplier;

public abstract class PlayerDataAccess {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,YblkNpc.MODID);
    private static final Supplier<AttachmentType<PlayerNpcData>> DATA=TYPES.register("player_data",()->
            AttachmentType.builder(PlayerNpcData::new).serialize(CompoundTag.CODEC.xmap(tag->{
                var data=new PlayerNpcData();
                data.load(tag);
                return data;
            },PlayerNpcData::save)).build());

    public static PlayerNpcData get(Player player) { return player.getData(DATA); }
}

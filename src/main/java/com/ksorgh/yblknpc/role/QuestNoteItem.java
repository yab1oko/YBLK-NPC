package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.quest.Quest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A readable copy. The quest itself belongs to the player, never to the item. */
public final class QuestNoteItem extends Item {
    public QuestNoteItem() { super(new Properties().stacksTo(1)); }

    static ItemStack create(Quest quest,BoardPaper paper) {
        ItemStack note=new ItemStack(BuiltInRegistries.ITEM.get(YblkNpc.id("quest_note")));
        note.getOrCreateTag().putInt("CustomModelData",paper.model());
        note.setHoverName(Component.literal(quest.displayTitle()));
        note.getOrCreateTag().putString("Quest",quest.id);
        note.getOrCreateTag().putString("Text",quest.description);
        note.getOrCreateTag().putString("Return",quest.returnLabel().getString());
        note.getOrCreateTag().putInt("Xp",quest.rewardXp);
        if(!quest.rewardItems.isEmpty())note.getOrCreateTag().put("Reward",quest.rewardItems.get(0).save(new net.minecraft.nbt.CompoundTag()));
        return note;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        ItemStack note=player.getItemInHand(hand);
        if(!level.isClientSide && note.hasTag()) {
            var tag=new net.minecraft.nbt.CompoundTag();
            tag.putBoolean("Reading",true);
            tag.putString("Return",note.getTag().getString("Return"));
            tag.putString("Name",note.getHoverName().getString());
            tag.putString("Details",note.getTag().getString("Text"));
            tag.putInt("Xp",note.getTag().getInt("Xp"));
            if(note.getTag().contains("Reward"))tag.put("Reward",note.getTag().getCompound("Reward").copy());
            com.ksorgh.yblknpc.network.NbtTransfer.sendToPlayer((net.minecraft.server.level.ServerPlayer)player,PortOffice.CHANNEL,tag);
        }
        return InteractionResultHolder.sidedSuccess(note,level.isClientSide);
    }
}

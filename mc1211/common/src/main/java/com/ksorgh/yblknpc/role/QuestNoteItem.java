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
        note.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(paper.model()));
        note.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(quest.displayTitle()));
        var payload=new net.minecraft.nbt.CompoundTag();
        payload.putString("Quest",quest.id);
        payload.putString("Text",quest.description);
        payload.putString("Return",quest.returnLabel().getString());
        payload.putInt("Xp",quest.rewardXp);
        if(!quest.rewardItems.isEmpty())payload.put("Reward",com.ksorgh.yblknpc.platform.StackData.save(quest.rewardItems.get(0)));
        note.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(payload));
        return note;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        ItemStack note=player.getItemInHand(hand);
        if(!level.isClientSide && note.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) {
            var payload=com.ksorgh.yblknpc.platform.StackData.data(note);
            var tag=new net.minecraft.nbt.CompoundTag();
            tag.putBoolean("Reading",true);
            tag.putString("Return",payload.getString("Return"));
            tag.putString("Name",note.getHoverName().getString());
            tag.putString("Details",payload.getString("Text"));
            tag.putInt("Xp",payload.getInt("Xp"));
            if(payload.contains("Reward"))tag.put("Reward",payload.getCompound("Reward").copy());
            com.ksorgh.yblknpc.network.NbtTransfer.sendToPlayer((net.minecraft.server.level.ServerPlayer)player,PortOffice.CHANNEL,tag);
        }
        return InteractionResultHolder.sidedSuccess(note,level.isClientSide);
    }
}

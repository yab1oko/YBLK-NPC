package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.quest.QuestRewardChoices;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class QuestRewardScreen extends UiScreen {
    private final CompoundTag offer;private final List<ItemStack> items;private final Set<Integer> selected=new LinkedHashSet<>();private boolean submitted;
    public QuestRewardScreen(CompoundTag offer){super(Lang.gui("quest_rewards.title",offer.getString("Title")),null);this.offer=offer;this.items=NbtUtil.getCompounds(offer,"Items",18).stream().map(row->NbtUtil.getItem(row,"Item")).toList();}
    @Override protected void build(){
        int w=Math.min(width-16,420),h=Math.min(height-16,290),x=(width-w)/2,y=(height-h)/2;var panel=ui.root().add(new UiPanel().title(title));panel.setBounds(x,y,w,h);
        panel.add(new UiLabel(()->Lang.gui("quest_rewards.pick",offer.getInt("Count"),selected.size()))).setBounds(x+10,panel.contentTop()+4,w-20,14);
        var scroll=panel.add(new UiScrollPanel());int top=panel.contentTop()+23;scroll.setBounds(x+6,top,w-12,y+h-34-top);
        for(int i=0;i<items.size();i++){final int index=i;var item=items.get(i);int rowY=top+i*28;scroll.add(new UiItemIcon(item)).setBounds(x+12,rowY+3,20,20);
            scroll.add(new UiButton(item.getHoverName().copy().append(Component.literal(" ×"+item.getCount())),()->{if(!selected.remove(index)&&selected.size()<offer.getInt("Count"))selected.add(index);rebuild();}).selected(()->selected.contains(index))).setBounds(x+38,rowY,w-56,24);}
        int bw=(w-24)/2,by=y+h-26;panel.add(new UiButton(Lang.gui("common.cancel"),this::onClose).style(UiButton.Style.GHOST)).setBounds(x+10,by,bw,20);
        panel.add(new UiButton(Lang.gui("quest_rewards.confirm"),()->{submitted=true;var tag=new CompoundTag();tag.putUUID("Token",offer.getUUID("Token"));tag.putIntArray("Selected",selected.stream().mapToInt(Integer::intValue).toArray());NbtTransfer.sendToServer(QuestRewardChoices.CHOOSE,tag);onClose();}).style(UiButton.Style.PRIMARY).setEnabled(selected.size()==offer.getInt("Count"))).setBounds(x+14+bw,by,bw,20);
    }
    @Override public void onClose(){if(!submitted){var tag=new CompoundTag();tag.putUUID("Token",offer.getUUID("Token"));tag.putBoolean("Cancel",true);NbtTransfer.sendToServer(QuestRewardChoices.CHOOSE,tag);}super.onClose();}
}

package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.role.PortOffice;
import com.ksorgh.yblknpc.util.Lang;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

final class BoardEditorScreen extends Screen {
    private static final int PAPER=0xFFFFE6B1,INK=0xFF402D20,BRASS=0xFFEAC273;
    private static final int PAGE=5;
    private final CompoundTag data;
    private final List<CompoundTag> catalog=new ArrayList<>(),filtered=new ArrayList<>();
    private final Map<String,Integer> pool=new LinkedHashMap<>();
    private int left,top,w,split,start,limit;
    private boolean manual,personal;
    private String seconds,query="";
    private EditBox search,timer;
    private Button save,refill;
    private static Component tr(String id,Object... a){return Lang.gui("notice."+id,a);}

    BoardEditorScreen(CompoundTag tag) {
        super(tr("title"));
        data=tag;
        manual=tag.getBoolean("Manual");
        personal=tag.getBoolean("Personal");
        limit=tag.getInt("Limit");
        seconds=""+tag.getInt("Seconds");
        for(Tag item:tag.getList("Catalog",10))catalog.add((CompoundTag)item);
        for(Tag item:tag.getList("Pool",10)) {
            var q=(CompoundTag)item;
            pool.put(q.getString("Id"),q.getInt("Chance"));
        }
        pool.keySet().removeIf(id->catalog.stream().noneMatch(q->id.equals(q.getString("Id"))));
        catalog.sort(Comparator.comparing(q->q.getString("Name")));
        filter("");
    }

    private void filter(String text) {
        query=text;
        start=0;
        filtered.clear();
        for(var q:catalog)if((q.getString("Name")+" "+q.getString("Id")).toLowerCase(Locale.ROOT)
                .contains(text.strip().toLowerCase(Locale.ROOT)))filtered.add(q);
    }

    private Button button(int x,int y,int width,Component label,Runnable action) {
        return addRenderableWidget(new Button(x,y,width,17,label,b->action.run(),s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta) {
                int x=getX(),y=getY(),w=getWidth();
                g.fill(x,y,x+w,y+17,0xFF21170F);
                g.fill(x+1,y+1,x+w-1,y+16,active?(isHoveredOrFocused()?0xFF397E75:0xFF23534D):0xFF4F3C2D);
                g.fill(x+1,y+1,x+w-1,y+2,active?0xFF6FA398:0xFF795C43);
                g.drawCenteredString(font,font.plainSubstrByWidth(getMessage().getString(),w-4),x+w/2,y+5,active?PAPER:BRASS);
            }
        });
    }

    @Override protected void init() {
        w=Math.min(width-8,426);
        left=(width-w)/2;
        top=(height-220)/2;
        split=left+w-132;
        int x=split+6;
        button(x,top+29,117,tr(manual?"manual":"auto"),()->{manual=!manual;rebuildWidgets();});
        button(x,top+50,117,tr(personal?"personal":"shared"),()->{personal=!personal;rebuildWidgets();});
        button(x,top+83,20,Component.literal("−"),()->limit=Math.max(1,limit-1));
        button(x+97,top+83,20,Component.literal("+"),()->limit=Math.min(6,limit+1));
        timer=addRenderableWidget(new EditBox(font,x+1,top+118,115,15,tr("interval")));
        timer.setMaxLength(6);
        timer.setFilter(s->s.isEmpty() || s.matches("[0-9]{1,6}") && Integer.parseInt(s)<=604800);
        timer.setValue(seconds);
        timer.setResponder(s->seconds=s);
        search=addRenderableWidget(new EditBox(font,left+10,top+30,split-left-20,15,tr("search")));
        search.setHint(tr("search"));
        search.setMaxLength(64);
        search.setValue(query);
        search.setResponder(this::filter);
        search.setEditable(manual);
        button(left+9,top+169,27,Component.literal("<"),()->scroll(-PAGE)).active=manual;
        button(split-36,top+169,27,Component.literal(">"),()->scroll(PAGE)).active=manual;
        refill=button(x,top+169,117,tr("refill"),()->submit(true));
        save=button(x,top+195,117,tr("save"),()->submit(false));
        button(left+9,top+195,73,tr("cancel"),this::onClose);
    }

    private void submit(boolean now) {
        if(seconds.isBlank())return;
        var tag=new CompoundTag();
        tag.putString("Op","configure");
        tag.putLong("Board",data.getLong("Board"));
        tag.putLong("Revision",data.getLong("Revision"));
        tag.putInt("Limit",limit);
        tag.putInt("Seconds",Integer.parseInt(seconds));
        tag.putBoolean("Manual",manual);
        tag.putBoolean("Personal",personal);
        tag.putBoolean("Refill",now);
        var list=new ListTag();
        pool.forEach((id,chance)->{
            var q=new CompoundTag();
            q.putString("Id",id);
            q.putInt("Chance",chance);
            list.add(q);
        });
        tag.put("Pool",list);
        NbtTransfer.sendToServer(PortOffice.CHANNEL,tag);
        onClose();
    }

    private void scroll(int by) {
        start=Math.max(0,Math.min(start+by,Math.max(0,filtered.size()-1)/PAGE*PAGE));
    }

    private int row(double x,double y) {
        if(!manual || x<left+9 || x>=split-9 || y<top+50 || y>=top+50+PAGE*23)return -1;
        int i=start+(int)((y-top-50)/23);
        return i<filtered.size()?i:-1;
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        int i=row(x,y);
        if(i<0)return super.mouseClicked(x,y,button);
        var id=filtered.get(i).getString("Id");
        if(pool.containsKey(id) && x>=split-63) {
            int by=hasShiftDown()?1:10;
            int value=pool.get(id)+(x<split-36?-by:by);
            pool.put(id,Math.max(1,Math.min(100,value)));
        } else if(pool.remove(id)==null)pool.put(id,100);
        return true;
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double delta) {
        if(manual && x<split){scroll(delta<0?PAGE:-PAGE);return true;}
        return super.mouseScrolled(x,y,horizontal,delta);
    }
    @Override public boolean isPauseScreen(){return false;}

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial) {
        super.renderBackground(g,mx,my,partial);
        int right=left+w,mid=split+64;
        g.fill(left-2,top-2,right+2,top+222,0xFF170F0C);
        g.fill(left,top,right,top+220,0xFF523321);
        g.renderOutline(left,top,w,220,0xFFAF7842);
        g.fill(left+4,top+22,right-4,top+191,0xFF36271E);
        g.fill(split,top+25,split+1,top+188,0xFF916A40);
        g.drawCenteredString(font,title,left+w/2,top+7,BRASS);
        g.drawCenteredString(font,tr("amount"),mid,top+71,PAPER);
        g.drawCenteredString(font,""+limit,mid,top+88,BRASS);
        g.drawCenteredString(font,tr("interval"),mid,top+105,PAPER);
        g.drawCenteredString(font,tr("zero"),mid,top+140,BRASS);
        if(manual) {
            for(int j=0;j<PAGE && j+start<filtered.size();j++) {
                var q=filtered.get(start+j);
                int y=top+50+j*23;
                var chance=pool.get(q.getString("Id"));
                boolean hot=row(mx,my)==start+j;
                g.fill(left+9,y,split-9,y+21,hot?0xFFFFEDC1:chance==null?0xFFD8BA88:0xFFF2D6A0);
                g.renderItem(new ItemStack(chance==null?Items.PAPER:Items.WRITABLE_BOOK),left+12,y+2);
                g.drawString(font,font.plainSubstrByWidth(q.getString("Name"),split-left-(chance==null?44:98)),left+32,y+7,INK,false);
                if(chance!=null)g.drawString(font,"− "+chance+"% +",split-60,y+7,0xFF185044,false);
            }
            if(filtered.isEmpty())g.drawCenteredString(font,tr("none"),(left+split)/2,top+100,PAPER);
            g.drawCenteredString(font,(start/PAGE+1)+" / "+Math.max(1,(filtered.size()+PAGE-1)/PAGE),(left+split)/2,top+174,PAPER);
            g.drawString(font,tr("selected",pool.size()),left+87,top+200,PAPER);
        } else {
            g.drawWordWrap(font,tr("auto_help"),left+17,top+65,split-left-31,PAPER);
        }
        save.active=refill.active=!seconds.isBlank();
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        super.render(g,mx,my,partial);
        int i=row(mx,my);
        if(i>=0) {
            var q=filtered.get(i);
            g.renderComponentTooltip(font,List.of(Component.literal(q.getString("Name")),Component.literal(q.getString("Id")),
                    tr(mx>=split-63 && pool.containsKey(q.getString("Id"))?"odds":"toggle")),mx,my);
        }
    }
}

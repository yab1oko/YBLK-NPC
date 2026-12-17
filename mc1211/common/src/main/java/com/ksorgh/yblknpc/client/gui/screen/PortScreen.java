package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.role.PortOffice;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class PortScreen extends Screen {
    private static final int CREAM=0xFFFFF1D2,GOLD=0xFFFFCE78,MUTED=0xFFB7CFD2,TEAL=0xFF8DE4CF;
    private static final int INK=0xFF442A1A, FAINT=0xFF755135, VERMILION=0xFF912F1D;
    private CompoundTag data;
    private final boolean ships;
    private boolean group,land;
    private int selected,port=-1,left,top,w,split;
    private EditBox x,z;
    private String dx="",dz="";
    private ListTag rows(){return data.getList(ships?"Ships":"Quests",10);}
    private ListTag ports(){return data.getList("Ports",10);}
    private CompoundTag row(){return rows().getCompound(selected);}
    private static Component tr(String id,Object... a){return Lang.gui("port."+id,a);}

    public PortScreen(CompoundTag packet) {
        super(tr(packet.contains("Ships")?"fleet":"title"));
        ships=packet.contains("Ships");
        data=packet;
        selected=packet.getInt("Selected");
    }

    public static void open(CompoundTag packet) {
        var mc=Minecraft.getInstance();
        if(packet.contains("Catalog")) {
            mc.setScreen(new BoardEditorScreen(packet));
            return;
        }
        if(mc.screen instanceof PortScreen s && s.ships==packet.contains("Ships")
                && !packet.getBoolean("Reading") && !s.data.getBoolean("Reading")
                && s.data.getLong("Board")==packet.getLong("Board")) {
            var before=s.row();
            s.data=packet;
            s.selected=0;
            for(int i=0;i<s.rows().size();i++) {
                var other=s.rows().getCompound(i);
                if(s.ships ? before.hasUUID("Ship") && before.getUUID("Ship").equals(other.getUUID("Ship"))
                        : before.getString("Id").equals(other.getString("Id")))s.selected=i;
            }
            s.port=-1;
            s.rebuildWidgets();
        } else mc.setScreen(new PortScreen(packet));
    }

    @Override public boolean isPauseScreen(){return false;}
    private Button btn(Component label,int x,int y,int size,Runnable click) {
        return addRenderableWidget(new Button(x,y,size,18,label,b->click.run(),supplier->supplier.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
                int px=getX(), py=getY(), end=px+getWidth();
                boolean hot=isHoveredOrFocused() && active;
                int fill=hot?0xFF367D70:active?0xFF23534D:0xFF503829;
                g.fill(px,py,end,py+18,0xFF281811);
                g.fill(px+1,py+1,end-1,py+16,fill);
                g.fill(px+1,py+1,end-1,py+2,hot?GOLD:active?0xFF598D79:0xFF865F3A);
                g.drawCenteredString(font,font.plainSubstrByWidth(getMessage().getString(),getWidth()-6),
                    px+getWidth()/2,py+5,active?CREAM:GOLD);
            }
        });
    }
    private EditBox coord(String label,int px,int py,int size,String value) {
        EditBox field=new EditBox(font,px,py,size,16,Component.literal(label));
        field.setMaxLength(9);
        field.setFilter(v->v.matches("-?[0-9]{0,8}"));
        field.setValue(value);
        return addRenderableWidget(field);
    }
    @Override protected void init() {
        w=Math.min(width-10,440);
        left=(width-w)/2;
        top=(height-226)/2;
        split=left+(int)(w*.42);
        int right=left+w-9, r=split+9, size=right-r;
        if(data.getBoolean("Reading")) {
            btn(Lang.gui("common.done"),left+w/2-61,top+187,122,this::onClose);
            return;
        }
        btn(Component.literal("×"),right-22,top+6,22,this::onClose);
        if(rows().isEmpty())return;
        btn(Component.literal("<"),left+9,top+181,25,()->select(selected-1)).active=selected>0;
        btn(Component.literal(">"),split-31,top+181,25,()->select(selected+1)).active=selected+1<rows().size();
        if(!ships) {
            var state=row().getString("State");
            boolean active=state.equals("active")||state.equals("ready");
            if (active && !row().getBoolean("BoardOnly")) {
                btn(Component.literal(row().getString("Return")),r,top+180,size,()->{}).active=false;
            } else {
                btn(tr(active?"turn_in":"accept"),r,top+180,size,()->send(active?"turn_in":"accept")).active=
                    active || row().getBoolean("CanStart");
            }
            return;
        }
        int half=(size-3)/2;
        btn(tr(group?"group":"single"),r,top+92,half,()->{group=!group;rebuildWidgets();});
        btn(tr(land?"go_land":"stay"),r+half+3,top+92,half,()->{land=!land;rebuildWidgets();});
        var choice=port<0?tr("manual"):Component.literal(ports().getCompound(port).getString("Name"));
        if(!ports().isEmpty()) btn(Component.literal(font.plainSubstrByWidth(choice.getString(),size-24)+"  ›"),r,top+113,size,()->{
            port=port+1>=ports().size()?-1:port+1;rebuildWidgets();
        });
        if(port<0) {
            x=coord("X",r+12,top+137,half-13,dx);
            z=coord("Z",r+half+15,top+137,half-13,dz);
            x.setResponder(v->dx=v);
            z.setResponder(v->dz=v);
        }
        btn(tr("send"),r,top+158,size,()->send("sail"));
        btn(tr("stop"),r,top+180,half,()->send("stop"));
        btn(tr("land"),r+half+3,top+180,half,()->send("land"));
    }

    private void send(String op) {
        var t=new CompoundTag();
        if (!ships) t.putLong("Board",data.getLong("Board"));
        t.putString("Op",op);
        if(ships) {
            t.putUUID("Captain",row().getUUID("Captain"));
            t.putUUID("Ship",row().getUUID("Ship"));
            t.putBoolean("Group",group);
            if(op.equals("sail")) {
                t.putBoolean("Land",land);
                if(port>=0)t.putLong("Port",ports().getCompound(port).getLong("Pos"));
                else try {
                    t.putInt("X",Integer.parseInt(dx));
                    t.putInt("Z",Integer.parseInt(dz));
                } catch(NumberFormatException ex) {data.putString("Result","coords");return;}
            }
        } else t.putString("Id",row().getString("Id"));
        NbtTransfer.sendToServer(ships?PortOffice.FLEET_CHANNEL:PortOffice.CHANNEL,t);
    }

    private void select(int i) {
        if(i<0||i>=rows().size())return;
        selected=i;
        group=false;
        data.remove("Result");
        rebuildWidgets();
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(!data.getBoolean("Reading") && button==0 && mx>=left+8 && mx<split-4 && my>=top+48 && my<top+178) {
            select((selected/5)*5+(int)((my-top-48)/26));return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double delta) {
        if(mx<split){select(selected+(delta<0?1:-1));return true;}
        return super.mouseScrolled(mx,my,horizontal,delta);
    }
    private void line(GuiGraphics g,String value,int x,int y,int size,int color) {
        g.drawString(font,font.plainSubstrByWidth(value,size),x,y,color,false);
    }
    private void wrap(GuiGraphics g,Component text,int x,int y,int size,int limit) {
        int count=0;
        for(var part:font.split(text,size)){
            if(++count>limit)break;
            g.drawString(font,part,x,y,CREAM,false);y+=11;
        }
    }

    private void parchment(GuiGraphics g,int x,int y,int width,int h) {
        g.fill(x+1,y+2,x+width+2,y+h+3,0x990E0904);
        g.fill(x,y,x+width,y+h,0xFFAA7843);
        g.fill(x+1,y+1,x+width-1,y+h-1,0xFFDBAE69);
        g.fillGradient(x+3,y+3,x+width-3,y+h-3,0xFFFFEDB6,0xFFEAC486);
        for(int i=6;i<width-6;i+=7) {
            int v=(i*17%11)%3;
            g.fill(x+i,y+1,x+i+4,y+2+v,0xFFF4D796);
            g.fill(x+i,y+h-3-v,x+i+3,y+h-1,0xFFCB9A58);
        }
        int a=x+width-16, b=y+14;
        g.fill(a-5,b-3,a+5,b+4,0xFF742619);
        g.fill(a-3,b-5,a+3,b+6,0xFF742619);
        g.fill(a-4,b-3,a+4,b+3,0xFFC54126);
        g.fill(a-3,b-4,a+3,b+4,0xFFAF301E);
        g.fill(a-2,b-2,a+2,b-1,0xFFF89B51);
        g.fill(a-1,b-1,a+1,b+2,0xFFF89B51);
    }

    private void letter(GuiGraphics g,CompoundTag e,int x,int y,int width,int h) {
        parchment(g,x,y,width,h);
        int start=x+10, limit=width-20;
        line(g,e.getString("Name"),start,y+10,limit-16,VERMILION);
        g.fill(start,y+23,x+width-10,y+24,0xFFBD8D52);
        int at=y+30;
        if(!data.getBoolean("Reading")) {
            line(g,tr(e.getBoolean("CanStart")?"available":e.getString("State")).getString(),start,at,limit,0xFF235342);
            at+=14;
        }
        if (e.contains("Return") && !e.getString("Return").isBlank()) {
            line(g,e.getString("Return"),start,at,limit,VERMILION);
            at+=12;
        }
        int bottom=y+h-24;
        for(var part:font.split(Component.literal(e.getString("Details")),limit)){
            if(at+9>bottom)break;
            g.drawString(font,part,start,at,INK,false);
            at+=11;
        }
        if(e.contains("Reward")){
            var stack=com.ksorgh.yblknpc.platform.StackData.load(e.getCompound("Reward"));
            g.renderItem(stack,start,bottom);
            line(g,stack.getCount()+" × "+stack.getHoverName().getString()+"   +"+e.getInt("Xp")+" XP",
                start+21,bottom+4,limit-21,INK);
        } else if(e.getInt("Xp")>0)line(g,"+"+e.getInt("Xp")+" XP",start,bottom+4,limit,INK);
    }

    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial) {
        super.renderBackground(g,mx,my,partial);
        int right=left+w,r=split+9,size=right-r-9;
        if(data.getBoolean("Reading")) {
            int width=Math.min(w,268);
            letter(g,data,left+(w-width)/2,top+12,width,168);
            return;
        }
        g.fill(left-3,top-3,right+3,top+229,0xFF22160F);
        g.fill(left-1,top-1,right+1,top+227,0xFF986339);
        g.fill(left+1,top+1,right-1,top+225,0xFF39251C);
        for(int j=0;j<10;j++) {
            int y=top+3+j*20;
            g.fill(left+3,y,right-3,y+19,j%2==0?0xFF593523:0xFF533220);
            g.fill(left+3,y,right-3,y+1,0xFF75472C);
            for(int i=0;i<8;i++){
                int x=left+5+(i*79+j*137)%(w-45), v=y+3+(i*9+j*5)%14;
                g.fill(x,v,x+10+(i*13)%26,v+1,0x44402116);
            }
        }
        for(int x:new int[]{left+8,right-13}) {
            g.fill(x,top+9,x+5,top+14,0xFF261C16);
            g.fill(x+1,top+9,x+4,top+12,GOLD);
        }
        if(ships)g.fill(split+4,top+46,right-6,top+201,0xEE192F32);
        g.drawCenteredString(font,title,(left+right)/2,top+11,GOLD);
        g.fill(left+8,top+27,right-8,top+43,0x990F0A07);
        line(g,tr(ships?"captains":"jobs").getString(),left+14,top+31,split-left-20,GOLD);
        line(g,tr(ships?"course":"notice").getString(),r,top+31,size,GOLD);
        if(rows().isEmpty())wrap(g,tr(ships?"no_ships":"no_jobs"),left+18,top+73,w-36,7);
        else {
            g.fill(split,top+49,split+1,top+198,0xFF956335);
            for(int i=selected/5*5;i<rows().size() && i<selected/5*5+5;i++) {
                var entry=rows().getCompound(i);
                int y=top+48+i%5*26;
                boolean focus=i==selected;
                int color=focus?0xFFFFE6A7:mx>left+8 && mx<split-4 && my>=y && my<y+25?0xFFE9C78C:0xFFDBB47A;
                g.fill(left+8,y,split-5,y+24,color);
                if(focus)g.fill(left+8,y,left+11,y+24,VERMILION);
                int limit=split-left-25;
                line(g,entry.getString(ships?"VesselName":"Name"),left+14,y+3,limit,focus?VERMILION:INK);
                String sub=ships?entry.getString("Name")+" · "+entry.getInt("Range")+" m":
                    tr(entry.getBoolean("Radiant")?"radiant":"custom").getString();
                line(g,sub,left+14,y+13,limit,FAINT);
            }
            g.drawCenteredString(font,(selected+1)+" / "+rows().size(),(left+split)/2,top+186,CREAM);
            var e=row();
            if(ships) {
                line(g,e.getString("VesselName"),r,top+50,size,GOLD);
                var pos=BlockPos.of(e.getLong("At"));
                line(g,e.getString("Name")+"  ·  "+Lang.gui("captain."+e.getString("Status")).getString(),r,top+61,size,TEAL);
                line(g,tr("aboard",e.getInt("OnBoard"),e.getInt("Capacity")).getString(),r,top+71,size,CREAM);
                var goal=e.contains("Goal")?BlockPos.of(e.getLong("Goal")):null;
                line(g,"X "+pos.getX()+"  Z "+pos.getZ()+(goal==null?"":"   → "+goal.getX()+", "+goal.getZ()),r,top+81,size,MUTED);
                if(port<0) {
                    if(ports().isEmpty())line(g,tr("manual").getString(),r,top+118,size,MUTED);
                    g.drawString(font,"X",r,top+141,GOLD);
                    g.drawString(font,"Z",r+(size-3)/2+3,top+141,GOLD);
                } else {
                    var p=BlockPos.of(ports().getCompound(port).getLong("Pos"));
                    line(g,tr("pier",p.toShortString()).getString(),r,top+141,size,MUTED);
                }
            } else {
                letter(g,e,r-2,top+47,size+2,128);
            }
        }
        String res=data.getString("Result");
        var hint=tr(res.isEmpty()?(ships?"fleet_hint":"jobs_hint"):res);
        if(!ships && res.isEmpty() && (data.getInt("Seconds")>0 || data.getBoolean("Personal"))) {
            var delay=data.getInt("Seconds");
            hint=Lang.gui(data.getBoolean("Personal")?"notice.private_hint":"notice.shared_hint",
                delay==0 ? Lang.gui("notice.daily") : Lang.gui("notice.delay",delay));
        }
        line(g,hint.getString(),left+9,top+211,w-18,res.isEmpty()?CREAM:GOLD);
    }
}

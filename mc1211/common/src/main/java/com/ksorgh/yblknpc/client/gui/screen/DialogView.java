package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.files.ClientImages;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.dialog.DialogStyle;
import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.dialog.DialogLayout.Rect;
import static com.ksorgh.yblknpc.dialog.DialogLayout.*;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import static com.ksorgh.yblknpc.client.gui.screen.DialogArt.*;
import static com.ksorgh.yblknpc.dialog.DialogStyle.*;

/** Gameplay and both previews share the same line wrapping, art, spacing and hit boxes. */
final class DialogView extends UiContainer {
    record Answer(int index, String text, boolean locked) {}
    record Page(String speaker, String line, DialogTree.Display display, String image,
                LivingEntity actor, List<Answer> options) {}

    record Target(int id,Rect rect,Rect area,int baseY,int minW,int minH) {}
    private final List<Target> targets=new ArrayList<>();
    private final UiScrollPanel scroll;
    float scrollY() { return (float)scroll.childScrollY(); }
    void scrollTo(float y) { scroll.scrollTo(y,false); }
    Target target(int id) {
        for(var t:targets) if(t.id==id) return displayed(t);
        return null;
    }
    private Target displayed(Target t) {
        if(t.id<0) return t;
        int dy=-(int)Math.round(scroll.childScrollY());
        int y=Math.max(innerY,t.area.y()+dy);
        Rect visible=new Rect(t.area.x(),y,t.area.w(),Math.max(t.rect.h(),innerY+scroll.getHeight()-y));
        return new Target(t.id,t.rect.translate(0,dy),visible,t.baseY+dy,t.minW,t.minH);
    }
    Target hit(double x,double y,int handle) {
        for(int i=targets.size()-1;i>=0;i--) {
            Target t=displayed(targets.get(i));
            if(t.id>=0 && (!t.area.contains(x,y) || y<innerY || y>=innerY+scroll.getHeight())) continue;
            if(t.rect.contains(x,y) || resizeAt(t,x,y,handle) || startCorner(t,x,y,handle)) return t;
        }
        return null;
    }
    static boolean startCorner(Target target,double x,double y,int r) {
        Rect b=target.rect;
        return Math.abs(x-b.x())<=r && Math.abs(y-b.y())<=r;
    }
    static boolean resizeAt(Target target,double x,double y,int r) {
        Rect b=target.rect;
        return Math.abs(x-b.x()-b.w())<=r && Math.abs(y-b.y()-b.h())<=r;
    }
    private final DialogStyle s;
    private final Page page;
    private final IntSupplier visibleChars;
    private final IntConsumer choose;
    private final float scale;
    private final int lineHeight;
    private final int left, top, panelWidth, panelHeight;
    private final List<FormattedCharSequence> lines;
    private final int innerX, innerY, innerWidth, nameHeight;

    DialogView(DialogStyle style, Page page, int screenWidth, int screenHeight, IntSupplier visibleChars, IntConsumer choose) {
        this.s = style;
        this.page = page;
        this.visibleChars = visibleChars;
        this.choose = choose;
        scale = s.scale / 100F;
        lineHeight = Mth.ceil(scale * 10);
        setBounds(0,0,screenWidth,screenHeight);
        panelWidth = Math.min(screenWidth-20, Math.max(220,s.layout.width(PANEL,s.width)));
        int pad = s.padding;
        int available = panelWidth - 2*pad;
        boolean visible = page.display == DialogTree.Display.IMAGE || page.display == DialogTree.Display.MODEL;
        boolean image = page.display == DialogTree.Display.IMAGE;
        boolean both = visible && !s.partner.isEmpty();
        boolean inset = visible && (s.dock == Dock.INSET_LEFT || s.dock == Dock.INSET_RIGHT);
        boolean rightSide = s.dock == Dock.RIGHT || s.dock == Dock.INSET_RIGHT;
        int pw = s.portraitWidth > 0 ? s.portraitWidth : image ? 320 : 82;
        int ph = s.portraitHeight > 0 ? s.portraitHeight : image ? 160 : 110;
        int col = inset ? Math.min(pw, Math.max(50, (available-110)/(both?2:1)-8)) : 0;
        if (inset && both && available < 222) {
            inset = false;
            col = 0;
        }
        int reserve = inset ? col + 8 : 0;
        innerWidth = available - reserve * (both ? 2 : 1);
        lines = wrap(page.line, innerWidth-6);
        nameHeight = s.name ? lineHeight+10 : 0;
        int message = nameHeight + Math.max(3,lines.size())*lineHeight;
        List<Answer> answers = page.options.isEmpty()
                ? List.of(new Answer(-1,Lang.gui("dialog.goodbye").getString(),false)) : page.options;
        int area = Math.max(72,(innerWidth-6)*s.buttonWidth/100);
        int columns = s.grid == Grid.PAIRS && area >= 212 && answers.size()>1 ? 2 : 1;
        int cell = (area-(columns-1)*s.gap)/columns;
        int numberSpace = s.numbers && !page.options.isEmpty() ? Mth.ceil(20*scale) : 0;
        int[] heights = new int[(answers.size()+columns-1)/columns];
        var labels = new ArrayList<List<FormattedCharSequence>>();
        for (int i=0;i<answers.size();i++) {
            var wrapped = wrap(answers.get(i).text,cell-numberSpace-18);
            labels.add(wrapped);
            int row = i/columns;
            heights[row] = Math.max(heights[row], Math.max(s.buttonHeight,wrapped.size()*lineHeight+8));
        }
        int contentHeight = message+6-s.gap;
        for(int h:heights) contentHeight+=h+s.gap;
        int desired = Math.max(s.minHeight,contentHeight+2*pad+2);
        if (inset) desired = Math.max(desired,ph+pad*2);
        int room = !inset && (visible || both) ? Math.min(72,screenHeight/3) : 0;
        Rect viewport=new Rect(10,10,screenWidth-20,screenHeight-20);
        int minPanel=Math.max(86,2*pad+44);
        var custom=s.layout.resolve(PANEL,new Rect(0,0,panelWidth,desired),viewport,220,minPanel);
        panelHeight = s.layout.has(PANEL)?custom.h():Math.min(desired, screenHeight-20-room);
        int x0 = switch (s.align) {
            case LEFT -> 10;
            case CENTER -> (screenWidth-panelWidth)/2;
            case RIGHT -> screenWidth-panelWidth-10;
        };
        int y0 = switch(s.anchor) {
            case TOP -> 12;
            case MIDDLE -> (screenHeight-panelHeight)/2;
            case BOTTOM -> screenHeight-panelHeight-12;
        };
        left = s.layout.has(PANEL)?custom.x():Mth.clamp(x0+s.offsetX,6,screenWidth-panelWidth-6);
        top = s.layout.has(PANEL)?custom.y():Mth.clamp(y0+s.offsetY,6,screenHeight-panelHeight-6);
        innerX = left+pad+(!rightSide || both ? reserve : 0);
        innerY = top+pad;
        targets.add(new Target(PANEL,new Rect(left,top,panelWidth,panelHeight),viewport,0,220,minPanel));
        if (visible) addPortrait(false,inset,rightSide,inset?col:pw,ph,both);
        if (both) addPortrait(true,inset,!rightSide,inset?col:pw,ph,visible);

        scroll = add(new UiScrollPanel().setBottomPadding(0));
        int viewHeight = panelHeight-2*pad;
        scroll.setBounds(innerX,innerY,innerWidth,viewHeight);
        scroll.add(new Speech()).setBounds(innerX,innerY,innerWidth-6,message);
        int start = innerX+switch(s.replyAlign) {
            case LEFT -> 0;
            case CENTER -> (innerWidth-6-area)/2;
            case RIGHT -> innerWidth-6-area;
        };
        int by=innerY+Math.max(message+6,viewHeight-(contentHeight-message-6)-2);
        for(int i=0;i<answers.size();i++) {
            int row=i/columns;
            Rect base=new Rect(start+(i%columns)*(cell+s.gap),by,cell,heights[row]);
            int minWidth=Math.max(66,numberSpace+44);
            int topEdge=innerY+message+3;
            Rect bounds=new Rect(innerX,topEdge,innerWidth-6,Math.max(heights[row],innerY+viewHeight-topEdge));
            int buttonWidth=Math.min(bounds.w(),Math.max(minWidth,s.layout.width(i,base.w())));
            var wrapped=s.layout.has(i)?wrap(answers.get(i).text,buttonWidth-numberSpace-18):labels.get(i);
            int minHeight=wrapped.size()*lineHeight+8;
            var actual=s.layout.resolve(i,base,bounds,minWidth,minHeight);
            scroll.add(new Option(answers.get(i),wrapped,i+1,numberSpace))
                    .setBounds(actual.x(),actual.y(),actual.w(),actual.h());
            targets.add(new Target(i,actual,bounds,by,minWidth,minHeight));
            if (i%columns==columns-1) by+=heights[row]+s.gap;
        }
    }

    private void addPortrait(boolean partner, boolean inset, boolean rightSide, int w, int h, boolean two) {
        int x,y;
        int slot=partner?PARTNER:PORTRAIT;
        int requestedH=h;
        boolean framed = !themed(s.portrait) && (s.portrait.frame!=Frame.NONE || !s.portrait.texture.isEmpty());
        int align=framed || inset ? 1 : rightSide ? 2 : 0;
        if (inset) {
            h = Math.min(h,panelHeight-s.padding*2);
            x = rightSide ? left+panelWidth-s.padding-w : left+s.padding;
            y = top+(panelHeight-h)/2;
            int slide = Math.max(0,s.padding-4);
            x += Mth.clamp(partner ? -s.portraitX : s.portraitX,-slide,slide);
            y = Mth.clamp(y+s.portraitY,top+3,top+panelHeight-h-3);
        } else {
            int above=top-10, below=height-top-panelHeight-10;
            boolean under=below>above;
            h=Math.min(h, Math.max(above,below));
            if(h<12) {
                if(!s.layout.has(slot)) return;
                h=requestedH;
            }
            w=Math.min(w, two?(panelWidth-20)/2:panelWidth-12);
            x=rightSide?left+panelWidth-w-6:left+6;
            if(!two && s.dock==Dock.CENTER) {
                x=left+(panelWidth-w)/2;
                align=1;
            }
            x=Mth.clamp(x+(partner?-s.portraitX:s.portraitX),4,width-w-4);
            if(two) x=rightSide?Math.max(x,left+panelWidth/2+2):Math.min(x,left+panelWidth/2-w-2);
            y=under?top+panelHeight+6:top-h-6;
            y=Mth.clamp(y+s.portraitY,4,height-h-4);
        }
        var area=new Rect(2,2,width-4,height-4);
        Rect b=s.layout.resolve(slot,new Rect(x,y,w,h),area,24,24);
        x=b.x(); y=b.y(); w=b.w(); h=b.h();
        targets.add(new Target(slot,b,area,0,24,24));
        boolean model=!partner && page.display==DialogTree.Display.MODEL;
        int a=align;
        String id=partner?s.partner:page.image;
        add(new UiElement() {
            @Override protected void draw(GuiGraphics g,int mx,int my,float partial) {
                if (!themed(s.portrait)) frame(g,s.portrait,x,y,width,height,0x60212734,Theme.accent(),0);
                if (model) return;
                var img = ClientImages.get(FileKind.IMAGES,id);
                int p=framed?5:0;
                if(img!=null) picture(g,img,x+p,y+p,width-p*2,height-p*2,a);
                else if(choose==null && !id.isEmpty())
                    UiRender.textCentered(g,font(),Lang.gui("dialog_style.missing"),x+width/2F,y+height/2F,Theme.TEXT_DIM);
            }
        }).setBounds(x,y,w,h);
        if (model && h>32 && page.actor!=null) {
            var preview = new UiEntityPreview(page::actor).fixed().hideLabels();
            if (!themed(s.portrait)) preview.transparent();
            add(preview).setBounds(x,y,w,h);
        }
    }

    @Override protected void drawBackground(GuiGraphics g,int mx,int my,float partial) {
        frame(g,s.panel,left,top,panelWidth,panelHeight,Theme.panel(),Theme.PANEL_BORDER,0);
    }

    static void dim(GuiGraphics g, int w, int h, DialogStyle style, float alpha) {
        int color=UiRender.withAlpha(0xFF000000,alpha*style.dim/100F);
        UiRender.gradientV(g,0,0,w,h,style.anchor==Anchor.TOP?color:0,style.anchor==Anchor.TOP?0:color);
    }

    private Component styled(String text) {
        var c=Component.literal(text);
        return switch(s.face) {
            case DEFAULT -> c;
            case BOLD -> c.withStyle(style->style.withBold(true));
            case ITALIC -> c.withStyle(style->style.withItalic(true));
            case UNIFORM -> c.withStyle(style->style.withFont(ResourceLocation.fromNamespaceAndPath("minecraft","uniform")));
        };
    }

    private List<FormattedCharSequence> wrap(String value,int w) {
        return font().split(styled(value), Math.max(8,(int)(w/scale)));
    }

    private void drawLine(GuiGraphics g,FormattedCharSequence text,int x,int y,int c) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        if (s.shadow) UiRender.textShadowed(g,font(),text,0,0,c);
        else UiRender.text(g,font(),text,0,0,c);
        g.pose().popPose();
    }

    private final class Speech extends UiElement {
        @Override protected void draw(GuiGraphics g,int mx,int my,float partial) {
            if(s.name) {
                int color=rgb(s.nameColor,Theme.accent());
                UiRender.roundedRect(g,x,y+1,3,lineHeight,1,color);
                drawLine(g,UiRender.ellipsize(font(),styled(page.speaker),(int)((width-10)/scale)),x+8,y+2,color);
            }
            int n=visibleChars.getAsInt();
            var shown=n>=page.line.length()?lines:wrap(page.line.substring(0,n),width);
            int by=y+nameHeight;
            for(var line:shown) {
                drawLine(g,line,x,by,rgb(s.textColor,Theme.TEXT));
                by+=lineHeight;
            }
        }
        @Override public boolean mouseClicked(double mx,double my,int button) {
            if (choose==null || !isMouseOver(mx,my) || visibleChars.getAsInt()>=page.line.length()) return false;
            choose.accept(-1);
            return true;
        }
    }

    private final class Option extends UiElement {
        private final Answer answer;
        private final List<FormattedCharSequence> label;
        private final int number,numberSpace;
        private final AnimatedFloat appear = new AnimatedFloat(0,10);
        Option(Answer answer,List<FormattedCharSequence> label,int number,int numberSpace) {
            this.answer=answer; this.label=label; this.number=number; this.numberSpace=numberSpace;
            appear.setTarget(1);
        }
        @Override protected void draw(GuiGraphics g,int mx,int my,float partial) {
            if (visibleChars.getAsInt()<page.line.length()) {
                appear.snap(0);
                appear.setTarget(1);
                return;
            }
            float hot = answer.locked?0:hoverAnim.get();
            int accent=rgb(s.hoverColor,Theme.accent());
            int text=rgb(s.buttonColor,Theme.TEXT_DIM);
            UiRender.pushAlpha((choose==null?1:appear.get())*(answer.locked?.52F:1));
            frame(g,s.reply,x,y,width,height,Theme.SURFACE,accent,hot);
            if (hot>.01F && s.reply.frame!=Frame.RULE)
                UiRender.rect(g,x+2,y+3,2,height-6,UiRender.withAlpha(accent,hot));
            int ty=y+(height-lineHeight*label.size())/2+1;
            int tx=x+8+(int)(hot*2);
            if(numberSpace>0) drawLine(g,styled(number+".").getVisualOrderText(),tx,ty,rgb(s.nameColor,Theme.accent()));
            for(var line:label) {
                drawLine(g,line,tx+numberSpace,ty,UiRender.lerpColor(text,rgb(s.hoverColor,0xFFFFFFFF),hot));
                ty+=lineHeight;
            }
            UiRender.popAlpha();
        }
        @Override public boolean mouseClicked(double mx,double my,int button) {
            if (choose==null || button!=0 || !isMouseOver(mx,my) || answer.locked) return false;
            playClick();
            choose.accept(answer.index);
            return true;
        }
    }
}

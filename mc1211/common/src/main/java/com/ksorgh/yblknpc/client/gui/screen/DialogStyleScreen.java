package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.files.ClientFiles;
import com.ksorgh.yblknpc.client.files.ClientImages;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.dialog.DialogStyle;
import com.ksorgh.yblknpc.dialog.DialogLayout;
import com.ksorgh.yblknpc.dialog.DialogLayout.Rect;
import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.dialog.LocalizedText;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.ksorgh.yblknpc.dialog.DialogStyle.*;

/** Detached draft. Switching presets keeps edits until the user applies one or cancels the screen. */
final class DialogStyleScreen extends UiScreen {
    private static final String[] TABS = {"window","character","answers","text"};
    private final DialogTree tree;
    private final DialogTree.Node node;
    private final String language;
    private final Runnable changed;
    private final EnumMap<Preset,DialogStyle> drafts = new EnumMap<>(Preset.class);
    private DialogStyle s = new DialogStyle();
    private DialogTree.Display display;
    private String image;
    private LivingEntity actor;
    private DialogView preview;
    private boolean full;
    private final boolean previewOnly;
    private boolean inherit;
    private String dropped;
    private long started;
    private int tab;

    DialogStyleScreen(DialogEditorScreen parent, DialogTree tree, DialogTree.Node selected,
                      String language, Runnable changed, LivingEntity actor, boolean previewOnly) {
        super(label("title"),parent);
        this.tree=tree;
        this.previewOnly=full=previewOnly;
        this.node=selected!=null?selected:tree.startNode();
        this.language=language;
        this.changed=changed;
        this.actor=actor;
        this.display=tree.display;
        this.image=tree.image;
        s.load(tree.style.toTag());
        drafts.put(s.preset,s);
    }

    private static Component label(String id,Object... args) {
        return Lang.gui("dialog_style."+id,args);
    }

    private static Component presetName(Preset id) {
        return label("preset."+id.name().toLowerCase(Locale.ROOT));
    }

    private void select(Preset id) {
        s=drafts.computeIfAbsent(id,key->{
            var draft = new DialogStyle();
            draft.reset(key);
            return draft;
        });
        rebuild();
    }

    private void apply() {
        ui.setFocused(null);
        tree.style.load(s.toTag());
        if (inherit && node!=null) node.display=DialogTree.Display.INHERIT;
        if (dropped!=null && image.equals(FileKind.FILE_PREFIX+dropped))
            ClientFiles.upload(FileKind.IMAGES,dropped);
        tree.display=display;
        tree.image=image;
        changed.run();
        super.onClose();
    }

    private void refresh() {
        preview=null;
        started=Util.getMillis();
    }

    private void togglePreview() {
        full=!full;
        rebuild();
    }

    @Override public void onClose() {
        if (full && !previewOnly) togglePreview();
        else super.onClose();
    }

    @Override protected void build() {
        refresh();
        if (actor==null && minecraft.level!=null) {
            var dummy=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc")).create(minecraft.level);
            if(dummy instanceof LivingEntity living) actor=living;
        }
        if (full) {
            if(previewOnly) ui.root().add(view()).setBounds(0,0,width,height);
            else ui.root().add(new Canvas()).setBounds(0,0,width,height);
            int bx=s.dock==Dock.CENTER ? width-112 : (width-104)/2;
            ui.root().add(new UiButton(label("back"), this::onClose)).setBounds(bx,s.anchor==Anchor.TOP?height-24:6,104,18);
            return;
        }
        int w=Math.min(880,width-12), h=Math.min(490,height-12), x=(width-w)/2, y=(height-h)/2;
        UiPanel panel=ui.root().add(new UiPanel());
        panel.setBounds(x,y,w,h);
        panel.add(new UiLabel(Component.literal(title.getString()+"   /   "+tree.title))).setBounds(x+10,y+5,w-226,17);
        panel.add(new UiButton(label("library"),()->{
            ui.setFocused(null);
            minecraft.setScreen(new DialogLibraryScreen(this,s,saved->{
                var copy=new DialogStyle();
                copy.load(saved.toTag());
                s=copy;
                drafts.put(copy.preset,copy);
            }));
        })).tooltip(label("local")).setBounds(x+w-212,y+4,98,17);
        panel.add(new UiButton(label("reset"),()->{
            s.reset(s.preset);
            rebuild();
        }).style(UiButton.Style.GHOST)).tooltip(label("reset.tooltip")).setBounds(x+w-113,y+4,104,17);

        int slot=(w-14)/5;
        for(var id:Preset.values()) {
            panel.add(new UiButton(presetName(id),()->select(id)).selected(()->s.preset==id))
                    .tooltip(presetName(id)).setBounds(x+8+slot*id.ordinal(),y+26,slot-3,19);
        }
        int tw=(w-14)/4;
        for(int i=0;i<TABS.length;i++) {
            int index=i;
            panel.add(new UiButton(label(TABS[i]),()->{tab=index;rebuild();}).selected(()->tab==index))
                    .setBounds(x+8+tw*i,y+50,tw-3,18);
        }
        boolean compact=w<442;
        int right=compact?w-16:Math.min(322,Math.max(229,w*42/100));
        int rx=x+w-8-right, top=y+76, bottom=y+h-34;
        if(!compact) {
            int left=rx-x-18;
            panel.add(new Canvas()).setBounds(x+9,top,left,bottom-top-43);
            panel.add(new UiLabel(label("drag")).color(Theme.TEXT_DIM)).tooltip(label("drag_hint"))
                    .setBounds(x+9,bottom-41,left,17);
            panel.add(new UiButton(label("preview"),this::togglePreview)).setBounds(x+9,bottom-21,left,18);
        }
        UiScrollPanel list=panel.add(new UiScrollPanel());
        list.setBounds(rx,top,right,bottom-top);
        UiForm form=new UiForm(list,"dialog_style",rx+2,top,right-10).labelRatio(.43F).onChange(this::refresh);
        switch(tab) {
            case 0 -> window(form);
            case 1 -> character(form);
            case 2 -> answers(form);
            case 3 -> text(form);
        }
        if(compact) panel.add(new UiButton(label("preview"),this::togglePreview)).setBounds(x+8,bottom+7,w-166,18);
        else panel.add(new UiLabel(label("save_hint")).color(Theme.TEXT_DIM)).setBounds(x+9,bottom+7,w-176,18);
        panel.add(new UiButton(Lang.gui("motion.cancel"),this::onClose)).setBounds(x+w-157,bottom+7,69,18);
        panel.add(new UiButton(Lang.gui("motion.save"),this::apply).style(UiButton.Style.PRIMARY))
                .setBounds(x+w-84,bottom+7,76,18);
    }

    private void window(UiForm f) {
        f.slider("width",220,800,2,()->s.width,v->{s.layout.remove(DialogLayout.PANEL);s.width=(int)v;},DialogStyleScreen::number);
        f.slider("height",0,360,2,()->s.minHeight,v->{s.layout.remove(DialogLayout.PANEL);s.minHeight=(int)v;},DialogStyleScreen::auto);
        f.choice("anchor",Anchor.class,()->s.anchor,v->{s.layout.remove(DialogLayout.PANEL);s.anchor=v;});
        f.choice("align",Align.class,()->s.align,v->{s.layout.remove(DialogLayout.PANEL);s.align=v;});
        f.slider("x",-320,320,1,()->s.offsetX,v->{s.layout.remove(DialogLayout.PANEL);s.offsetX=(int)v;},DialogStyleScreen::number);
        f.slider("y",-240,240,1,()->s.offsetY,v->{s.layout.remove(DialogLayout.PANEL);s.offsetY=(int)v;},DialogStyleScreen::number);
        box(f,s.panel,Theme.panel(),Theme.PANEL_BORDER);
        f.slider("padding",6,24,1,()->s.padding,v->s.padding=(int)v,DialogStyleScreen::number);
        f.slider("dim",0,100,1,()->s.dim,v->s.dim=(int)v,DialogStyleScreen::percent);
    }

    private void character(UiForm f) {
        if (node!=null && node.display!=DialogTree.Display.INHERIT)
            f.toggle("inherit",()->inherit,v->inherit=v);
        f.dropdown("display",()->List.of(DialogTree.Display.MODEL,DialogTree.Display.IMAGE,DialogTree.Display.NONE),
                mode->Lang.gui("dialog_editor.display."+mode.name().toLowerCase(Locale.ROOT)),
                ()->display,mode->display=mode);
        file(f,"image",()->image,id->{image=id;if(!id.isEmpty())display=DialogTree.Display.IMAGE;});
        file(f,"partner",()->s.partner,id->s.partner=id);
        f.choice("dock",Dock.class,()->s.dock,v->{s.layout.remove(DialogLayout.PORTRAIT);s.layout.remove(DialogLayout.PARTNER);s.dock=v;});
        f.slider("portrait_width",0,400,2,()->s.portraitWidth,v->{s.layout.remove(DialogLayout.PORTRAIT);s.layout.remove(DialogLayout.PARTNER);s.portraitWidth=(int)v;},DialogStyleScreen::auto);
        f.slider("portrait_height",0,360,2,()->s.portraitHeight,v->{s.layout.remove(DialogLayout.PORTRAIT);s.layout.remove(DialogLayout.PARTNER);s.portraitHeight=(int)v;},DialogStyleScreen::auto);
        f.slider("x",-300,300,1,()->s.portraitX,v->{s.layout.remove(DialogLayout.PORTRAIT);s.layout.remove(DialogLayout.PARTNER);s.portraitX=(int)v;},DialogStyleScreen::number);
        f.slider("y",-240,240,1,()->s.portraitY,v->{s.layout.remove(DialogLayout.PORTRAIT);s.layout.remove(DialogLayout.PARTNER);s.portraitY=(int)v;},DialogStyleScreen::number);
        box(f,s.portrait,0x212734,Theme.accent());
        f.hint(label("drop"));
    }

    private void answers(UiForm f) {
        f.choice("grid",Grid.class,()->s.grid,v->{s.layout.clearAnswers();s.grid=v;});
        f.dropdown("reply_align",()->List.of(Align.values()),v->label("align."+v.name().toLowerCase(Locale.ROOT)),
                ()->s.replyAlign,v->{s.layout.clearAnswers();s.replyAlign=v;});
        f.slider("button_width",50,100,1,()->s.buttonWidth,v->{s.layout.clearAnswers();s.buttonWidth=(int)v;},DialogStyleScreen::percent);
        f.slider("button_height",15,42,1,()->s.buttonHeight,v->{s.layout.clearAnswers();s.buttonHeight=(int)v;},DialogStyleScreen::number);
        f.slider("gap",0,14,1,()->s.gap,v->{s.layout.clearAnswers();s.gap=(int)v;},DialogStyleScreen::number);
        f.toggle("numbers",()->s.numbers,v->s.numbers=v);
        f.color("letters",()->DialogArt.rgb(s.buttonColor,Theme.TEXT_DIM),v->s.buttonColor=v&0xFFFFFF);
        f.color("hover",()->DialogArt.rgb(s.hoverColor,Theme.accent()),v->s.hoverColor=v&0xFFFFFF);
        box(f,s.reply,Theme.SURFACE,Theme.accent());
    }

    private void text(UiForm f) {
        f.choice("font",Face.class,()->s.face,v->s.face=v);
        f.slider("scale",80,150,5,()->s.scale,v->s.scale=(int)v,DialogStyleScreen::percent);
        f.slider("speed",0,200,1,()->s.speed,v->s.speed=(int)v,v->v==0?label("instant"):number(v));
        f.toggle("name",()->s.name,v->s.name=v);
        f.toggle("shadow",()->s.shadow,v->s.shadow=v);
        f.color("name_color",()->DialogArt.rgb(s.nameColor,Theme.accent()),v->s.nameColor=v&0xFFFFFF);
        f.color("letters",()->DialogArt.rgb(s.textColor,Theme.TEXT),v->s.textColor=v&0xFFFFFF);
        f.hint(label("replay"));
    }

    private void box(UiForm f, Box box,int fill,int edge) {
        f.choice("frame",Frame.class,()->box.frame,v->box.frame=v);
        f.color("fill",()->DialogArt.rgb(box.fill,fill),v->box.fill=v&0xFFFFFF);
        f.color("edge",()->DialogArt.rgb(box.edge,edge),v->box.edge=v&0xFFFFFF);
        f.slider("opacity",-1,100,1,()->box.opacity,v->box.opacity=(int)v,v->v<0?label("auto"):percent(v));
        file(f,"texture",()->box.texture,v->box.texture=v);
    }

    private void file(UiForm f,String key,Supplier<String> getter,Consumer<String> setter) {
        f.row(key,new UiFileField(FileKind.IMAGES,"",getter,id->{setter.accept(id);refresh();})
                .emptyLabel(Lang.gui("files.none")));
    }

    @Override public void onFilesDrop(List<Path> files) {
        if (full || tab!=1 || ui.hasPopup() || files.isEmpty()) return;
        if (!files.get(0).getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
            ui.toast(label("png_only"),Theme.DANGER);
            return;
        }
        try {
            String name=ClientFiles.importFile(FileKind.IMAGES,files.get(0),"");
            ClientImages.reload();
            dropped=name;
            image=FileKind.FILE_PREFIX+name;
            display=DialogTree.Display.IMAGE;
            refresh();
            ui.toast(label("imported",name),Theme.SUCCESS);
        } catch (IOException e) {
            ui.toast(Lang.gui("files.import_failed",e.getMessage()),Theme.DANGER);
        }
    }

    private static Component auto(double value) { return value==0?label("auto"):number(value); }
    private static Component number(double value) { return Component.literal(Integer.toString((int)value)); }
    private static Component percent(double value) { return Component.literal((int)value+"%"); }

    private String resolve(LocalizedText value) {
        var str = value.resolve(language,tree.language);
        String key = LocalizedText.translationKey(str);
        return key==null?LocalizedText.unescape(str):I18n.get(key);
    }

    private DialogView view() {
        if (preview!=null) return preview;
        var options=new ArrayList<DialogView.Answer>();
        String name="",line="";
        if(node!=null) {
            name=resolve(node.speaker);
            line=resolve(node.text);
            for(var option:node.options) options.add(new DialogView.Answer(options.size(),resolve(option.text),false));
        }
        if(name.isBlank()) name=actor==null?Lang.gui("dialog_editor.simple.preview.npc").getString():actor.getDisplayName().getString();
        if(line.isBlank()) line=label("sample").getString();
        boolean override=!inherit && node!=null && node.display!=DialogTree.Display.INHERIT;
        DialogTree.Display mode=override?node.display:display;
        String portrait=override && !node.image.isEmpty()?node.image:image;
        var content=new DialogView.Page(name,line,mode,portrait,actor,options);
        preview=new DialogView(s,content,width,height,()->{
            int n=content.line().length();
            return !full || s.speed==0?n:(int)Math.min(n,(Util.getMillis()-started)*s.speed/1000L);
        },null);
        return preview;
    }

    @Override protected void renderDim(GuiGraphics g) {
        if(full) DialogView.dim(g,width,height,s,1);
        else super.renderDim(g);
    }

    private final class Canvas extends UiElement {
        private DialogView.Target drag;
        private boolean resize,fromStart;
        private double startX,startY;
        private float k=1,vx,vy;

        private int transform() {
            int sw=DialogStyleScreen.this.width,sh=DialogStyleScreen.this.height;
            int footer=!full && !inherit && node!=null && node.display!=DialogTree.Display.INHERIT?15:0;
            k=Math.max(.01F,Math.min(width/(float)sw,(height-footer)/(float)sh));
            vx=x+(width-k*sw)/2;
            vy=y+(height-footer-k*sh)/2;
            return footer;
        }

        private double localX(double mx) {return (mx-vx)/k;}
        private double localY(double my) {return (my-vy)/k;}
        private int handle() {return Math.max(4,Math.round(4/k));}
        private void refreshAtScroll() {
            float scroll=view().scrollY();
            preview=null;
            view().scrollTo(scroll);
        }

        @Override protected void draw(GuiGraphics g,int mx,int my,float partial) {
            int footer=transform();
            int sw=DialogStyleScreen.this.width,sh=DialogStyleScreen.this.height;
            if(!full) UiRender.roundedRect(g,x,y,width,height,4,0xA0101319);
            UiRender.pushScissor(g,x,y,width,height);
            g.pose().pushPose();
            g.pose().translate(vx,vy,0);
            g.pose().scale(k,k,1);
            if(!full) {
                UiRender.gradientV(g,0,0,sw,sh,0xFF698697,0xFF243444);
                DialogView.dim(g,sw,sh,s,1);
            }
            double sx=localX(mx),sy=localY(my);
            view().render(g,(int)sx,(int)sy,partial);
            var active=drag!=null?view().target(drag.id()):isMouseOver(mx,my)?view().hit(sx,sy,handle()):null;
            if(active!=null) {
                var b=active.rect();
                int r=handle(),right=b.x()+b.w(),bottom=b.y()+b.h();
                int tint=drag!=null || DialogView.resizeAt(active,sx,sy,r) || DialogView.startCorner(active,sx,sy,r)?0xFFFFCE6A:0xFF77E4FF;
                g.pose().pushPose();
                g.pose().translate(0,0,300);
                g.renderOutline(b.x(),b.y(),b.w(),b.h(),tint);
                g.fill(b.x()-r-1,b.y()-r-1,b.x()+r+1,b.y()+r+1,0xFF101B29);
                g.fill(b.x()-r,b.y()-r,b.x()+r,b.y()+r,tint);
                g.fill(right-r-1,bottom-r-1,right+r+1,bottom+r+1,0xFF101B29);
                g.fill(right-r,bottom-r,right+r,bottom+r,tint);
                if(drag!=null) {
                    var measurement=Component.literal(b.w()+" × "+b.h());
                    int px=Math.max(0,Math.min(sw-font().width(measurement)-8,b.x()));
                    int py=Math.max(0,b.y()-15);
                    g.fill(px,py,px+font().width(measurement)+8,py+13,0xE0101723);
                    g.drawString(font(),measurement,px+4,py+2,tint,true);
                }
                g.pose().popPose();
            }
            g.pose().popPose();
            if(footer!=0) UiRender.textCentered(g,font(),label("override"),x+width/2F,bottom()-13,Theme.WARNING);
            UiRender.popScissor(g);
        }

        @Override public boolean mouseClicked(double mx,double my,int button) {
            if(!isMouseOver(mx,my) || (button!=0 && button!=1)) return false;
            transform();
            startX=localX(mx); startY=localY(my);
            var target=view().hit(startX,startY,handle());
            if(target==null) return false;
            if(button==1) {
                s.layout.remove(target.id());
                refreshAtScroll();
                ui.toast(label("restored"),Theme.SUCCESS);
                return true;
            }
            drag=target;
            resize=DialogView.resizeAt(target,startX,startY,handle());
            fromStart=DialogView.startCorner(target,startX,startY,handle());
            captureMouse();
            return true;
        }

        @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
            if(drag==null || button!=0) return false;
            int deltaX=(int)Math.round(localX(mx)-startX), deltaY=(int)Math.round(localY(my)-startY);
            Rect r=fromStart?DialogLayout.resizeFromStart(drag.rect(),drag.area(),deltaX,deltaY,drag.minW(),drag.minH())
                    :DialogLayout.drag(drag.rect(),drag.area(),deltaX,deltaY,resize,drag.minW(),drag.minH());
            s.layout.place(drag.id(),r,drag.area(),drag.baseY());
            refreshAtScroll();
            return true;
        }

        @Override public boolean mouseReleased(double mx,double my,int button) {
            if(drag==null) return false;
            drag=null;
            return true;
        }

        @Override public boolean mouseScrolled(double mx,double my,double delta) {
            return drag==null && isMouseOver(mx,my) && view().mouseScrolled(localX(mx),localY(my),delta);
        }
    }
}

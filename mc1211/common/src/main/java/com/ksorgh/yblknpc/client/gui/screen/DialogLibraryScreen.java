package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.skin.ClientFolders;
import com.ksorgh.yblknpc.dialog.DialogPresets;
import com.ksorgh.yblknpc.dialog.DialogStyle;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

final class DialogLibraryScreen extends UiScreen {
    private final DialogPresets library=new DialogPresets(ClientFolders.root().resolve("dialog_presets"));
    private final DialogStyle draft;
    private final Consumer<DialogStyle> use;
    private String name="";
    private List<DialogPresets.Entry> entries=List.of();
    private DialogPresets.Entry selected;
    private enum Confirm { REPLACE, DELETE }
    private Confirm confirm;
    private UiTextField input;

    DialogLibraryScreen(DialogStyleScreen parent,DialogStyle draft,Consumer<DialogStyle> use) {
        super(label("library"),parent);
        this.draft=draft;
        this.use=use;
    }

    private static Component label(String id,Object... args) {return Lang.gui("dialog_style."+id,args);}

    private void save() {
        name=input.getValue().strip();
        if(name.isEmpty()) {ui.toast(label("need_name"),Theme.WARNING);return;}
        var match=entries.stream().filter(e->name.equalsIgnoreCase(e.name())).findFirst().orElse(null);
        if(match!=null && (confirm!=Confirm.REPLACE || !match.equals(selected))) {
            selected=match;
            confirm=Confirm.REPLACE;
            rebuild();
            return;
        }
        try {
            selected=library.save(name,draft,match==null?null:match.id());
            confirm=null;
            rebuild();
            ui.toast(label("stored",name),Theme.SUCCESS);
        } catch(IOException ex) { ui.toast(label("file_error"),Theme.DANGER); }
    }

    private void remove() {
        if(selected==null) return;
        if(confirm!=Confirm.DELETE) {confirm=Confirm.DELETE;rebuild();return;}
        try {
            library.delete(selected);
            name="";selected=null;confirm=null;
            rebuild();
        } catch(IOException ex) { ui.toast(label("file_error"),Theme.DANGER); }
    }

    @Override public void onClose() {
        if(confirm!=null) {confirm=null;rebuild();return;}
        super.onClose();
    }

    @Override protected void build() {
        int w=Math.min(404,width-16),h=Math.min(284,height-16),x=(width-w)/2,y=(height-h)/2;
        UiPanel panel=ui.root().add(new UiPanel().title(title));
        panel.setBounds(x,y,w,h);
        try {
            entries=library.list();
            if(selected!=null) {
                selected=entries.stream().filter(e->e.id().equals(selected.id())).findFirst().orElse(null);
                if(selected==null) confirm=null;
            }
        } catch(IOException ex) { entries=List.of();selected=null;confirm=null;ui.toast(label("file_error"),Theme.DANGER); }
        input=panel.add(new UiTextField(label("preset_name")).maxLength(48).placeholder(label("preset_name")).onEnter(this::save));
        input.setValue(name);
        input.onChange(v->name=v);
        input.setBounds(x+10,y+27,w-126,18);
        input.setEnabled(confirm==null);
        panel.add(new UiButton(label("store"),this::save).style(UiButton.Style.PRIMARY))
                .setEnabled(confirm==null).setBounds(x+w-111,y+27,101,18);
        panel.add(new UiLabel(confirm==null?label("local"):label(confirm==Confirm.DELETE?"ask_delete":"ask_replace",selected.name()))
                .color(confirm==null?Theme.TEXT_DIM:Theme.WARNING)).setBounds(x+10,y+49,w-20,14);
        var list=panel.add(new UiScrollPanel());
        list.setBounds(x+10,y+66,w-20,h-103);
        int row=y+66;
        if(entries.isEmpty()) list.add(new UiLabel(label("empty"))).setBounds(x+16,row,w-34,18);
        for(var e:entries) {
            var button=list.add(new UiButton(Component.literal(e.name()),()->{
                selected=e;name=e.name();input.setValue(name);
            }).selected(()->e==selected));
            button.setEnabled(confirm==null);
            button.setBounds(x+10,row,w-28,19);
            row+=21;
        }
        int bottom=y+h-28;
        panel.add(new UiButton(Lang.gui("motion.cancel"),this::onClose)).setBounds(x+10,bottom,76,18);
        if(confirm==null) {
            panel.add(new UiButton(label("remove"),this::remove).style(UiButton.Style.DANGER))
                    .enabledWhen(()->selected!=null).setBounds(x+90,bottom,74,18);
            panel.add(new UiButton(label("use"),()->{ use.accept(selected.style());super.onClose(); })
                    .style(UiButton.Style.PRIMARY)).enabledWhen(()->selected!=null).setBounds(x+w-126,bottom,116,18);
        } else {
            panel.add(new UiButton(label(confirm==Confirm.DELETE?"remove":"replace"),confirm==Confirm.DELETE?this::remove:this::save)
                    .style(UiButton.Style.DANGER)).setBounds(x+w-126,bottom,116,18);
        }
    }
}

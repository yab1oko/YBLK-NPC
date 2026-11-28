package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import java.util.*;

public final class ExportBrowserScreen extends UiScreen {
    private final List<String> files=new ArrayList<>();private List<CompoundTag> npcs=List.of(),templates=List.of();private String file,name="npc_export";private CompoundTag npc,template;private boolean asTemplate;
    public ExportBrowserScreen(CompoundTag tag){super(Lang.gui("exports.title"),null);update(tag);}
    public void update(CompoundTag tag){files.clear();for(var entry:tag.getList("Files",Tag.TAG_STRING))files.add(entry.getAsString());npcs=NbtUtil.getCompounds(tag,"Npcs",128);templates=NbtUtil.getCompounds(tag,"Templates",1024);if(!files.contains(file))file=files.isEmpty()?null:files.get(0);if(npc==null&&!npcs.isEmpty())npc=npcs.get(0);if(template==null&&!templates.isEmpty())template=templates.get(0);if(minecraft!=null)rebuild();}
    @Override protected void build(){int w=Math.min(width-12,500),h=Math.min(height-12,410),x=(width-w)/2,y=(height-h)/2;var panel=ui.root().add(new UiPanel().title(title));panel.setBounds(x,y,w,h);var scroll=panel.add(new UiScrollPanel());scroll.setBounds(x+4,panel.contentTop()+3,w-8,y+h-34-panel.contentTop());var f=new UiForm(scroll,"exports",x+12,panel.contentTop()+8,w-24);
        f.hint(f.label("folder"));f.row("file",new UiDropdown<>(()->files,Component::literal,()->file,v->file=v));f.toggle("as_template",()->asTemplate,v->asTemplate=v);f.hint(f.label("overwrite"));f.row("import",new UiButton(f.label("import"),()->send("import")).setEnabled(file!=null));
        f.section("export");f.text("name",()->name,v->name=v).maxLength(69).validator(NpcExport::isValidName);f.row("npc",new UiDropdown<>(()->npcs,row->Component.literal(row.getString("Name")),()->npc,v->npc=v));f.row("export_npc",new UiButton(f.label("export_npc"),()->send("npc")).setEnabled(npc!=null));
        f.row("template",new UiDropdown<>(()->templates,row->Component.literal(row.getString("Name")),()->template,v->template=v));f.row("export_template",new UiButton(f.label("export_template"),()->send("template")).setEnabled(template!=null));f.row("factions",new UiButton(f.label("factions"),()->send("factions")));
        panel.add(new UiButton(Lang.gui("common.done"),this::onClose)).setBounds(x+w-94,y+h-27,82,20);
    }
    private void send(String action){if(!action.equals("import")&&!NpcExport.isValidName(name))return;var tag=new CompoundTag();tag.putString("Action",action);tag.putString("Name",action.equals("import")?Objects.requireNonNullElse(file,""):name);tag.putBoolean("Template",asTemplate);if(npc!=null&&npc.hasUUID("Uuid"))tag.putUUID("Npc",npc.getUUID("Uuid"));if(template!=null)tag.putString("Id",template.getString("Id"));NbtTransfer.sendToServer(NpcTransfer.REQUEST,tag);}
}

package com.ksorgh.yblknpc.client.gui.editor.tabs;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcGesture;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import java.util.*;

final class ScheduleEditor {
    private static final Map<NpcEditorScreen,ScheduleData.Entry> DRAFTS=new WeakHashMap<>();
    private ScheduleEditor(){ }
    static int build(NpcEditorScreen editor,UiContainer content,int x,int y,int width){
        BehaviorData behavior=editor.session().get(NpcSections.BEHAVIOR);var schedule=behavior.schedule;
        Runnable dirty=()->editor.markDirty(NpcSections.BEHAVIOR);Runnable rebuild=()->{dirty.run();editor.rebuildTab();};
        var form=new UiForm(content,"schedule",x,y,width).onChange(dirty);
        form.section("title");form.toggle("enabled",()->schedule.enabled,v->schedule.enabled=v);form.hint(form.label("hint"));
        for(int i=0;i<schedule.entries.size();i++){
            final int index=i;var entry=schedule.entries.get(i);form.section(Lang.gui("schedule.entry",i+1));fields(form,entry);
            var buttons=new UiRow();buttons.add(new UiButton(Lang.gui("common.remove"),()->{schedule.entries.remove(index);rebuild.run();}).style(UiButton.Style.DANGER));
            buttons.add(new UiButton(Lang.gui("schedule.up"),()->{if(index>0){Collections.swap(schedule.entries,index,index-1);rebuild.run();}}));form.full(buttons,Theme.CONTROL_HEIGHT);
        }
        var draft=DRAFTS.computeIfAbsent(editor,e->{var row=new ScheduleData.Entry();var npc=editor.session().entity();row.point=npc==null?BlockPos.ZERO:npc.blockPosition();return row;});
        form.section("new");fields(form,draft);
        form.row("add",new UiButton(form.label("add"),()->{if(schedule.entries.size()<ScheduleData.MAX_ENTRIES){var row=new ScheduleData.Entry();row.load(draft.toTag());schedule.entries.add(row);rebuild.run();}}).setEnabled(schedule.entries.size()<ScheduleData.MAX_ENTRIES));
        return form.y();
    }
    private static void fields(UiForm form,ScheduleData.Entry row){
        form.integer("from",0,23999,()->row.from,v->row.from=v);form.integer("to",0,23999,()->row.to,v->row.to=v);
        form.choice("activity",ScheduleData.Activity.class,()->row.activity,v->row.activity=v);
        form.integer("x",-30000000,30000000,()->row.point.getX(),v->row.point=new BlockPos(v,row.point.getY(),row.point.getZ()));
        form.integer("y",-2048,2048,()->row.point.getY(),v->row.point=new BlockPos(row.point.getX(),v,row.point.getZ()));
        form.integer("z",-30000000,30000000,()->row.point.getZ(),v->row.point=new BlockPos(row.point.getX(),row.point.getY(),v));
        form.row("use_position",new UiButton(form.label("use_position"),()->{var player=Minecraft.getInstance().player;if(player!=null){row.point=player.blockPosition();form.changed().run();}}));
        form.integer("radius",1,64,()->row.radius,v->row.radius=v);form.number("speed",.1,3,.1,()->row.speed,v->row.speed=v);
        form.choice("gesture",NpcGesture.class,()->row.gesture,v->row.gesture=v);form.text("animation",()->row.animation,v->row.animation=v).maxLength(256);
    }
}

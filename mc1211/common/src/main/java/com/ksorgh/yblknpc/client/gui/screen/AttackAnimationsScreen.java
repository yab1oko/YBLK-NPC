package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.model.ModelClipNames;
import com.ksorgh.yblknpc.model.ModelDefinition;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.*;

public final class AttackAnimationsScreen extends UiScreen {
    private final NpcEditorScreen editor;
    private final AppearanceData data;
    private final ModelDefinition model;
    private final List<String> clips, controllers;
    private int selected;

    public AttackAnimationsScreen(Screen parent, NpcEditorScreen editor, AppearanceData data, ModelDefinition model) {
        super(Lang.gui("attack_list.title"), parent);
        this.editor = editor;
        this.data = data;
        this.model = model;
        clips = model.animations.keySet().stream().sorted().toList();
        controllers = new ArrayList<>();
        controllers.add("");
        controllers.addAll(data.profile.controllers);
    }

    @Override protected void build() {
        var choice = data.animations.attacks;
        var entries = choice.entries;
        int w = Math.min(width - 12, 640), h = height - 12, x = (width-w)/2, y = 6;
        var panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(x,y,w,h);
        int top = panel.contentTop()+4, left = Math.min(210, w*2/5), bottom = y+h-30;
        var list = panel.add(new UiList<AttackAnimations.Entry>(e -> Component.literal((entries.indexOf(e)+1)+". "+e.clip))
                .rowHeight(18).emptyText(Lang.gui("attack_list.auto"))
                .selected(() -> entries.isEmpty() ? null : entries.get(selected))
                .onSelect(e -> { selected=entries.indexOf(e); rebuild(); }).setItems(entries));
        list.setBounds(x+6,top,left-8,Math.max(32,bottom-top-43));
        list.revealSelected();
        int half=(left-11)/2;
        var add=panel.add(new UiButton(Lang.gui("common.add"), () -> {
            String next=clips.stream().filter(c -> ModelClipNames.score(ModelAnimationData.State.ATTACK,c)<ModelClipNames.NO_MATCH)
                    .filter(c -> entries.stream().noneMatch(e -> e.clip.equals(c))).findFirst().orElse(clips.get(0));
            entries.add(new AttackAnimations.Entry(next)); selected=entries.size()-1; changed(); rebuild();
        }));
        add.setBounds(x+6,bottom-41,half,18);
        add.setEnabled(!clips.isEmpty() && entries.size()<AttackAnimations.MAX_ENTRIES);
        var remove=panel.add(new UiButton(Lang.gui("common.remove"), () -> {
            entries.remove(selected); selected=Math.max(0,Math.min(selected,entries.size()-1)); changed(); rebuild();
        }));
        remove.setBounds(x+8+half,bottom-41,half,18);
        remove.setEnabled(!entries.isEmpty());
        var up=panel.add(new UiButton(Lang.gui("attack_list.up"), () -> move(-1)));
        up.setBounds(x+6,bottom-20,half,18);
        up.setEnabled(selected>0);
        var down=panel.add(new UiButton(Lang.gui("attack_list.down"), () -> move(1)));
        down.setBounds(x+8+half,bottom-20,half,18);
        down.setEnabled(selected+1<entries.size());
        var scroll=panel.add(new UiScrollPanel());
        scroll.setBounds(x+left+1,top,w-left-7,bottom-top);
        var form=new UiForm(scroll,"attack_list",scroll.getX()+4,top+2,scroll.getWidth()-13).onChange(this::changed);
        form.choice("mode", AttackAnimations.Mode.class, () -> choice.mode, v -> { choice.mode=v; rebuild(); });
        if (choice.mode==AttackAnimations.Mode.SEQUENTIAL)
            form.integer("reset",0,72000,() -> choice.resetTicks,v -> choice.resetTicks=v);
        if (entries.isEmpty()) {
            var auto = model.animations.keySet().stream().filter(n -> ModelClipNames.score(ModelAnimationData.State.ATTACK,n)<ModelClipNames.NO_MATCH).sorted().toList();
            form.hint(Lang.gui("attack_list.detected",auto.isEmpty()?Lang.gui("common.none"):String.join(", ",auto)));
        } else {
            var entry=entries.get(selected);
            form.dropdown("clip",() -> clips,Component::literal,() -> entry.clip,v -> {entry.clip=v;entry.controller="";});
            if (controllers.size()>1) form.dropdown("controller",() -> controllers,v -> v.isEmpty()?Lang.gui("attack_list.infer"):Component.literal(v),
                    () -> entry.controller,v -> entry.controller=v);
            if (choice.mode==AttackAnimations.Mode.WEIGHTED)
                form.integer("weight",1,1000,() -> entry.weight,v -> entry.weight=v);
            if (choice.mode==AttackAnimations.Mode.BY_WEAPON_DISTANCE) {
                form.choice("use",AttackAnimations.Use.class,() -> entry.use,v -> entry.use=v);
                form.number("min",0,1024,.5,() -> entry.minDistance,v -> entry.minDistance=v);
                form.number("max",-1,1024,.5,() -> entry.maxDistance,v -> entry.maxDistance=v);
            }
        }
        panel.add(new UiButton(Lang.gui("common.done"),this::onClose)).setBounds(x+w-88,y+h-25,80,19);
    }

    private void move(int offset) {
        Collections.swap(data.animations.attacks.entries,selected,selected+offset);
        selected+=offset; changed(); rebuild();
    }

    private void changed() {
        var animation=data.animations;
        if (animation.attacks.entries.isEmpty()) {
            animation.mappings.remove(ModelAnimationData.State.ATTACK);
            animation.overrides.remove(ModelAnimationData.State.ATTACK);
        } else {
            animation.mappings.put(ModelAnimationData.State.ATTACK,animation.attacks.entries.get(0).clip);
            animation.overrides.add(ModelAnimationData.State.ATTACK);
        }
        editor.markDirty(NpcSections.APPEARANCE);
    }
}

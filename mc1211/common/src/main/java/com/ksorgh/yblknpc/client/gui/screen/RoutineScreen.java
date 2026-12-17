package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.render.ActorMotion;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.RoutineData;
import com.ksorgh.yblknpc.script.MotionClip;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** A draft nested in the appearance editor. Escape discards only this draft. */
public final class RoutineScreen extends UiScreen {
    private final NpcEditorScreen editor;
    private final AppearanceData appearance;
    private final RoutineData draft = new RoutineData();
    private MotionClip preview;
    private int time;

    public RoutineScreen(NpcEditorScreen editor, AppearanceData appearance) {
        super(Lang.gui("routine.title"), editor);
        this.editor = editor;
        this.appearance = appearance;
        draft.load(appearance.routine.toTag());
        if (draft.walking) preview = draft.walk;
        else if (draft.talking) preview = draft.talk;
        else if (draft.idleEnabled()) preview = MotionClip.preset(draft.idle.get(0));
    }

    private void save() {
        appearance.routine.load(draft.toTag());
        editor.markDirty(NpcSections.APPEARANCE);
        onClose();
    }

    private static Component name(String id) { return Lang.gui("motion." + id); }

    private void show(MotionClip clip) {
        time = 0;
        preview = clip;
    }

    private void setClip(boolean walking, MotionClip clip) {
        if (walking) {
            draft.walk = clip;
            draft.walking = true;
        } else {
            draft.talk = clip;
            draft.talking = true;
        }
        show(clip);
    }

    private void cycle(boolean walking, int direction) {
        var choices = walking ? RoutineData.GAITS : RoutineData.GESTURES;
        int index = choices.indexOf((walking ? draft.walk : draft.talk).name);
        int next = index < 0 && direction < 0 ? choices.size()-1 : Math.floorMod(index+direction, choices.size());
        setClip(walking, MotionClip.preset(choices.get(next)));
    }

    private void edit(boolean walking) {
        CompoundTag action = new CompoundTag();
        action.put("Motion", (walking ? draft.walk : draft.talk).write());
        minecraft.setScreen(new AnimatorScreen(this, action,
                () -> setClip(walking, MotionClip.read(action.getCompound("Motion"))),
                walking ? RoutineData.GAITS : RoutineData.GESTURES));
    }

    private void row(UiPanel panel, int x, int y, int w, boolean walking) {
        panel.add(new UiLabel(Lang.gui(walking ? "routine.walk" : "routine.talk"))).setBounds(x, y, 54, 17);
        panel.add(new UiToggle(() -> walking ? draft.walking : draft.talking, enabled -> {
            if (walking) draft.walking = enabled;
            else draft.talking = enabled;
            show(enabled ? (walking ? draft.walk : draft.talk) : null);
        })).setBounds(x+54, y, 26, 17);
        panel.add(new UiButton(Component.literal("<"), () -> cycle(walking,-1))).setBounds(x+86, y, 17, 17);
        panel.add(new UiButton(() -> name((walking ? draft.walk : draft.talk).name), () -> edit(walking)))
                .tooltip(Lang.gui("motion.edit")).setBounds(x+106, y, w-126, 17);
        panel.add(new UiButton(Component.literal(">"), () -> cycle(walking,1))).setBounds(x+w-17, y, 17, 17);
    }

    private void toggleIdle(String id) {
        if (draft.idle.remove(id)) {
            if (draft.idle.isEmpty()) draft.randomIdle = false;
            show(draft.idleEnabled() ? MotionClip.preset(draft.idle.get(0)) : null);
        } else {
            draft.idle.add(id);
            draft.randomIdle = true;
            show(MotionClip.preset(id));
        }
    }

    @Override protected void build() {
        int w = Math.min(484, width-8), x = (width-w)/2, y = (height-232)/2;
        int left = w < 410 ? 0 : 132, r = x+10+left, rw = w-20-left;
        UiPanel panel = ui.root().add(new UiPanel());
        panel.setBounds(x,y,w,232);
        panel.add(new UiLabel(title)).setBounds(x+10,y+6,w-130,16);
        panel.add(new UiButton(Lang.gui("routine.disable"), () -> {
            draft.walking = draft.talking = draft.randomIdle = false;
            show(null);
        }).style(UiButton.Style.GHOST)).setBounds(x+w-119,y+5,109,17);

        if (left > 0) {
            panel.add(new UiEntityPreview(editor::modelPreview) {
                @Override protected void draw(GuiGraphics g, int mx, int my, float partial) {
                    var model = editor.modelPreview();
                    if (model == null) return;
                    float[] sample = preview == null ? new float[MotionClip.SIZE]
                            : preview.sample((time + partial) % preview.cycle());
                    ActorMotion.preview(model, sample, () -> super.draw(g, mx, my, partial));
                }
            }.hideLabels()).setBounds(x+10,y+27,left-10,134);
            panel.add(new UiLabel(() -> preview == null ? Lang.gui("routine.preview") : name(preview.name))
                    .align(UiLabel.Align.CENTER)).setBounds(x+10,y+163,left-10,13);
            panel.add(new UiLabel(Lang.gui("routine.edit")).color(Theme.TEXT_DIM).wrap())
                    .setBounds(x+10,y+179,left-10,27);
        }
        row(panel,r,y+27,rw,true);
        row(panel,r,y+49,rw,false);
        panel.add(new UiLabel(Lang.gui("routine.idle"))).setBounds(r,y+71,54,17);
        panel.add(new UiToggle(() -> draft.randomIdle, enabled -> {
            draft.enableIdle(enabled);
            show(draft.idleEnabled() ? MotionClip.preset(draft.idle.get(0)) : null);
        })).setBounds(r+54,y+71,26,17);
        panel.add(new UiLabel(() -> draft.idle.isEmpty() ? Lang.gui("routine.empty")
                : Lang.gui("routine.selected", draft.idle.size())).color(Theme.TEXT_DIM))
                .setBounds(r+88,y+71,rw-88,17);
        int col = (rw+3)/3;
        for (int i = 0; i < RoutineData.GESTURES.size(); i++) {
            String id = RoutineData.GESTURES.get(i);
            panel.add(new UiButton(name(id), () -> toggleIdle(id)).selected(() -> draft.idle.contains(id)))
                    .setBounds(r+i%3*col, y+91+i/3*20, col-3, 17);
        }
        int half = (rw-8)/2;
        panel.add(new UiLabel(Lang.gui("routine.min"))).setBounds(r,y+177,51,17);
        panel.add(new UiLabel(Lang.gui("routine.max"))).setBounds(r+half+8,y+177,26,17);
        panel.add(new UiSlider(1,60,1, () -> draft.minPause, value -> {
            draft.minPause = (int)value;
            draft.maxPause = Math.max(draft.minPause,draft.maxPause);
        }, value -> Lang.gui("routine.seconds",(int)value))).setBounds(r+52,y+177,half-52,17);
        panel.add(new UiSlider(1,60,1, () -> draft.maxPause, value -> {
            draft.maxPause = (int)value;
            draft.minPause = Math.min(draft.minPause,draft.maxPause);
        }, value -> Lang.gui("routine.seconds",(int)value))).setBounds(r+half+35,y+177,half-27,17);
        panel.add(new UiButton(Lang.gui("motion.cancel"), this::onClose)).setBounds(x+w-151,y+205,66,18);
        panel.add(new UiButton(Lang.gui("motion.save"), this::save).style(UiButton.Style.PRIMARY))
                .setBounds(x+w-80,y+205,70,18);
    }

    @Override public void tick() {
        super.tick();
        time++;
    }
}

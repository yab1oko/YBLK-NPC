package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.render.ActorMotion;
import com.ksorgh.yblknpc.script.MotionClip;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/** A private working copy keeps preview, cancel and real script execution independent. */
public final class AnimatorScreen extends Screen {
    private static final String[] PARTS = {"head", "torso", "right_arm", "left_arm", "right_leg", "left_leg"};
    private final Screen parent;
    private final CompoundTag action;
    private final Runnable changed;
    private final List<String> presets;
    private final boolean automatic;
    private MotionClip clip;
    private boolean player, playing;
    private LivingEntity dummy;
    private int key, part = 2, ticks, preset;
    private int mx, my, drag = -1, sliderX, sliderWidth;
    private final List<Hit> hits = new ArrayList<>();
    private record Hit(int x, int y, int w, int h, Runnable click) {
        boolean inside(double a, double b) { return a >= x && b >= y && a < x + w && b < y + h; }
    }

    public AnimatorScreen(Screen parent, CompoundTag action, Runnable changed) {
        this(parent, action, changed, null);
    }

    AnimatorScreen(Screen parent, CompoundTag action, Runnable changed, List<String> choices) {
        super(Lang.gui("motion.title"));
        automatic = choices != null;
        playing = automatic;
        presets = automatic ? choices : List.of(MotionClip.PRESETS);
        this.parent = parent;
        this.action = action;
        this.changed = changed;
        this.player = action.getBoolean("Player");
        clip = MotionClip.read(action.getCompound("Motion"));
        if (automatic) clip.repeats = 1;
        preset = presets.indexOf(clip.name);
    }

    @Override protected void init() {
        if (minecraft.level != null && dummy == null) {
            var entity = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc", "npc")).create(minecraft.level);
            if (entity instanceof LivingEntity living) dummy = living;
        }
    }

    private static String label(String key, Object... args) {
        return Lang.gui("motion." + key, args).getString();
    }

    private void save() {
        action.putBoolean("Player", player);
        action.put("Motion", clip.write());
        changed.run();
        onClose();
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (playing && ++ticks >= clip.cycle() * clip.repeats) {
            if (automatic) ticks = 0;
            else playing = false;
        }
    }

    private void button(GuiGraphics g, int x, int y, int w, String text, boolean selected, Runnable click) {
        var hit = new Hit(x, y, w, 17, click);
        hits.add(hit);
        int color = selected ? Theme.accent() : hit.inside(mx, my) ? Theme.SURFACE_HOVER : Theme.SURFACE;
        Theme.drawPanel(g, x, y, w, 17, 3, color, false);
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + 5, selected ? Theme.TEXT_ON_ACCENT : Theme.TEXT, false);
    }

    private void stepper(GuiGraphics g, int x, int y, int w, String text, java.util.function.IntConsumer change) {
        button(g, x, y, 18, "<", false, () -> change.accept(-1));
        button(g, x + w - 18, y, 18, ">", false, () -> change.accept(1));
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + 5, Theme.TEXT, false);
    }

    private void selectPreset(int step) {
        preset = Math.floorMod(preset < 0 ? (step > 0 ? 0 : -1) : preset + step, presets.size());
        clip = MotionClip.preset(presets.get(preset));
        if (automatic) clip.repeats = 1;
        key = ticks = 0;
        playing = true;
    }

    private void edited() {
        playing = false;
        clip.name = "custom";
    }

    private void editValue(int axis, int value) {
        edited();
        int slot = axis == 3 ? 0 : 1 + part * 3 + axis;
        clip.keys.get(key)[slot] = axis == 3 ? Mth.clamp(value, 1, 80) : Mth.clamp(value, -180, 180);
    }

    private void slide(double x) {
        float amount = Mth.clamp((float)(x - sliderX) / sliderWidth, 0, 1);
        editValue(drag, drag == 3 ? 1 + Math.round(79 * amount) : Math.round(72 * amount - 36) * 5);
    }

    private void slider(GuiGraphics g, int x, int y, int w, int axis) {
        int value = clip.keys.get(key)[axis == 3 ? 0 : 1 + 3 * part + axis];
        String text = axis == 3 ? label("duration") : String.valueOf("XYZ".charAt(axis));
        String number = axis == 3 ? value + " t" : value + "°";
        g.drawString(font, text, x, y + 4, Theme.TEXT_DIM, false);
        g.drawString(font, number, x + w - font.width(number), y + 4, Theme.TEXT, false);
        sliderX = x + 36;
        sliderWidth = w - 74;
        var hit = new Hit(sliderX - 3, y, sliderWidth + 7, 16, () -> { drag = axis; slide(mx); });
        hits.add(hit);
        int pos = sliderX + Math.round(sliderWidth * (axis == 3 ? (value - 1) / 79f : (value + 180) / 360f));
        int zero = sliderX + (axis == 3 ? 0 : sliderWidth / 2);
        g.fill(sliderX, y + 7, sliderX + sliderWidth, y + 10, Theme.SURFACE_BORDER);
        g.fill(Math.min(zero,pos), y + 7, Math.max(zero,pos), y + 10, Theme.accent());
        g.fill(pos - 2, y + 3, pos + 3, y + 14, drag == axis || hit.inside(mx,my) ? Theme.TEXT : Theme.accent());
    }

    private void timeline(GuiGraphics g, int x, int y, int w, float time) {
        int count = clip.keys.size();
        int selected = key;
        if (playing) {
            float t = time % clip.cycle();
            for (selected = 0; selected < count - 1 && t > clip.keys.get(selected)[0]; selected++)
                t -= clip.keys.get(selected)[0];
        }
        for (int i = 0; i < count; i++) {
            int index = i;
            button(g, x + i*w/count, y, (i+1)*w/count - i*w/count - 2, Integer.toString(i+1), i == selected,
                    () -> { playing = false; key = index; });
        }
        int end = x + w - 2;
        g.fill(x, y+20, end, y+22, Theme.SURFACE_BORDER);
        float fraction = playing ? (time % clip.cycle()) / clip.cycle() : (key+1f)/count;
        g.fill(x, y+20, x + Math.round((end - x) * fraction), y+22, Theme.accent());
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        mx = mouseX;
        my = mouseY;
        hits.clear();
        int w = Math.min(442, width - 8), x = (width - w)/2, y = (height - 228)/2;
        int left = w/3, r = x + left + 14, rw = w - left - 24;
        float time = ticks + partial;
        g.fill(0, 0, width, height, Theme.SCREEN_DIM);
        Theme.drawPanel(g, x, y, w, 228, 5, Theme.panel(), true);
        g.drawString(font, title, x+10, y+10, Theme.TEXT, false);
        if (!automatic) {
            button(g, x+w-137, y+5, 59, "NPC", !player, () -> player = false);
            button(g, x+w-75, y+5, 65, label("player"), player, () -> player = true);
        }
        Theme.drawPanel(g, x+9, y+28, left-3, 104, 3, Theme.FIELD, false);
        var actor = player ? minecraft.player : dummy;
        if (actor != null) {
            float[] sample = clip.sample(time);
            if (!playing) for (int i = 1; i < sample.length; i++) sample[i] = clip.keys.get(key)[i];
            int center = x + 8 + left/2;
            float look = Mth.clamp((center - mouseX) * .45f, -23, 23);
            ActorMotion.preview(actor, sample, () -> InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g, center-left/2, y+41, center+left/2, y+131, 39, 0.06f, center-look, y+89, actor));
        }
        button(g, x+9, y+136, left-3, label(playing ? "stop" : "play"), playing,
                () -> { ticks = 0; playing = !playing; });
        String number = "custom".equals(clip.name) ? "" : (preset+1) + "/" + presets.size() + "  ";
        stepper(g, r, y+28, rw, number + label(clip.name), this::selectPreset);
        stepper(g, r, y+49, rw, label(PARTS[part]), d -> part = Math.floorMod(part+d, PARTS.length));
        for (int i = 0; i < 4; i++) slider(g, r, y+69+16*i, rw, i);
        if (automatic) g.drawString(font, Lang.gui("routine.loop"), r, y+141, Theme.TEXT_DIM, false);
        else stepper(g, r, y+136, rw, label("repeats", clip.repeats), d -> clip.repeats = Mth.clamp(clip.repeats+d, 1, 8));
        g.drawString(font, label("keys", clip.keys.size(), clip.cycle()*clip.repeats), x+10, y+159, Theme.TEXT_DIM, false);
        timeline(g, x+10, y+171, w-18, time);
        button(g, x+10, y+201, 60, label("add"), false, () -> {
            if (clip.keys.size() < MotionClip.LIMIT) {
                edited();
                clip.keys.add(key + 1, clip.keys.get(key).clone());
                key++;
            }
        });
        button(g, x+73, y+201, 55, label("remove"), false, () -> {
            if (clip.keys.size() > 1) {
                edited();
                clip.keys.remove(key);
                key = Math.min(clip.keys.size()-1, key);
            }
        });
        button(g, x+131, y+201, 45, label("zero"), false, () -> {
            edited();
            java.util.Arrays.fill(clip.keys.get(key), 1, MotionClip.SIZE, 0);
        });
        button(g, x+w-130, y+201, 55, label("cancel"), false, this::onClose);
        button(g, x+w-72, y+201, 62, label("save"), true, this::save);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        mx = (int)x;
        for (var hit : hits) if (hit.inside(x,y)) {
            hit.click.run();
            return true;
        }
        return false;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (drag < 0) return false;
        slide(x);
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        drag = -1;
        return true;
    }
}

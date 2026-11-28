package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** On/off switch aligned to the right edge of its bounds, with an animated knob. */
public class UiToggle extends UiElement {
    private static final int TRACK_WIDTH = 24;
    private static final int TRACK_HEIGHT = 12;

    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;
    private final AnimatedFloat knob;

    public UiToggle(BooleanSupplier getter, Consumer<Boolean> setter) {
        this.getter = getter;
        this.setter = setter;
        this.knob = new AnimatedFloat(getter.getAsBoolean() ? 1.0F : 0.0F, 16.0F);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        // Only the switch itself is clickable, not the empty space left of it.
        int tx = right() - TRACK_WIDTH - 2;
        return visible && mouseX >= tx && mouseX < right() && mouseY >= y && mouseY < y + height;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean on = getter.getAsBoolean();
        knob.setTarget(on ? 1.0F : 0.0F);
        float k = knob.get();
        float h = isFocused() ? 1 : hoverAnim.get();
        float tx = right() - TRACK_WIDTH;
        float ty = y + (height - TRACK_HEIGHT) / 2.0F;
        if (Theme.current().drawToggle(g, tx, y, TRACK_WIDTH, height, on, h, enabled)) {
            return;
        }

        int off = UiRender.lerpColor(Theme.SURFACE_ACTIVE, Theme.TEXT_MUTED, h * 0.5F);
        int onColor = UiRender.lerpColor(Theme.accent(), UiRender.lerpColor(Theme.accent(), 0xFFFFFFFF, 0.15F), h);
        int track = UiRender.lerpColor(off, onColor, k);
        if (!enabled) {
            track = UiRender.withAlpha(track, 0.4F);
        }
        UiRender.roundedRect(g, tx, ty, TRACK_WIDTH, TRACK_HEIGHT, TRACK_HEIGHT / 2.0F, track);
        float radius = TRACK_HEIGHT / 2.0F - 2.0F;
        float kx = tx + 2.0F + radius + k * (TRACK_WIDTH - 4.0F - radius * 2.0F);
        UiRender.circle(g, kx, ty + TRACK_HEIGHT / 2.0F, radius, enabled ? Theme.KNOB : Theme.TEXT_MUTED);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        requestFocus();
        toggle();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!enabled || !visible || !isFocused() || (keyCode != 32 && keyCode != 257 && keyCode != 335)) return false;
        toggle();
        return true;
    }

    private void toggle() {
        playClick();
        setter.accept(!getter.getAsBoolean());
    }
}

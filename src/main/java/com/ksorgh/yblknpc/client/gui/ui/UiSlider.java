package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;

/** Horizontal slider with snapping steps; arrow keys adjust it once it has focus. */
public class UiSlider extends UiElement {
    private static final int VALUE_WIDTH = 38;

    private final double min;
    private final double max;
    private final double step;
    private final DoubleSupplier getter;
    private final DoubleConsumer setter;
    private final DoubleFunction<Component> formatter;
    private final AnimatedFloat position;
    private boolean dragging;

    public UiSlider(double min, double max, double step, DoubleSupplier getter, DoubleConsumer setter,
                    DoubleFunction<Component> formatter) {
        this.min = min;
        this.max = max;
        this.step = step;
        this.getter = getter;
        this.setter = setter;
        this.formatter = formatter;
        this.position = new AnimatedFloat(fraction(getter.getAsDouble()), 24.0F);
    }

    private float fraction(double value) {
        return max > min ? (float) Mth.clamp((value - min) / (max - min), 0.0, 1.0) : 0.0F;
    }

    private double snap(double value) {
        double clamped = Mth.clamp(value, min, max);
        if (step > 0) {
            clamped = min + Math.round((clamped - min) / step) * step;
        }
        return Mth.clamp(clamped, min, max);
    }

    private int trackLeft() {
        return x + 4;
    }

    private int trackRight() {
        return right() - VALUE_WIDTH - 6;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        double value = getter.getAsDouble();
        position.setTarget(fraction(value));
        float f = dragging ? fraction(value) : position.get();
        if (dragging) {
            position.snap(f);
        }
        float h = Math.max(hoverAnim.get(), dragging ? 1.0F : 0.0F);
        int left = trackLeft();
        int right = trackRight();
        float cy = y + height / 2.0F;
        int accent = enabled ? Theme.accent() : Theme.TEXT_MUTED;

        if (!Theme.current().drawSlider(g, left, y, right - left, height, f, h, enabled)) {
            UiRender.roundedRect(g, left, cy - 2, right - left, 4, 2, Theme.SURFACE_ACTIVE);
            float knobX = left + (right - left) * f;
            UiRender.roundedRect(g, left, cy - 2, knobX - left, 4, 2, accent);
            float radius = 4.0F + h * 1.0F;
            if (isFocused() || dragging) {
                UiRender.circle(g, knobX, cy, radius + 3.0F, Theme.accent(0x40));
            }
            UiRender.circle(g, knobX, cy, radius, enabled ? Theme.KNOB : Theme.TEXT_MUTED);
        }

        float valueX = right() - VALUE_WIDTH;
        if (Theme.pixelPerfect()) {
            Theme.drawField(g, valueX, y, VALUE_WIDTH, height, 0.0F, 0.0F, false);
        } else {
            UiRender.roundedRect(g, valueX, y + 1, VALUE_WIDTH, height - 2, Theme.RADIUS_SMALL, Theme.FIELD);
        }
        Component shown = formatter.apply(value);
        UiRender.fieldText(g, font(), shown, valueX + (VALUE_WIDTH - font().width(shown)) / 2.0F, y + (height - 8) / 2.0F + 0.5F,
                enabled ? Theme.FIELD_TEXT : Theme.FIELD_TEXT_MUTED);
    }

    private void setFromMouse(double mouseX) {
        double f = Mth.clamp((mouseX - trackLeft()) / (double) Math.max(1, trackRight() - trackLeft()), 0.0, 1.0);
        double value = snap(min + (max - min) * f);
        if (value != getter.getAsDouble()) {
            setter.accept(value);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !enabled || !isMouseOver(mouseX, mouseY) || mouseX > trackRight() + 6) {
            return false;
        }
        dragging = true;
        requestFocus();
        captureMouse();
        setFromMouse(mouseX);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            setFromMouse(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging) {
            dragging = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        double increment = step > 0 ? step : (max - min) / 100.0;
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_DOWN) {
            setter.accept(snap(getter.getAsDouble() - increment));
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_UP) {
            setter.accept(snap(getter.getAsDouble() + increment));
            return true;
        }
        return false;
    }
}

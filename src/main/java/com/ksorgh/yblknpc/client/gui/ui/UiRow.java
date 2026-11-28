package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Lays its children out side by side with equal widths, e.g. a group of buttons in one form row. */
public class UiRow extends UiContainer {
    private final int gap;
    /** Width of the last child (e.g. a small remove button); 0 shares the width equally. */
    private int lastWidth;

    public UiRow() {
        this(3);
    }

    public UiRow(int gap) {
        this.gap = gap;
    }

    /** Buttons acting as a single choice ("segmented control"). */
    public static <T> UiRow segmented(List<T> options, Function<T, Component> label, Supplier<T> getter, Consumer<T> setter) {
        UiRow row = new UiRow(2);
        for (T option : options) {
            row.add(new UiButton(label.apply(option), () -> setter.accept(option)).selected(() -> getter.get() == option));
        }
        return row;
    }

    @Override
    protected void layout() {
        int count = children.size();
        if (count == 0) {
            return;
        }
        int fixed = lastWidth > 0 && count > 1 ? lastWidth : 0;
        int shared = fixed > 0 ? count - 1 : count;
        int each = (width - fixed - gap * (count - 1)) / shared;
        for (int i = 0; i < count; i++) {
            int cx = x + i * (each + gap);
            int w = i == count - 1 ? right() - cx : each;
            children.get(i).setBounds(cx, y, w, height);
        }
    }

    /** The last child gets this width; the others share the rest. */
    public UiRow fixedLast(int width) {
        lastWidth = width;
        return this;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return visible && mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }
}

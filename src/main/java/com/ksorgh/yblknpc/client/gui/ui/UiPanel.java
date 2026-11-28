package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Rounded translucent panel with an optional title header and drop shadow. */
public class UiPanel extends UiContainer {
    public static final int HEADER_HEIGHT = 22;

    @Nullable
    private Component title;
    private boolean shadow = true;
    private int fill = -1;

    public UiPanel title(@Nullable Component title) {
        this.title = title;
        return this;
    }

    public UiPanel shadow(boolean shadow) {
        this.shadow = shadow;
        return this;
    }

    /** Overrides the theme panel color. */
    public UiPanel fill(int fill) {
        this.fill = fill;
        return this;
    }

    /** Top of the area below the header. */
    public int contentTop() {
        return title != null ? y + HEADER_HEIGHT : y;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return visible && mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (shadow && (Theme.SHADOW >>> 24) != 0) {
            UiRender.shadow(g, x, y, width, height, Theme.RADIUS + 2, 8, Theme.SHADOW);
        }
        Theme.drawPanel(g, x, y, width, height, Theme.RADIUS + 2, fill != -1 ? fill : Theme.panel(), false);
        if (title != null) {
            UiRender.rect(g, x + 1, y + HEADER_HEIGHT - 1, width - 2, 1, Theme.SEPARATOR);
            int textX = x + 8;
            if (Theme.current().titleMark()) {
                UiRender.roundedRect(g, x + 8, y + 8, 3, HEADER_HEIGHT - 16, 1.5F, Theme.accent());
                textX = x + 15;
            }
            UiRender.text(g, font(), UiRender.ellipsize(font(), title, width - 30), textX, y + (HEADER_HEIGHT - 8) / 2.0F, Theme.TEXT);
        }
    }
}

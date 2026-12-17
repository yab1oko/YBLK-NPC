package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.Supplier;

/** Single-line (ellipsized) or wrapped text. */
public class UiLabel extends UiElement {
    public enum Align { LEFT, CENTER, RIGHT }

    private Supplier<Component> text;
    private int color = Theme.TEXT;
    private Align align = Align.LEFT;
    private boolean wrap;

    public UiLabel(Component text) {
        this(() -> text);
    }

    public UiLabel(Supplier<Component> text) {
        this.text = text;
    }

    public UiLabel color(int color) {
        this.color = color;
        return this;
    }

    public UiLabel align(Align align) {
        this.align = align;
        return this;
    }

    /** Wraps the text to the width; {@link #wrappedHeight()} gives the height needed. */
    public UiLabel wrap() {
        this.wrap = true;
        return this;
    }

    public void setText(Component text) {
        this.text = () -> text;
    }

    public int wrappedHeight() {
        return Math.max(1, font().split(text.get(), Math.max(1, width)).size()) * 10;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = font();
        int c = enabled ? color : Theme.TEXT_MUTED;
        if (wrap) {
            List<FormattedCharSequence> lines = font.split(text.get(), Math.max(1, width));
            for (int i = 0; i < lines.size(); i++) {
                drawLine(g, font, lines.get(i), y + i * 10, c);
            }
        } else {
            drawLine(g, font, UiRender.ellipsize(font, text.get(), width), y + (height - 8) / 2, c);
        }
    }

    private void drawLine(GuiGraphics g, Font font, FormattedCharSequence line, int lineY, int c) {
        int w = font.width(line);
        float lineX = switch (align) {
            case LEFT -> x;
            case CENTER -> x + (width - w) / 2.0F;
            case RIGHT -> right() - w;
        };
        UiRender.text(g, font, line, lineX, lineY, c);
    }
}

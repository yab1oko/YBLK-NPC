package com.ksorgh.yblknpc.client.gui.ui.theme;

import net.minecraft.client.gui.GuiGraphics;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;

/**
 * A look of the interface: the palette written into {@link Theme} and, where colors are not enough, its own
 * drawing of panels, buttons and fields. Hooks return false to fall back to the default (rounded, flat) drawing.
 */
public interface UiTheme {
    String id();

    /** Writes this theme's colors into the shared palette. */
    void applyPalette(Theme.Palette palette);

    /** 1 keeps rounded corners, 0 draws everything square. */
    default float cornerScale() {
        return 1.0F;
    }

    /** Whether panel opacity from the client config applies. */
    default boolean translucentPanels() {
        return true;
    }

    default boolean drawPanel(GuiGraphics g, float x, float y, float w, float h, boolean raised) {
        return false;
    }

    default boolean drawButton(GuiGraphics g, UiButton.Style style, int x, int y, int w, int h, float hover, float selected,
                               boolean enabled) {
        return false;
    }

    /** Text color on a button, given the color the default look would use. */
    default int buttonText(UiButton.Style style, float hover, float selected, boolean enabled, int fallback) {
        return fallback;
    }

    default boolean buttonTextShadow() {
        return false;
    }

    default boolean drawField(GuiGraphics g, float x, float y, float w, float h, float hover, float focus, boolean invalid) {
        return false;
    }

    default boolean drawTooltip(GuiGraphics g, float x, float y, float w, float h) {
        return false;
    }

    /** The accent color in this theme, given the one chosen in the config. */
    default int accent(int configured) {
        return configured;
    }

    /** Whether panel titles get the small accent mark in front. */
    default boolean titleMark() {
        return true;
    }

    /** An on/off switch inside the given bounds (right-aligned by the caller). */
    default boolean drawToggle(GuiGraphics g, float x, float y, float w, float h, boolean on, float hover, boolean enabled) {
        return false;
    }

    /** The track and knob of a slider; {@code fraction} is the knob position 0..1. */
    default boolean drawSlider(GuiGraphics g, int x, int y, int w, int h, float fraction, float hover, boolean enabled) {
        return false;
    }

    /** The highlight of a selected list row or tab. */
    default boolean drawSelection(GuiGraphics g, float x, float y, float w, float h) {
        return false;
    }

    /** An 18x18 inventory slot frame. */
    default boolean drawSlot(GuiGraphics g, int x, int y) {
        return false;
    }

    /** The selected tab of a vertical tab bar; by default like a selected list row. */
    default boolean drawTabSelection(GuiGraphics g, float x, float y, float w, float h) {
        return drawSelection(g, x, y, w, h);
    }

    /** A box holding one item (item pickers, icons); false falls back to a field. */
    default boolean drawItemSlot(GuiGraphics g, int x, int y, int w, int h, float hover) {
        return false;
    }

    /** Whether text inside fields, dropdowns and lists is drawn with a shadow. */
    default boolean fieldTextShadow() {
        return false;
    }

    /** Everything on whole pixels and no sliding or scaling animations, so textures stay crisp at any GUI scale. */
    default boolean pixelPerfect() {
        return false;
    }
}

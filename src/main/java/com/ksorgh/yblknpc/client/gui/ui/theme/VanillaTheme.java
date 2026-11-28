package com.ksorgh.yblknpc.client.gui.ui.theme;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.ResourceLocation;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;

/**
 * The look of the game's own screens, drawn with its own textures: the gray beveled container background (#C6C6C6),
 * the button, slider and checkbox textures, slots, black text fields with light shadowed text, dark #404040 labels
 * without shadow, and the darkened world behind the screen as vanilla menus have it. No accent colors, square
 * corners, and everything on whole pixels so it stays crisp at every GUI scale.
 */
public class VanillaTheme implements UiTheme {
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/demo_background.png");
    private static final ResourceLocation CHECKBOX = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/checkbox.png");
    private static final ResourceLocation CONTAINER = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/container/generic_54.png");
    /** Vanilla label gray. */
    private static final int LABEL = 0xFF404040;
    /** EditBox colors: black inside, gray frame (white while focused), light text with a shadow. */
    private static final int FIELD_FILL = 0xFF000000;
    private static final int FIELD_BORDER = 0xFFA0A0A0;

    @Override
    public String id() {
        return "vanilla";
    }

    @Override
    public void applyPalette(Theme.Palette p) {
        // Screen.renderBackground darkens the world with C0101010..D0101010.
        p.screenDim = 0xC8101010;
        p.panelRgb = 0xC6C6C6;
        p.panelRaisedRgb = 0xC6C6C6;
        p.panelBorder = 0xFF000000;
        p.header = 0x00000000;
        p.surface = 0x30FFFFFF;
        p.surfaceHover = 0x50FFFFFF;
        p.surfaceActive = 0xFF8B8B8B;
        p.surfaceBorder = 0xFF555555;
        p.field = FIELD_FILL;
        p.fieldHover = FIELD_FILL;
        p.fieldText = 0xFFE0E0E0;
        p.fieldTextMuted = 0xFF808080;
        p.fieldTextDim = 0xFFA0A0A0;
        p.separator = 0xFF8B8B8B;
        p.shadow = 0x00000000;
        p.scrollbar = 0xFF6B6B6B;
        p.text = LABEL;
        p.textDim = LABEL;
        p.textMuted = 0xFF555555;
        p.textOnAccent = 0xFFFFFFFF;
        p.danger = 0xFFAA0000;
        p.success = 0xFF006F00;
        p.warning = 0xFF8A5A00;
        p.tooltip = 0xF0100010;
        p.tooltipText = 0xFFFFFFFF;
        p.tooltipDim = 0xFFAAAAAA;
        p.knob = 0xFFC6C6C6;
        p.textSelected = 0xFFFFFFFF;
    }

    @Override
    public float cornerScale() {
        return 0.0F;
    }

    @Override
    public boolean translucentPanels() {
        return false;
    }

    /** The game's screens have no accent color; marks and focus use the label gray. */
    @Override
    public int accent(int configured) {
        return LABEL;
    }

    @Override
    public boolean titleMark() {
        return false;
    }

    @Override
    public boolean drawPanel(GuiGraphics g, float x, float y, float w, float h, boolean raised) {
        blit(() -> g.blitNineSliced(PANEL, (int) x, (int) y, (int) w, (int) h, 4, 248, 166, 0, 0));
        return true;
    }

    @Override
    public boolean drawButton(GuiGraphics g, UiButton.Style style, int x, int y, int w, int h, float hover, float selected,
                              boolean enabled) {
        // Every style is a real game button; a pressed (selected) one shows the highlighted texture.
        int state = !enabled ? 0 : hover > 0.5F || selected > 0.5F ? 2 : 1;
        blit(() -> g.blitNineSliced(AbstractWidget.WIDGETS_LOCATION, x, y, w, h, 20, 4, 200, 20, 0, 46 + state * 20));
        if (selected > 0.0F) {
            UiRender.rect(g, x + 2, y + h - 3, w - 4, 1, UiRender.withAlpha(0xFFFFFFFF, selected));
        }
        return true;
    }

    @Override
    public int buttonText(UiButton.Style style, float hover, float selected, boolean enabled, int fallback) {
        if (!enabled) {
            return 0xFFA0A0A0;
        }
        if (style == UiButton.Style.DANGER) {
            return hover > 0.5F ? 0xFFFF8080 : 0xFFFFB0B0;
        }
        return 0xFFFFFFFF;
    }

    @Override
    public boolean buttonTextShadow() {
        return true;
    }

    @Override
    public boolean drawField(GuiGraphics g, float x, float y, float w, float h, float hover, float focus, boolean invalid) {
        UiRender.rect(g, x, y, w, h, FIELD_FILL);
        int border = invalid ? 0xFFFF5555 : focus > 0.5F ? 0xFFFFFFFF : FIELD_BORDER;
        UiRender.roundedBorder(g, x, y, w, h, 0, 1.0F, border);
        return true;
    }

    @Override
    public boolean fieldTextShadow() {
        return true;
    }

    @Override
    public boolean pixelPerfect() {
        return true;
    }

    @Override
    public boolean drawTooltip(GuiGraphics g, float x, float y, float w, float h) {
        // The game's tooltip colors: near-black fill with a purple frame.
        UiRender.rect(g, x, y, w, h, Theme.TOOLTIP);
        UiRender.gradientV(g, x, y, 1, h, 0x505000FF, 0x5028007F);
        UiRender.gradientV(g, x + w - 1, y, 1, h, 0x505000FF, 0x5028007F);
        UiRender.rect(g, x, y, w, 1, 0x505000FF);
        UiRender.rect(g, x, y + h - 1, w, 1, 0x5028007F);
        return true;
    }

    /** The game's checkbox texture at its own 20x20 size (scaled down it loses pixels), centered on the control. */
    @Override
    public boolean drawToggle(GuiGraphics g, float x, float y, float w, float h, boolean on, float hover, boolean enabled) {
        int size = 20;
        int bx = Math.round(x + w - size);
        int by = Math.round(y + (h - size) / 2.0F);
        blit(() -> {
            if (!enabled) {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, UiRender.alpha() * 0.5F);
            }
            g.blit(CHECKBOX, bx, by, size, size, hover > 0.5F ? 20.0F : 0.0F, on ? 20.0F : 0.0F, 20, 20, 64, 64);
        });
        return true;
    }

    /** The game's slider: its track texture and the button-like handle. */
    @Override
    public boolean drawSlider(GuiGraphics g, int x, int y, int w, int h, float fraction, float hover, boolean enabled) {
        int handleX = x + (int) (fraction * (w - 8));
        int handleY = (enabled && hover > 0.5F ? 3 : 2) * 20;
        blit(() -> {
            g.blitNineSliced(AbstractSliderButton.SLIDER_LOCATION, x, y, w, h, 20, 4, 200, 20, 0, 0);
            g.blitNineSliced(AbstractSliderButton.SLIDER_LOCATION, handleX, y, 8, h, 20, 4, 200, 20, 0, handleY);
        });
        return true;
    }

    /** Like the selected entry of the game's lists (worlds, servers): a white frame around a black row. */
    @Override
    public boolean drawSelection(GuiGraphics g, float x, float y, float w, float h) {
        UiRender.rect(g, x, y, w, h, FIELD_FILL);
        UiRender.roundedBorder(g, x, y, w, h, 0, 1.0F, 0xFFFFFFFF);
        return true;
    }

    /** A slot cut out of the game's chest texture. */
    @Override
    public boolean drawSlot(GuiGraphics g, int x, int y) {
        blit(() -> g.blit(CONTAINER, x, y, 7, 17, 18, 18));
        return true;
    }

    /** The selected tab is pressed in like a slot, its label white with a shadow as on buttons. */
    @Override
    public boolean drawTabSelection(GuiGraphics g, float x, float y, float w, float h) {
        return drawItemSlot(g, Math.round(x), Math.round(y), Math.round(w), Math.round(h), 0.0F);
    }

    /** Any size of inventory slot: gray with the dark top/left and white bottom/right edge, lit while hovered. */
    @Override
    public boolean drawItemSlot(GuiGraphics g, int x, int y, int w, int h, float hover) {
        UiRender.rect(g, x, y, w, h, 0xFF8B8B8B);
        UiRender.rect(g, x, y, w - 1, 1, 0xFF373737);
        UiRender.rect(g, x, y, 1, h - 1, 0xFF373737);
        UiRender.rect(g, x + 1, y + h - 1, w - 1, 1, 0xFFFFFFFF);
        UiRender.rect(g, x + w - 1, y + 1, 1, h - 1, 0xFFFFFFFF);
        if (hover > 0.5F) {
            UiRender.rect(g, x + 1, y + 1, w - 2, h - 2, 0x80FFFFFF);
        }
        return true;
    }

    private static void blit(Runnable draw) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, UiRender.alpha());
        draw.run();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}

package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.Font;
import com.ksorgh.yblknpc.client.gui.ui.theme.UiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Push button with hover and press transitions, an optional item icon and a "selected" state for segments. */
public class UiButton extends UiElement {
    public enum Style { PRIMARY, SECONDARY, DANGER, GHOST }

    private final Supplier<Component> label;
    private final Runnable onPress;
    private final AnimatedFloat press = new AnimatedFloat(0.0F, 14.0F);
    private final AnimatedFloat selectAnim = new AnimatedFloat(0.0F, 16.0F);
    private Style style = Style.SECONDARY;
    @Nullable
    private ItemStack icon;
    @Nullable
    private BooleanSupplier selected;

    public UiButton(Component label, Runnable onPress) {
        this(() -> label, onPress);
    }

    public UiButton(Supplier<Component> label, Runnable onPress) {
        this.label = label;
        this.onPress = onPress;
    }

    public UiButton style(Style style) {
        this.style = style;
        return this;
    }

    public Component label() {
        return label.get();
    }

    public UiButton icon(@Nullable ItemStack icon) {
        this.icon = icon;
        return this;
    }

    /** Highlights the button while the supplier is true, e.g. for segmented choices. */
    public UiButton selected(BooleanSupplier selected) {
        this.selected = selected;
        return this;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float h = hoverAnim.get();
        float p = press.get();
        boolean isSelected = selected != null && selected.getAsBoolean();
        selectAnim.setTarget(isSelected ? 1.0F : 0.0F);
        float s = selectAnim.get();

        int accent = Theme.accent();
        int fill;
        int textColor;
        switch (style) {
            case PRIMARY -> {
                fill = UiRender.lerpColor(accent, UiRender.lerpColor(accent, 0xFFFFFFFF, 0.18F), h);
                textColor = Theme.TEXT_ON_ACCENT;
            }
            case DANGER -> {
                fill = UiRender.lerpColor(UiRender.withAlpha(Theme.DANGER, 0.25F), UiRender.withAlpha(Theme.DANGER, 0.5F), h);
                textColor = UiRender.lerpColor(Theme.DANGER, Theme.TEXT, 0.35F);
            }
            case GHOST -> {
                fill = UiRender.lerpColor(0x00FFFFFF, Theme.SURFACE_HOVER, h);
                textColor = UiRender.lerpColor(Theme.TEXT_DIM, Theme.TEXT, h);
            }
            default -> {
                fill = UiRender.lerpColor(Theme.SURFACE, Theme.SURFACE_HOVER, h);
                textColor = Theme.TEXT;
            }
        }
        if (s > 0.0F) {
            fill = UiRender.lerpColor(fill, Theme.accent(0x66), s);
            textColor = UiRender.lerpColor(textColor, Theme.TEXT_SELECTED, s);
        }
        if (!enabled) {
            fill = UiRender.withAlpha(fill, 0.4F);
            textColor = Theme.TEXT_MUTED;
        }
        UiTheme theme = Theme.current();
        textColor = theme.buttonText(style, h, s, enabled, textColor);
        if (!theme.drawButton(g, style, x, y, width, height, h, s, enabled)) {
            float inset = p * 0.75F;
            UiRender.roundedRect(g, x + inset, y + inset, width - inset * 2, height - inset * 2, Theme.RADIUS, fill);
            if (style == Style.SECONDARY && enabled) {
                UiRender.roundedBorder(g, x + inset, y + inset, width - inset * 2, height - inset * 2, Theme.RADIUS, 1.0F,
                        UiRender.lerpColor(Theme.SURFACE_BORDER, Theme.accent(0x60), Math.max(h * 0.6F, s)));
            }
        }

        Font font = font();
        Component text = label.get();
        boolean hasText = !text.getString().isEmpty();
        int iconSize = icon != null && !icon.isEmpty() ? 16 : 0;
        int gap = iconSize > 0 && hasText ? 3 : 0;
        int maxText = Math.max(0, width - 8 - iconSize - gap);
        FormattedCharSequence seq = UiRender.ellipsize(font, text, maxText);
        int contentWidth = iconSize + gap + (hasText ? font.width(seq) : 0);
        int cx = x + (width - contentWidth) / 2;
        if (iconSize > 0) {
            g.renderItem(icon, cx, y + (height - 16) / 2);
        }
        if (hasText) {
            if (theme.buttonTextShadow()) {
                UiRender.textShadowed(g, font, seq, cx + iconSize + gap, y + (height - 8) / 2.0F + 0.5F, textColor);
            } else {
                UiRender.text(g, font, seq, cx + iconSize + gap, y + (height - 8) / 2.0F + 0.5F, textColor);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        playClick();
        press.snap(1.0F);
        press.setTarget(0.0F);
        onPress.run();
        return true;
    }
}

package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Vertical tab bar with item icons and an indicator that slides to the selected tab. */
public class UiTabBar extends UiElement {
    public record Tab(Component label, ItemStack icon) {
    }

    private final List<Tab> tabs = new ArrayList<>();
    private final IntSupplier selected;
    private final IntConsumer onSelect;
    private final AnimatedFloat indicator = new AnimatedFloat(-1.0F, 16.0F);
    private final List<AnimatedFloat> hovers = new ArrayList<>();

    public UiTabBar(List<Tab> tabs, IntSupplier selected, IntConsumer onSelect) {
        this.tabs.addAll(tabs);
        this.selected = selected;
        this.onSelect = onSelect;
        for (int i = 0; i < tabs.size(); i++) {
            hovers.add(new AnimatedFloat(0.0F, 16.0F));
        }
    }

    private float tabHeight() {
        return tabs.isEmpty() ? 0 : Math.min(22.0F, height / (float) tabs.size());
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = font();
        float th = tabHeight();
        int current = selected.getAsInt();
        if (indicator.target() < 0) {
            indicator.snap(current * th);
        }
        indicator.setTarget(current * th);
        if (Theme.pixelPerfect()) {
            indicator.snap(current * th);
        }
        float iy = y + indicator.get();
        if (!Theme.current().drawTabSelection(g, x + 2, iy + 1, width - 4, th - 2)) {
            UiRender.roundedRect(g, x + 2, iy + 1, width - 4, th - 2, Theme.RADIUS, Theme.accent(0x38));
            UiRender.roundedRect(g, x + 2, iy + 4, 2, th - 8, 1, Theme.accent());
        }

        boolean small = th < 18;
        for (int i = 0; i < tabs.size(); i++) {
            Tab tab = tabs.get(i);
            float ty = y + i * th;
            boolean over = mouseX >= x && mouseX < right() && mouseY >= ty && mouseY < ty + th;
            AnimatedFloat hover = hovers.get(i);
            hover.setTarget(over && i != current ? 1.0F : 0.0F);
            float h = hover.get();
            if (h > 0.01F) {
                UiRender.roundedRect(g, x + 2, ty + 1, width - 4, th - 2, Theme.RADIUS, UiRender.withAlpha(Theme.SURFACE, h));
            }
            int textX = x + 8;
            // The hovered tab's label slides a little, except in pixel-perfect themes.
            float slide = Theme.pixelPerfect() ? 0.0F : h;
            if (!tab.icon().isEmpty()) {
                float scale = small ? 0.625F : 0.75F;
                g.pose().pushPose();
                g.pose().translate(textX + slide, Theme.pixelPerfect() ? Math.round(ty + (th - 16 * scale) / 2.0F) : ty + (th - 16 * scale) / 2.0F, 0.0F);
                g.pose().scale(scale, scale, 1.0F);
                g.renderItem(tab.icon(), 0, 0);
                g.pose().popPose();
                textX += (int) (16 * scale) + 4;
            }
            int color = i == current ? Theme.TEXT_SELECTED : UiRender.lerpColor(Theme.TEXT_DIM, Theme.TEXT, h);
            FormattedCharSequence label = UiRender.ellipsize(font, tab.label(), right() - textX - 4);
            if (i == current && Theme.current().buttonTextShadow()) {
                UiRender.textShadowed(g, font, label, textX + slide, ty + (th - 8) / 2.0F + 0.5F, color);
            } else {
                UiRender.text(g, font, label, textX + slide, ty + (th - 8) / 2.0F + 0.5F, color);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int index = (int) ((mouseY - y) / tabHeight());
        if (index >= 0 && index < tabs.size() && index != selected.getAsInt()) {
            playClick();
            onSelect.accept(index);
        }
        return true;
    }
}

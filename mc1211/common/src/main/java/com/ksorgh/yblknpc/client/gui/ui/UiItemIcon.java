package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** A read-only item with its count and the item tooltip. */
public class UiItemIcon extends UiElement {
    private final ItemStack stack;

    public UiItemIcon(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!Theme.current().drawItemSlot(g, x, y, width, height, 0.0F)) {
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS_SMALL, Theme.FIELD);
        }
        int ix = x + (width - 16) / 2;
        int iy = y + (height - 16) / 2;
        g.renderItem(stack, ix, iy);
        g.renderItemDecorations(font(), stack, ix, iy);
    }

    @Override
    public UiElement findTooltipTarget(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY) && !stack.isEmpty() ? this : null;
    }

    @Override
    public List<Component> getTooltip() {
        return Screen.getTooltipFromItem(Minecraft.getInstance(), stack);
    }
}

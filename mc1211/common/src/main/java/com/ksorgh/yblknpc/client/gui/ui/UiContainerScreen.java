package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Container screen in the interface style: panels, slot backgrounds and widgets come from the element tree;
 * slots, dragging and item tooltips stay vanilla. There is no open animation, because slots must not move.
 */
public abstract class UiContainerScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    protected final UiHost ui = new UiHost();

    protected UiContainerScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        Theme.current();
        ui.reset(width, height);
        build();
    }

    protected abstract void build();

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        UiRender.rect(g, 0, 0, width, height, Theme.SCREEN_DIM);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ui.render(g, mouseX, mouseY, partialTick);
        for (Slot slot : menu.slots) {
            // Hidden slots (e.g. of a tab that is not shown) have no background either, as vanilla draws no item there.
            if (!slot.isActive()) {
                continue;
            }
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            if (!Theme.current().drawSlot(g, x, y)) {
                UiRender.roundedRect(g, x, y, 18, 18, 2, Theme.FIELD);
                UiRender.roundedBorder(g, x, y, 18, 18, 2, 1.0F, Theme.SURFACE_BORDER);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // Labels are part of the element tree.
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return ui.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = ui.mouseReleased(mouseX, mouseY, button);
        return super.mouseReleased(mouseX, mouseY, button) || handled;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return ui.mouseDragged(mouseX, mouseY, button, dragX, dragY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,double horizontal,double delta) {
        return ui.mouseScrolled(mouseX, mouseY, delta) || super.mouseScrolled(mouseX,mouseY,horizontal,delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ui.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        if (ui.isTyping()) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return ui.charTyped(codePoint, modifiers) || super.charTyped(codePoint, modifiers);
    }

    @Override
    protected void containerTick() {
        ui.tick();
    }

    @Override
    public void removed() {
        ui.close();
        super.removed();
    }
}

package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A "ghost" item slot for configuration: it shows a stack but holds no real item. Left click asks the
 * callback for a new stack (usually opening the item picker); the wheel changes the count; right click clears.
 */
public class UiItemSlot extends UiElement {
    public static final int SIZE = 20;

    private final Supplier<ItemStack> getter;
    private final Consumer<ItemStack> setter;
    @Nullable
    private Runnable onPick;
    @Nullable
    private Component emptyHint;

    public UiItemSlot(Supplier<ItemStack> getter, Consumer<ItemStack> setter) {
        this.getter = getter;
        this.setter = setter;
        this.width = SIZE;
        this.height = SIZE;
    }

    /** What happens on left click; without it the slot opens the default item picker. */
    public UiItemSlot onPick(@Nullable Runnable onPick) {
        this.onPick = onPick;
        return this;
    }

    public UiItemSlot emptyHint(@Nullable Component emptyHint) {
        this.emptyHint = emptyHint;
        return this;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float h = hoverAnim.get();
        if (!Theme.current().drawItemSlot(g, x, y, width, height, h)) {
            Theme.drawField(g, x, y, width, height, h, h * 0.8F, false);
        }
        ItemStack stack = getter.get();
        if (!stack.isEmpty()) {
            int ix = x + (width - 16) / 2;
            int iy = y + (height - 16) / 2;
            g.renderItem(stack, ix, iy);
            g.renderItemDecorations(font(), stack, ix, iy);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        playClick();
        if (button == 1) {
            setter.accept(ItemStack.EMPTY);
        } else if (button == 0) {
            if (onPick != null) {
                onPick.run();
            } else {
                UiHost host = host();
                if (host != null) {
                    ItemPickerPopup.open(host, this, stack -> setter.accept(stack));
                }
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        ItemStack stack = getter.get();
        if (!enabled || stack.isEmpty()) {
            return false;
        }
        int count = Math.max(1, Math.min(stack.getMaxStackSize(), stack.getCount() + (delta > 0 ? 1 : -1)));
        if (count != stack.getCount()) {
            ItemStack copy = stack.copy();
            copy.setCount(count);
            setter.accept(copy);
        }
        return true;
    }

    @Override
    @Nullable
    public UiElement findTooltipTarget(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY) ? this : null;
    }

    @Override
    @Nullable
    public List<Component> getTooltip() {
        ItemStack stack = getter.get();
        List<Component> lines = new ArrayList<>();
        if (!stack.isEmpty()) {
            lines.addAll(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
        } else if (emptyHint != null) {
            lines.add(emptyHint);
        }
        List<Component> extra = super.getTooltip();
        if (extra != null) {
            lines.addAll(extra);
        }
        lines.add(com.ksorgh.yblknpc.util.Lang.gui("item_slot.hint").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        return lines;
    }
}

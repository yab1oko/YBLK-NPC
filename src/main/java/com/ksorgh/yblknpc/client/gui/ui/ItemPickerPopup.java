package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Picks an item either from the player's own inventory (keeping its full NBT, e.g. enchantments or gun
 * attachments) or from every registered item.
 */
public final class ItemPickerPopup extends UiPopup {
    private static final int COLUMNS = 9;
    private static final int CELL = 18;
    private static final int ROWS = 6;
    private static boolean lastModeInventory = true;

    private final Consumer<ItemStack> onPick;
    private final ItemGrid grid;
    private final UiTextField search;
    private boolean inventoryMode = lastModeInventory;

    private ItemPickerPopup(Consumer<ItemStack> onPick) {
        this.onPick = onPick;
        add(new UiButton(Lang.gui("item_picker.inventory"), () -> setMode(true)).selected(() -> inventoryMode))
                .tooltip(Lang.gui("item_picker.inventory.tooltip"));
        add(new UiButton(Lang.gui("item_picker.all"), () -> setMode(false)).selected(() -> !inventoryMode))
                .tooltip(Lang.gui("item_picker.all.tooltip"));
        search = add(new UiTextField(Lang.gui("common.search")));
        search.placeholder(Lang.gui("common.search"));
        grid = add(new ItemGrid());
        search.onChange(text -> grid.refresh());
    }

    public static void open(UiHost host, UiElement anchor, Consumer<ItemStack> onPick) {
        ItemPickerPopup popup = new ItemPickerPopup(onPick);
        int w = COLUMNS * CELL + 16;
        int h = ROWS * CELL + Theme.CONTROL_HEIGHT * 2 + 22;
        popup.placeNear(anchor, w, h, host.screenWidth(), host.screenHeight());
        host.openPopup(popup);
        popup.grid.refresh();
        popup.search.requestFocus();
    }

    private void setMode(boolean inventory) {
        inventoryMode = inventory;
        lastModeInventory = inventory;
        grid.refresh();
    }

    @Override
    protected void layout() {
        int half = (width - 12 - 4) / 2;
        children.get(0).setBounds(x + 6, y + 6, half, Theme.CONTROL_HEIGHT);
        children.get(1).setBounds(x + 6 + half + 4, y + 6, half, Theme.CONTROL_HEIGHT);
        search.setBounds(x + 6, y + 8 + Theme.CONTROL_HEIGHT, width - 12, Theme.CONTROL_HEIGHT);
        grid.setBounds(x + 8, y + 12 + Theme.CONTROL_HEIGHT * 2, COLUMNS * CELL, ROWS * CELL);
    }

    private final class ItemGrid extends UiElement {
        private final List<ItemStack> stacks = new ArrayList<>();
        private final AnimatedFloat scroll = new AnimatedFloat(0.0F, 18.0F);

        void refresh() {
            stacks.clear();
            String filter = search.getValue().toLowerCase(Locale.ROOT).trim();
            if (inventoryMode) {
                Player player = Minecraft.getInstance().player;
                if (player != null) {
                    for (ItemStack stack : player.getInventory().items) {
                        addIfMatches(stack, filter);
                    }
                    for (ItemStack stack : player.getInventory().armor) {
                        addIfMatches(stack, filter);
                    }
                    for (ItemStack stack : player.getInventory().offhand) {
                        addIfMatches(stack, filter);
                    }
                }
            } else {
                for (Item item : BuiltInRegistries.ITEM) {
                    if (item != Items.AIR) {
                        addIfMatches(new ItemStack(item), filter);
                    }
                }
            }
            scroll.snap(0.0F);
        }

        private void addIfMatches(ItemStack stack, String filter) {
            if (stack.isEmpty()) {
                return;
            }
            if (!filter.isEmpty()) {
                String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
                String id = String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                if (!name.contains(filter) && !id.contains(filter)) {
                    return;
                }
            }
            stacks.add(stack.copy());
        }

        private float maxScroll() {
            int rows = (stacks.size() + COLUMNS - 1) / COLUMNS;
            return Math.max(0, rows * CELL - height);
        }

        @Nullable
        private ItemStack stackAt(double mouseX, double mouseY) {
            if (!isMouseOver(mouseX, mouseY)) {
                return null;
            }
            int col = (int) ((mouseX - x) / CELL);
            int row = (int) ((mouseY - y + scroll.get()) / CELL);
            int index = row * COLUMNS + col;
            return col >= 0 && col < COLUMNS && index >= 0 && index < stacks.size() ? stacks.get(index) : null;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.roundedRect(g, x - 2, y - 2, width + 4, height + 4, Theme.RADIUS_SMALL, Theme.FIELD);
            if (stacks.isEmpty()) {
                UiRender.textCentered(g, font(), Lang.gui(inventoryMode ? "item_picker.inventory_empty" : "common.nothing_found"),
                        x + width / 2.0F, y + height / 2.0F - 4, Theme.FIELD_TEXT_MUTED);
                return;
            }
            float offset = scroll.get();
            ItemStack hoveredStack = stackAt(mouseX, mouseY);
            UiRender.pushScissor(g, x, y, width, height);
            int firstRow = (int) (offset / CELL);
            int lastRow = (int) ((offset + height) / CELL);
            for (int row = firstRow; row <= lastRow; row++) {
                for (int col = 0; col < COLUMNS; col++) {
                    int index = row * COLUMNS + col;
                    if (index >= stacks.size()) {
                        break;
                    }
                    ItemStack stack = stacks.get(index);
                    int cx = x + col * CELL;
                    int cy = (int) (y + row * CELL - offset);
                    if (stack == hoveredStack) {
                        UiRender.roundedRect(g, cx, cy, CELL, CELL, 2, Theme.accent(0x60));
                    }
                    g.renderItem(stack, cx + 1, cy + 1);
                    g.renderItemDecorations(font(), stack, cx + 1, cy + 1);
                }
            }
            UiRender.popScissor(g);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            ItemStack stack = stackAt(mouseX, mouseY);
            if (stack == null) {
                return isMouseOver(mouseX, mouseY);
            }
            playClick();
            ItemStack picked = stack.copy();
            if (!inventoryMode && Screen.hasShiftDown()) {
                picked.setCount(picked.getMaxStackSize());
            }
            onPick.accept(picked);
            close();
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
            scroll.setTarget(Mth.clamp(scroll.target() - (float) delta * CELL * 2, 0.0F, maxScroll()));
            return true;
        }

        @Override
        @Nullable
        public UiElement findTooltipTarget(double mouseX, double mouseY) {
            return stackAt(mouseX, mouseY) != null ? this : null;
        }

        @Override
        @Nullable
        public List<Component> getTooltip() {
            UiHost host = host();
            ItemStack stack = host != null ? stackAt(host.mouseX(), host.mouseY()) : null;
            return stack != null ? Screen.getTooltipFromItem(Minecraft.getInstance(), stack) : null;
        }
    }
}

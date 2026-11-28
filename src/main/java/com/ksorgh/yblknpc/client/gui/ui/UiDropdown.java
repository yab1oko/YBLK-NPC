package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Shows the current choice; clicking opens a popup list, with a search field when there are many options. */
public class UiDropdown<T> extends UiElement {
    private static final int SEARCH_THRESHOLD = 9;
    private static final int MAX_VISIBLE_ROWS = 10;

    private final Supplier<List<T>> options;
    private final Function<T, Component> label;
    private final Supplier<T> getter;
    private final Consumer<T> setter;
    private final AnimatedFloat openAnim = new AnimatedFloat(0.0F, 18.0F);
    @Nullable
    private Function<T, ItemStack> icon;
    @Nullable
    private Function<T, Component> secondary;
    @Nullable
    private UiPopup popup;
    private int popupWidth = -1;
    @Nullable
    private Component emptyLabel;

    public UiDropdown(Supplier<List<T>> options, Function<T, Component> label, Supplier<T> getter, Consumer<T> setter) {
        this.options = options;
        this.label = label;
        this.getter = getter;
        this.setter = setter;
    }

    public UiDropdown<T> icon(@Nullable Function<T, ItemStack> icon) {
        this.icon = icon;
        return this;
    }

    public UiDropdown<T> secondary(@Nullable Function<T, Component> secondary) {
        this.secondary = secondary;
        return this;
    }

    /** Text shown while nothing (null) is selected. */
    public UiDropdown<T> emptyLabel(@Nullable Component emptyLabel) {
        this.emptyLabel = emptyLabel;
        return this;
    }

    /** Width of the opened list; by default the width of the dropdown itself. */
    public UiDropdown<T> popupWidth(int popupWidth) {
        this.popupWidth = popupWidth;
        return this;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        openAnim.setTarget(popup != null ? 1.0F : 0.0F);
        float o = openAnim.get();
        float h = hoverAnim.get();
        Theme.drawField(g, x, y, width, height, h, o, false);
        Font font = font();
        T current = getter.get();
        int textX = x + 5;
        if (icon != null && current != null) {
            ItemStack stack = icon.apply(current);
            if (!stack.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(textX, y + (height - 12) / 2.0F, 0.0F);
                g.pose().scale(0.75F, 0.75F, 1.0F);
                g.renderItem(stack, 0, 0);
                g.pose().popPose();
                textX += 14;
            }
        }
        Component text = current != null ? label.apply(current) : emptyLabel != null ? emptyLabel : Component.literal("—");
        FormattedCharSequence seq = UiRender.ellipsize(font, text, right() - textX - 14);
        UiRender.fieldText(g, font, seq, textX, y + (height - 8) / 2.0F + 0.5F, enabled ? Theme.FIELD_TEXT : Theme.FIELD_TEXT_MUTED);
        drawChevron(g, right() - 9, y + height / 2.0F, o, enabled ? Theme.FIELD_TEXT_DIM : Theme.FIELD_TEXT_MUTED);
    }

    /** A small V that flips while the list is open. */
    private static void drawChevron(GuiGraphics g, float cx, float cy, float open, int color) {
        if (Theme.pixelPerfect()) {
            // Whole pixels: rows of 5, 3 and 1, pointing down (up while open).
            int x0 = Math.round(cx) - 2;
            int y0 = Math.round(cy) - 1;
            for (int i = 0; i < 3; i++) {
                int row = open > 0.5F ? 2 - i : i;
                UiRender.rect(g, x0 + i, y0 + row, 5 - i * 2, 1, color);
            }
            return;
        }
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0.0F);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180.0F * open));
        for (int i = 0; i < 3; i++) {
            UiRender.rect(g, -2.5F + i * 0.75F, -1.0F + i, 5.0F - i * 1.5F, 1.0F, color);
        }
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        playClick();
        open();
        return true;
    }

    private void open() {
        UiHost host = host();
        if (host == null) {
            return;
        }
        List<T> items = options.get();
        boolean searchable = items.size() >= SEARCH_THRESHOLD;
        int rowHeight = icon != null ? 18 : 14;
        int listHeight = Math.min(items.size(), MAX_VISIBLE_ROWS) * rowHeight;
        int w = popupWidth > 0 ? popupWidth : width;
        int h = listHeight + 8 + (searchable ? Theme.CONTROL_HEIGHT + 3 : 0);

        UiPopup created = new UiPopup();
        created.placeNear(this, w, h, host.screenWidth(), host.screenHeight());
        UiList<T> list;
        if (searchable) {
            UiSearchList<T> search = created.add(new UiSearchList<>(label));
            search.setBounds(created.getX() + 4, created.getY() + 4, w - 8, h - 8);
            list = search.list();
            search.search().requestFocus();
        } else {
            list = created.add(new UiList<>(label));
            list.setBounds(created.getX() + 4, created.getY() + 4, w - 8, h - 8);
        }
        list.rowHeight(rowHeight).icon(icon).secondary(secondary).selected(getter).setItems(items);
        list.onSelect(item -> {
            setter.accept(item);
            created.close();
        });
        list.revealSelected();
        created.onClosed(() -> popup = null);
        popup = created;
        host.openPopup(created);
    }
}

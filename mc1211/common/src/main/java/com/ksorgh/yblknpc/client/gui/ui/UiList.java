package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Virtualized list: only visible rows are drawn, so it handles registries with thousands of entries.
 * Rows show an optional item icon, a label and a dimmed secondary text; the filter matches both texts.
 */
public class UiList<T> extends UiElement {
    private static final long DOUBLE_CLICK_MS = 300L;

    private final Function<T, Component> label;
    private final List<T> all = new ArrayList<>();
    private final List<T> shown = new ArrayList<>();
    private final AnimatedFloat scroll = new AnimatedFloat(0.0F, 18.0F);
    private final AnimatedFloat selectionY = new AnimatedFloat(-1.0F, 20.0F);
    private int rowHeight = 14;
    @Nullable
    private Function<T, Component> secondary;
    @Nullable
    private Function<T, ItemStack> icon;
    @Nullable
    private Function<T, Integer> colorOf;
    @Nullable
    private Consumer<T> onSelect;
    @Nullable
    private Consumer<T> onActivate;
    @Nullable
    private Supplier<T> selected;
    @Nullable
    private Function<T, List<Component>> rowTooltip;
    private String filter = "";
    private long lastClick;
    @Nullable
    private T lastClicked;
    private boolean draggingBar;
    @Nullable
    private Component emptyText;

    public UiList(Function<T, Component> label) {
        this.label = label;
    }

    public UiList<T> rowHeight(int rowHeight) {
        this.rowHeight = rowHeight;
        return this;
    }

    public UiList<T> secondary(@Nullable Function<T, Component> secondary) {
        this.secondary = secondary;
        return this;
    }

    public UiList<T> icon(@Nullable Function<T, ItemStack> icon) {
        this.icon = icon;
        if (icon != null && rowHeight < 18) {
            rowHeight = 18;
        }
        return this;
    }

    /** Text color per row, e.g. a faction color. */
    public UiList<T> color(@Nullable Function<T, Integer> colorOf) {
        this.colorOf = colorOf;
        return this;
    }

    public UiList<T> onSelect(@Nullable Consumer<T> onSelect) {
        this.onSelect = onSelect;
        return this;
    }

    /** Double click or Enter. */
    public UiList<T> onActivate(@Nullable Consumer<T> onActivate) {
        this.onActivate = onActivate;
        return this;
    }

    public UiList<T> selected(@Nullable Supplier<T> selected) {
        this.selected = selected;
        return this;
    }

    public UiList<T> rowTooltip(@Nullable Function<T, List<Component>> rowTooltip) {
        this.rowTooltip = rowTooltip;
        return this;
    }

    public UiList<T> emptyText(@Nullable Component emptyText) {
        this.emptyText = emptyText;
        return this;
    }

    public UiList<T> setItems(List<? extends T> items) {
        all.clear();
        all.addAll(items);
        applyFilter();
        return this;
    }

    public List<T> items() {
        return all;
    }

    public void setFilter(String filter) {
        this.filter = filter.toLowerCase(Locale.ROOT).trim();
        applyFilter();
        scroll.snap(0.0F);
    }

    private void applyFilter() {
        shown.clear();
        for (T item : all) {
            if (filter.isEmpty() || matches(item)) {
                shown.add(item);
            }
        }
    }

    private boolean matches(T item) {
        if (label.apply(item).getString().toLowerCase(Locale.ROOT).contains(filter)) {
            return true;
        }
        return secondary != null && secondary.apply(item).getString().toLowerCase(Locale.ROOT).contains(filter);
    }

    private float maxScroll() {
        return Math.max(0, shown.size() * rowHeight - height);
    }

    /** Scrolls so that the selected row is visible. */
    public void revealSelected() {
        if (selected == null) {
            return;
        }
        int index = shown.indexOf(selected.get());
        if (index >= 0) {
            float target = Mth.clamp(index * rowHeight - (height - rowHeight) / 2.0F, 0.0F, maxScroll());
            scroll.snap(target);
        }
    }

    @Nullable
    private T rowAt(double mouseX, double mouseY) {
        if (!isMouseOver(mouseX, mouseY)) {
            return null;
        }
        int index = (int) Math.floor((mouseY - y + scroll.get()) / rowHeight);
        return index >= 0 && index < shown.size() ? shown.get(index) : null;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (scroll.target() > maxScroll()) {
            scroll.setTarget(maxScroll());
        }
        Font font = font();
        Theme.drawField(g, x, y, width, height, 0.0F, 0.0F, false);
        if (shown.isEmpty()) {
            if (emptyText != null) {
                // Wrapped to the list's width, centered as a block.
                List<FormattedCharSequence> lines = font.split(emptyText, Math.max(20, width - 12));
                float top = y + height / 2.0F - lines.size() * 5.0F;
                for (int i = 0; i < lines.size(); i++) {
                    FormattedCharSequence line = lines.get(i);
                    UiRender.fieldText(g, font, line, x + (width - font.width(line)) / 2.0F, top + i * 10, Theme.FIELD_TEXT_MUTED);
                }
            }
            return;
        }
        float offset = Theme.pixelPerfect() ? Math.round(scroll.get()) : scroll.get();
        T current = selected != null ? selected.get() : null;
        T hoveredRow = rowAt(mouseX, mouseY);
        boolean bar = maxScroll() > 0;
        int rowWidth = width - (bar ? 6 : 2);

        UiRender.pushScissor(g, x, y, width, height);
        int first = Math.max(0, (int) (offset / rowHeight));
        int last = Math.min(shown.size() - 1, (int) ((offset + height) / rowHeight));

        int selectedIndex = current != null ? shown.indexOf(current) : -1;
        if (selectedIndex >= 0) {
            float targetY = selectedIndex * rowHeight;
            if (selectionY.target() < 0) {
                selectionY.snap(targetY);
            }
            selectionY.setTarget(targetY);
            if (Theme.pixelPerfect()) {
                selectionY.snap(targetY);
            }
            float sy = y + selectionY.get() - offset;
            if (!Theme.current().drawSelection(g, x + 2, sy + 1, rowWidth - 2, rowHeight - 2)) {
                UiRender.roundedRect(g, x + 2, sy + 1, rowWidth - 2, rowHeight - 2, Theme.RADIUS_SMALL, Theme.accent(0x48));
                UiRender.roundedRect(g, x + 2, sy + 3, 2, rowHeight - 6, 1, Theme.accent());
            }
        } else {
            selectionY.snap(-1.0F);
        }

        for (int i = first; i <= last; i++) {
            T item = shown.get(i);
            float ry = y + i * rowHeight - offset;
            if (item == hoveredRow && !Objects.equals(item, current)) {
                UiRender.roundedRect(g, x + 2, ry + 1, rowWidth - 2, rowHeight - 2, Theme.RADIUS_SMALL, Theme.SURFACE);
            }
            int textX = x + 7;
            if (icon != null) {
                ItemStack stack = icon.apply(item);
                if (!stack.isEmpty()) {
                    g.renderItem(stack, textX - 1, (int) ry + (rowHeight - 16) / 2);
                }
                textX += 18;
            }
            int textColor = colorOf != null ? colorOf.apply(item) : Theme.FIELD_TEXT;
            int available = x + rowWidth - textX - 4;
            Component secondaryText = secondary != null ? secondary.apply(item) : null;
            int secondaryWidth = 0;
            if (secondaryText != null && !secondaryText.getString().isEmpty()) {
                secondaryWidth = Math.min(font.width(secondaryText), available / 2);
                FormattedCharSequence seq = UiRender.ellipsize(font, secondaryText, secondaryWidth);
                UiRender.fieldText(g, font, seq, x + rowWidth - 4 - font.width(seq), ry + (rowHeight - 8) / 2.0F, Theme.FIELD_TEXT_MUTED);
            }
            FormattedCharSequence main = UiRender.ellipsize(font, label.apply(item), available - secondaryWidth - 4);
            UiRender.fieldText(g, font, main, textX, ry + (rowHeight - 8) / 2.0F, textColor);
        }
        UiRender.popScissor(g);

        if (bar) {
            float max = maxScroll();
            float barHeight = Math.max(14.0F, height * (height / (float) (shown.size() * rowHeight)));
            float barY = y + (height - barHeight) * (offset / max);
            UiRender.roundedRect(g, right() - 4, barY + 1, 3, barHeight - 2, 1.5F, draggingBar ? Theme.accent() : Theme.SCROLLBAR);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!enabled || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (maxScroll() > 0 && mouseX >= right() - 6) {
            draggingBar = true;
            captureMouse();
            dragBar(mouseY);
            return true;
        }
        T item = rowAt(mouseX, mouseY);
        if (item == null || button != 0) {
            return true;
        }
        long now = Util.getMillis();
        boolean doubleClick = Objects.equals(item, lastClicked) && now - lastClick < DOUBLE_CLICK_MS;
        lastClick = now;
        lastClicked = item;
        playClick();
        if (onSelect != null) {
            onSelect.accept(item);
        }
        if (doubleClick && onActivate != null) {
            onActivate.accept(item);
        }
        return true;
    }

    private void dragBar(double mouseY) {
        float barHeight = Math.max(14.0F, height * (height / (float) (shown.size() * rowHeight)));
        float track = height - barHeight;
        if (track > 0) {
            float f = (float) Mth.clamp((mouseY - y - barHeight / 2.0) / track, 0.0, 1.0);
            scroll.snap(f * maxScroll());
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingBar) {
            dragBar(mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingBar = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxScroll() <= 0) {
            return false;
        }
        scroll.setTarget(Mth.clamp(scroll.target() - (float) delta * rowHeight * 2, 0.0F, maxScroll()));
        return true;
    }

    @Override
    @Nullable
    public UiElement findTooltipTarget(double mouseX, double mouseY) {
        if (rowTooltip != null && rowAt(mouseX, mouseY) != null) {
            return this;
        }
        return super.findTooltipTarget(mouseX, mouseY);
    }

    @Override
    @Nullable
    public List<Component> getTooltip() {
        UiHost host = host();
        if (rowTooltip != null && host != null) {
            T item = rowAt(host.mouseX(), host.mouseY() + scrollOffsetY());
            if (item != null) {
                return rowTooltip.apply(item);
            }
        }
        return super.getTooltip();
    }
}

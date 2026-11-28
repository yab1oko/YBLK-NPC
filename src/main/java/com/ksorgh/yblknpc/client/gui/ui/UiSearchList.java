package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.util.Lang;

import java.util.function.Function;

/** A search field above a {@link UiList}, filtering it as the user types. */
public class UiSearchList<T> extends UiContainer {
    private final UiTextField search;
    private final UiList<T> list;

    public UiSearchList(Function<T, Component> label) {
        search = add(new UiTextField(Lang.gui("common.search")));
        search.placeholder(Lang.gui("common.search"));
        list = add(new UiList<>(label));
        search.onChange(list::setFilter);
    }

    public UiList<T> list() {
        return list;
    }

    public UiTextField search() {
        return search;
    }

    @Override
    protected void layout() {
        search.setBounds(x, y, width, Theme.CONTROL_HEIGHT);
        list.setBounds(x, y + Theme.CONTROL_HEIGHT + 3, width, Math.max(0, height - Theme.CONTROL_HEIGHT - 3));
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return visible && mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }
}

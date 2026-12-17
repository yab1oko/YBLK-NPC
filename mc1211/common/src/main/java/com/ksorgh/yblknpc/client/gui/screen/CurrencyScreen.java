package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.economy.CurrencySync;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

/**
 * Admins choose the world's currency here: any item (optionally only with exactly its NBT, e.g. a renamed "gold
 * mark"), or the built-in coin, and whether money rewards come as items. The server checks the permission and saves
 * it to the server config.
 */
public class CurrencyScreen extends UiScreen {
    private ItemStack item;
    private boolean matchNbt;
    private boolean asItems;

    public CurrencyScreen(@Nullable Screen parent) {
        super(Lang.gui("currency.title"), parent);
        item = Currency.stack(1);
        matchNbt = Currency.nbt() != null;
        asItems = Currency.rewardsAsItems();
    }

    @Override
    protected void build() {
        int w = Math.min(300, width - 20);
        int h = Math.min(220, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        UiForm form = new UiForm(panel, "currency", px + Theme.PADDING, panel.contentTop() + 6, w - Theme.PADDING * 2);
        form.hint(form.label("hint"));
        form.item("item", () -> item, stack -> {
            item = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
            rebuild();
        });
        form.toggle("match_nbt", () -> matchNbt, value -> matchNbt = value).setEnabled(!item.isEmpty() && item.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
        form.toggle("as_items", () -> asItems, value -> asItems = value);
        Component name = item.isEmpty() ? Lang.gui("currency.coin") : item.getHoverName();
        form.row("preview", new UiLabel(Lang.gui("currency.preview_text", Component.literal("25 × ").append(name))), 12);

        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        int bw = (w - Theme.PADDING * 2 - 8) / 3;
        panel.add(new UiButton(Lang.gui("currency.use_coin"), () -> {
            item = ItemStack.EMPTY;
            matchNbt = false;
            rebuild();
        }).style(UiButton.Style.GHOST)).tooltip(Lang.gui("currency.use_coin"), Lang.gui("currency.use_coin.tooltip"))
                .setBounds(px + Theme.PADDING, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("common.cancel"), this::onClose).style(UiButton.Style.SECONDARY))
                .setBounds(px + Theme.PADDING + bw + 4, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("common.save"), this::save).style(UiButton.Style.PRIMARY))
                .setBounds(px + w - Theme.PADDING - bw, by, bw, Theme.CONTROL_HEIGHT);
    }

    private void save() {
        CompoundTag tag = new CompoundTag();
        NbtUtil.putItem(tag, "Item", item);
        tag.putBoolean("Coin", item.isEmpty());
        tag.putBoolean("MatchNbt", matchNbt);
        tag.putBoolean("AsItems", asItems);
        NbtTransfer.sendToServer(CurrencySync.CHANNEL_SET, tag);
        onClose();
    }
}

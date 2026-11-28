package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.role.RoleService;
import com.ksorgh.yblknpc.util.Lang;

/** A transporter's list of destinations and their prices. */
public class TransportScreen extends UiScreen {
    private final CompoundTag offer;

    public TransportScreen(CompoundTag offer) {
        super(Lang.gui(offer.getBoolean("Recruit") ? "role.recruiter.title" : "role.transporter.title", offer.getString("Name")), null);
        this.offer = offer;
    }

    @Override
    protected void build() {
        ListTag destinations = offer.getList("Destinations", Tag.TAG_COMPOUND);
        int w = Math.min(300, width - 20);
        int listHeight = Math.min(destinations.size() * (Theme.CONTROL_HEIGHT + 4) + 8, height - 110);
        int h = UiPanel.HEADER_HEIGHT + 22 + listHeight + Theme.CONTROL_HEIGHT + 22;
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;
        boolean recruiting = offer.getBoolean("Recruit");
        long money = recruiting ? offer.getLong("Balance") : ClientFactions.balance();
        panel.add(new UiLabel(Lang.gui("trade.money", Currency.format(money))).color(Theme.WARNING)).setBounds(px + 10, top, w - 20, 10);

        UiScrollPanel list = panel.add(new UiScrollPanel());
        list.setBounds(px + 6, top + 16, w - 12, listHeight);
        int y = top + 18;
        for (int i = 0; i < destinations.size(); i++) {
            CompoundTag destination = destinations.getCompound(i);
            int index = i;
            long price = destination.getLong("Price");
            String name = destination.getString("Name");
            Component label = Component.literal(name.isBlank() ? Lang.gui("role.transporter.unnamed").getString() : name)
                    .append(Component.literal("  "))
                    .append(price > 0 ? Lang.gui("role.price", Currency.format(price)) : Lang.gui("role.free"));
            list.add(new UiButton(label, () -> {
                CompoundTag tag = new CompoundTag();
                tag.putInt("Npc", offer.getInt("Npc"));
                tag.putInt("Index", index);
                tag.putString("Template", destination.getString("Id"));
                NbtTransfer.sendToServer(recruiting ? "recruit_buy" : RoleService.CHANNEL_TRAVEL, tag);
                onClose();
            })).setEnabled(money >= price && destination.getString("Lock").isEmpty()).tooltip(recruiting ? (destination.getString("Lock").isEmpty() ? label : Lang.gui("recruit." + destination.getString("Lock"))) : Component.literal(destination.getString("Dimension")))
                    .setBounds(px + 10, y, w - 26, Theme.CONTROL_HEIGHT);
            y += Theme.CONTROL_HEIGHT + 4;
        }
        panel.add(new UiButton(Lang.gui("common.cancel"), this::onClose).style(UiButton.Style.GHOST))
                .setBounds(px + 10, py + h - Theme.CONTROL_HEIGHT - 10, w - 20, Theme.CONTROL_HEIGHT);
    }
}

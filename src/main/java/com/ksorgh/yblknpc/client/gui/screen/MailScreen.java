package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiItemIcon;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiList;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.mail.MailManager;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** The player's mailbox: read letters, take their items, and write letters with up to four items. */
public class MailScreen extends UiScreen {
    private final List<MailManager.Letter> letters = new ArrayList<>();
    private long postage;
    private boolean writing;
    @Nullable
    private MailManager.Letter selected;
    private String to = "";
    private String subject = "";
    private String body = "";
    private final Set<Integer> attached = new LinkedHashSet<>();

    public MailScreen(CompoundTag box) {
        super(Lang.gui("mail.title"), null);
        update(box);
    }

    public void update(CompoundTag box) {
        long keep = selected != null ? selected.id : -1;
        letters.clear();
        ListTag list = box.getList("Letters", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            letters.add(MailManager.Letter.load(list.getCompound(i)));
        }
        postage = box.getLong("Postage");
        selected = letters.stream().filter(letter -> letter.id == keep).findFirst().orElse(null);
        if (minecraft != null) {
            rebuild();
        }
    }

    private static CompoundTag idTag(long id) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Id", id);
        return tag;
    }

    @Override
    protected void build() {
        int w = Math.min(460, width - 20);
        int h = Math.min(290, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;
        int tabWidth = 90;
        panel.add(new UiButton(Lang.gui("mail.inbox", letters.stream().filter(letter -> !letter.read).count()), () -> {
            writing = false;
            rebuild();
        }).style(UiButton.Style.SECONDARY).selected(() -> !writing)).setBounds(px + 8, top, tabWidth, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("mail.write"), () -> {
            writing = true;
            rebuild();
        }).style(UiButton.Style.SECONDARY).selected(() -> writing)).setBounds(px + 12 + tabWidth, top, tabWidth, Theme.CONTROL_HEIGHT);
        int bodyTop = top + Theme.CONTROL_HEIGHT + 6;
        if (writing) {
            buildWrite(panel, px, bodyTop, w, py + h - bodyTop - 8);
        } else {
            buildInbox(panel, px, bodyTop, w, py + h - bodyTop - 8);
        }
    }

    private void buildInbox(UiPanel panel, int px, int top, int w, int height) {
        int listWidth = Math.min(170, w / 3 + 10);
        UiList<MailManager.Letter> list = new UiList<MailManager.Letter>(letter -> Component.literal(
                (letter.read ? "" : "● ") + (letter.subject.isBlank() ? Lang.gui("mail.no_subject").getString() : letter.subject)))
                .secondary(letter -> Component.literal(letter.from + (letter.items.isEmpty() ? "" : "  ✉" + letter.items.size())))
                .color(letter -> letter.read ? Theme.TEXT_DIM : Theme.TEXT).rowHeight(24)
                .selected(() -> selected).onSelect(letter -> {
                    selected = letter;
                    if (!letter.read) {
                        letter.read = true;
                        NbtTransfer.sendToServer(MailManager.CHANNEL_READ, idTag(letter.id));
                    }
                    rebuild();
                }).emptyText(Lang.gui("mail.empty"));
        list.setItems(letters);
        panel.add(list).setBounds(px + 8, top, listWidth, height);
        if (selected == null) {
            return;
        }
        MailManager.Letter letter = selected;
        int dx = px + listWidth + 16;
        int dw = w - listWidth - 24;
        panel.add(new UiLabel(Component.literal(letter.subject.isBlank() ? Lang.gui("mail.no_subject").getString() : letter.subject))
                .color(Theme.WARNING)).setBounds(dx, top, dw, 10);
        panel.add(new UiLabel(Lang.gui("mail.from", letter.from, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(new Date(letter.sent)))).color(Theme.TEXT_MUTED)).setBounds(dx, top + 12, dw, 10);
        int buttonsY = top + height - Theme.CONTROL_HEIGHT;
        UiScrollPanel text = panel.add(new UiScrollPanel());
        text.setBounds(dx - 4, top + 26, dw + 4, buttonsY - top - 30 - (letter.items.isEmpty() ? 0 : 24));
        UiLabel bodyLabel = new UiLabel(Component.literal(letter.body.replace("\\n", "\n"))).color(Theme.TEXT).wrap();
        bodyLabel.setBounds(dx, top + 28, dw - 10, 10);
        bodyLabel.setBounds(dx, top + 28, dw - 10, bodyLabel.wrappedHeight());
        text.add(bodyLabel);
        if (!letter.items.isEmpty()) {
            int ix = dx;
            for (ItemStack stack : letter.items) {
                panel.add(new UiItemIcon(stack)).setBounds(ix, buttonsY - 24, 20, 20);
                ix += 22;
            }
        }
        int bw = (dw - 4) / 2;
        panel.add(new UiButton(Lang.gui("mail.take"), () -> NbtTransfer.sendToServer(MailManager.CHANNEL_CLAIM, idTag(letter.id)))
                .style(UiButton.Style.PRIMARY)).setEnabled(!letter.items.isEmpty()).setBounds(dx, buttonsY, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("mail.delete"), () -> {
            NbtTransfer.sendToServer(MailManager.CHANNEL_DELETE, idTag(letter.id));
            selected = null;
        }).style(UiButton.Style.DANGER)).setEnabled(letter.items.isEmpty()).tooltip(Lang.gui("mail.delete.tooltip"))
                .setBounds(dx + bw + 4, buttonsY, dw - bw - 4, Theme.CONTROL_HEIGHT);
    }

    private void buildWrite(UiPanel panel, int px, int top, int w, int height) {
        UiForm form = new UiForm(panel, "mail", px + 10, top, w - 20).labelRatio(0.22F);
        form.text("to", () -> to, value -> to = value.trim()).maxLength(16);
        form.text("subject", () -> subject, value -> subject = value).maxLength(64);
        form.text("body", () -> body, value -> body = value).maxLength(2048);
        form.hint(Lang.gui("mail.attach", attached.size(), MailManager.MAX_ITEMS));
        int gx = px + 10;
        int gy = form.y();
        List<ItemStack> items = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getInventory().items : List.of();
        for (int slot = 0; slot < items.size() && slot < 36; slot++) {
            int index = slot;
            int col = slot % 18;
            int row = slot / 18;
            panel.add(new AttachSlot(items.get(slot), () -> attached.contains(index), () -> {
                if (!attached.remove(index) && attached.size() < MailManager.MAX_ITEMS && !items.get(index).isEmpty()) {
                    attached.add(index);
                }
                rebuild();
            })).setBounds(gx + col * 22, gy + row * 22, 20, 20);
        }
        int by = top + height - Theme.CONTROL_HEIGHT;
        panel.add(new UiLabel(postage > 0 ? Lang.gui("mail.postage", Currency.format(postage), Currency.format(ClientFactions.balance())) : Lang.gui("mail.free"))
                .color(Theme.WARNING)).setBounds(px + 10, by - 14, w - 20, 10);
        panel.add(new UiButton(Lang.gui("mail.send"), () -> {
            ui.setFocused(null);
            if (to.isBlank()) {
                ui.toast(Lang.gui("mail.need_recipient"), Theme.DANGER);
                return;
            }
            CompoundTag tag = new CompoundTag();
            tag.putString("To", to);
            tag.putString("Subject", subject);
            tag.putString("Body", body);
            tag.putIntArray("Slots", attached.stream().mapToInt(Integer::intValue).toArray());
            NbtTransfer.sendToServer(MailManager.CHANNEL_SEND, tag);
            to = "";
            subject = "";
            body = "";
            attached.clear();
            writing = false;
        }).style(UiButton.Style.PRIMARY)).setEnabled(ClientFactions.balance() >= postage)
                .setBounds(px + w - 130, by, 120, Theme.CONTROL_HEIGHT);
    }

    /** An inventory slot that can be marked for sending. */
    private static final class AttachSlot extends UiItemIcon {
        private final BooleanSupplier marked;
        private final Runnable toggle;

        AttachSlot(ItemStack stack, BooleanSupplier marked, Runnable toggle) {
            super(stack);
            this.marked = marked;
            this.toggle = toggle;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            super.draw(g, mouseX, mouseY, partialTick);
            if (marked.getAsBoolean()) {
                UiRender.roundedBorder(g, x, y, width, height, Theme.RADIUS_SMALL, 1.5F, Theme.accent());
            } else if (isMouseOver(mouseX, mouseY)) {
                UiRender.roundedBorder(g, x, y, width, height, Theme.RADIUS_SMALL, 1.0F, Theme.SURFACE_BORDER);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (isMouseOver(mouseX, mouseY) && button == 0) {
                toggle.run();
                return true;
            }
            return false;
        }
    }
}

package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.ui.AnimatedFloat;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainerScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiHost;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.trade.NpcTradeMenu;
import com.ksorgh.yblknpc.trade.TradeService;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

/** Trading with an NPC: offers on the left, the chosen offer with its costs and buy buttons on the right. */
public class NpcTradeScreen extends UiContainerScreen<NpcTradeMenu> {
    private static final int LIST_WIDTH = 132;
    private static final int ROW = 22;

    private int selected = -1;

    public NpcTradeScreen(NpcTradeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = NpcTradeMenu.WIDTH;
        imageHeight = NpcTradeMenu.HEIGHT;
    }

    private List<TradeData.Offer> offers() {
        return menu.offers().offers;
    }

    private CompoundTag offerExtra(int index) {
        ListTag list = menu.offersTag().getList("Offers", Tag.TAG_COMPOUND);
        return index >= 0 && index < list.size() ? list.getCompound(index) : new CompoundTag();
    }

    @Override
    protected void build() {
        if (selected < 0 && !offers().isEmpty()) {
            selected = 0;
        }
        UiPanel panel = ui.root().add(new UiPanel());
        panel.setBounds(leftPos - 4, topPos - 6, imageWidth + 8, imageHeight + 10);
        panel.add(new UiLabel(title).color(Theme.TEXT)).setBounds(leftPos + 6, topPos + 1, imageWidth - 100, 12);
        panel.add(new UiLabel(this::moneyText).align(UiLabel.Align.RIGHT)).setBounds(leftPos + imageWidth - 120, topPos + 1, 114, 12);
        panel.add(new OfferList()).setBounds(leftPos + 6, topPos + 16, LIST_WIDTH, NpcTradeMenu.PLAYER_Y - 26);
        panel.add(new OfferDetails()).setBounds(leftPos + LIST_WIDTH + 12, topPos + 16, imageWidth - LIST_WIDTH - 18, 92);
        int by = topPos + 112;
        int bx = leftPos + LIST_WIDTH + 12;
        int bw = (imageWidth - LIST_WIDTH - 22) / 2;
        panel.add(new UiButton(Lang.gui("trade.buy"), () -> buy(false)).style(UiButton.Style.PRIMARY))
                .tooltip(Lang.gui("trade.buy.tooltip")).setBounds(bx, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("trade.buy_all"), () -> buy(true)))
                .tooltip(Lang.gui("trade.buy_all.tooltip")).setBounds(bx + bw + 4, by, bw, Theme.CONTROL_HEIGHT);
    }

    private Component moneyText() {
        return Lang.gui("trade.money", Currency.format(ClientFactions.balance())).withStyle(style -> style.withColor(0xF5DC7A));
    }

    private void buy(boolean all) {
        if (selected < 0 || selected >= offers().size() || minecraft == null || minecraft.gameMode == null) {
            return;
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, selected * 2 + (all ? 1 : 0));
    }

    private int have(ItemStack cost, boolean matchNbt) {
        return minecraft != null && minecraft.player != null ? TradeService.count(minecraft.player.getInventory(), cost, matchNbt) : 0;
    }

    private static void drawItem(GuiGraphics g, ItemStack stack, int x, int y) {
        if (!stack.isEmpty()) {
            g.renderItem(stack, x, y);
            g.renderItemDecorations(Minecraft.getInstance().font, stack, x, y);
        }
    }

    /** The scrolling list of offers. */
    private final class OfferList extends UiElement {
        private final AnimatedFloat scroll = new AnimatedFloat(0.0F, 18.0F);

        private int indexAt(double mouseX, double mouseY) {
            if (!isMouseOver(mouseX, mouseY)) {
                return -1;
            }
            int index = (int) ((mouseY - y + scroll.get()) / ROW);
            return index >= 0 && index < offers().size() ? index : -1;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Theme.drawField(g, x, y, width, height, 0.0F, 0.0F, false);
            List<TradeData.Offer> offers = offers();
            float max = Math.max(0, offers.size() * ROW - height);
            scroll.setTarget(Mth.clamp(scroll.target(), 0, max));
            float offset = Theme.pixelPerfect() ? Math.round(scroll.get()) : scroll.get();
            int hovered = indexAt(mouseX, mouseY);
            UiRender.pushScissor(g, x, y, width, height);
            for (int i = 0; i < offers.size(); i++) {
                float ry = y + i * ROW - offset;
                if (ry + ROW < y || ry > y + height) {
                    continue;
                }
                TradeData.Offer offer = offers.get(i);
                CompoundTag extra = offerExtra(i);
                boolean locked = extra.getBoolean("Locked");
                boolean soldOut = extra.getInt("Stock") == 0;
                if (i == selected) {
                    if (!Theme.current().drawSelection(g, x + 2, ry + 1, width - 4, ROW - 2)) {
                        UiRender.roundedRect(g, x + 2, ry + 1, width - 4, ROW - 2, Theme.RADIUS_SMALL, Theme.accent(0x50));
                    }
                } else if (i == hovered) {
                    UiRender.roundedRect(g, x + 2, ry + 1, width - 4, ROW - 2, Theme.RADIUS_SMALL, Theme.SURFACE);
                }
                int iy = (int) ry + 3;
                drawItem(g, offer.costA, x + 6, iy);
                drawItem(g, offer.costB, x + 26, iy);
                UiRender.fieldText(g, font, Component.literal("→"), x + 50, iy + 4, Theme.FIELD_TEXT_DIM);
                drawItem(g, offer.result, x + 62, iy);
                if (locked || soldOut) {
                    UiRender.rect(g, x + 2, ry + 1, width - 4, ROW - 2, 0x90000000);
                    UiRender.text(g, font, Lang.gui(locked ? "trade.locked_short" : "trade.sold_out_short"), x + 84, iy + 4,
                            locked ? Theme.WARNING : Theme.DANGER);
                } else if (offer.price > 0) {
                    UiRender.fieldText(g, font, Component.literal(String.valueOf(offer.price)), x + 84, iy + 4, 0xFFF5DC7A);
                }
            }
            UiRender.popScissor(g);
            if (offers.isEmpty()) {
                UiRender.textCentered(g, font, Lang.gui("trade.empty"), x + width / 2.0F, y + height / 2.0F - 4, Theme.FIELD_TEXT_MUTED);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int index = indexAt(mouseX, mouseY);
            if (index >= 0) {
                selected = index;
                playClickSound();
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
            scroll.setTarget(scroll.target() - (float) delta * ROW);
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
            UiHost host = host();
            if (host == null) {
                return null;
            }
            int index = indexAt(host.mouseX(), host.mouseY());
            if (index < 0) {
                return null;
            }
            TradeData.Offer offer = offers().get(index);
            int localX = host.mouseX() - x;
            ItemStack stack = localX < 24 ? offer.costA : localX < 46 ? offer.costB : localX >= 60 && localX < 82 ? offer.result : ItemStack.EMPTY;
            return stack.isEmpty() ? null : Screen.getTooltipFromItem(Minecraft.getInstance(), stack);
        }
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /** Costs, result, stock and requirements of the chosen offer. */
    private final class OfferDetails extends UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS_SMALL, Theme.SURFACE);
            if (selected < 0 || selected >= offers().size()) {
                UiRender.textCentered(g, font, Lang.gui("trade.choose"), x + width / 2.0F, y + height / 2.0F - 4, Theme.TEXT_MUTED);
                return;
            }
            TradeData.Offer offer = offers().get(selected);
            CompoundTag extra = offerExtra(selected);
            int line = y + 6;
            int cx = x + 8;
            for (ItemStack cost : List.of(offer.costA, offer.costB)) {
                if (cost.isEmpty()) {
                    continue;
                }
                drawItem(g, cost, cx, line);
                int owned = have(cost, offer.matchNbt);
                MutableComponent text = Lang.gui("trade.have", owned, cost.getCount());
                UiRender.text(g, font, text, cx + 20, line + 4, owned >= cost.getCount() ? Theme.SUCCESS : Theme.DANGER);
                line += 18;
            }
            if (offer.price > 0) {
                long money = ClientFactions.balance();
                UiRender.text(g, font, Lang.gui("trade.price", Currency.format(offer.price)), cx, line + 4, money >= offer.price ? 0xFFF5DC7A : Theme.DANGER);
                line += 14;
            }
            UiRender.text(g, font, Lang.gui("trade.you_get"), cx, line + 4, Theme.TEXT_DIM);
            int getWidth = font.width(Lang.gui("trade.you_get"));
            drawItem(g, offer.result, cx + getWidth + 6, line);
            UiRender.text(g, font, offer.result.getHoverName(), cx + getWidth + 26, line + 4, Theme.TEXT);
            line += 20;
            int stock = extra.getInt("Stock");
            Component stockText = stock < 0 ? Lang.gui("trade.stock_unlimited") : Lang.gui("trade.stock", stock);
            UiRender.text(g, font, stockText, cx, line, stock == 0 ? Theme.DANGER : Theme.TEXT_DIM);
            if (offer.requiredTier != null) {
                UiRender.text(g, font, Lang.gui("trade.requires", offer.requiredTier.displayName()), cx + 90, line,
                        extra.getBoolean("Locked") ? Theme.WARNING : Theme.TEXT_DIM);
            }
        }
    }
}

package com.ksorgh.yblknpc.client.gui.editor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiHost;
import com.ksorgh.yblknpc.client.gui.ui.UiItemSlot;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiPopup;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The list of trade offers as the Trading tab edits it: two costs, the result, stock, restocking and the offer's
 * settings (price, required reputation, NBT matching). Used by the Trading tab and by addons that edit offers
 * elsewhere (trade profiles). The form must use the base {@code editor.trading} for its labels.
 */
public final class TradeOffersEditor {
    private TradeOffersEditor() {
    }

    /**
     * Adds the offers section to the form.
     *
     * @param readOnly the offers are shown but cannot be changed (items keep their tooltips)
     */
    public static void build(UiHost host, UiContainer content, UiForm form, List<TradeData.Offer> offers, Runnable dirty, Runnable rebuild,
                             boolean readOnly) {
        int x = form.x();
        int width = form.width();
        form.section("offers");
        if (offers.isEmpty()) {
            form.hint(form.label("offers.empty"));
        } else {
            int fieldWidth = Math.max(36, (width - UiItemSlot.SIZE * 3 - 30 - Theme.CONTROL_HEIGHT * 2 - 16) / 2);
            int stockX = x + UiItemSlot.SIZE * 3 + 30;
            content.add(new UiLabel(form.label("offers.stock")).color(Theme.TEXT_MUTED)).setBounds(stockX, form.y(), fieldWidth, 10);
            content.add(new UiLabel(form.label("offers.restock")).color(Theme.TEXT_MUTED))
                    .setBounds(stockX + fieldWidth + 4, form.y(), fieldWidth, 10);
            form.gap(12);
            for (TradeData.Offer offer : List.copyOf(offers)) {
                int rowY = form.y();
                slot(content, form, x, rowY, () -> offer.costA, stack -> offer.costA = stack, dirty, "offers.cost_a", readOnly);
                slot(content, form, x + UiItemSlot.SIZE + 2, rowY, () -> offer.costB, stack -> offer.costB = stack, dirty, "offers.cost_b", readOnly);
                content.add(new UiLabel(Component.literal("→")).color(Theme.TEXT_DIM))
                        .setBounds(x + UiItemSlot.SIZE * 2 + 6, rowY, 12, UiItemSlot.SIZE);
                slot(content, form, x + UiItemSlot.SIZE * 2 + 20, rowY, () -> offer.result, stack -> offer.result = stack, dirty, "offers.result",
                        readOnly);
                int fieldY = rowY + 2;
                content.add(new UiNumberField(form.label("offers.stock"), 0, 100000, 1, true, () -> offer.maxUses, value -> {
                    offer.maxUses = (int) value;
                    dirty.run();
                })).tooltip(form.label("offers.stock"), form.tooltip("offers.stock")).setEnabled(!readOnly)
                        .setBounds(stockX, fieldY, fieldWidth, Theme.CONTROL_HEIGHT);
                content.add(new UiNumberField(form.label("offers.restock"), 0, 100000, 1, true, () -> offer.restockMinutes, value -> {
                    offer.restockMinutes = (int) value;
                    dirty.run();
                })).tooltip(form.label("offers.restock"), form.tooltip("offers.restock")).setEnabled(!readOnly)
                        .setBounds(stockX + fieldWidth + 4, fieldY, fieldWidth, Theme.CONTROL_HEIGHT);
                UiButton[] settings = new UiButton[1];
                settings[0] = new UiButton(Component.literal("⚙"), () -> SettingsPopup.open(host, settings[0], offer, dirty));
                settings[0].style(offer.price > 0 || offer.requiredTier != null || !offer.matchNbt ? UiButton.Style.PRIMARY : UiButton.Style.SECONDARY);
                content.add(settings[0]).tooltip(form.label("offers.settings"), form.tooltip("offers.settings")).setEnabled(!readOnly)
                        .setBounds(x + width - Theme.CONTROL_HEIGHT * 2 - 4, fieldY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
                if (!readOnly) {
                    content.add(new UiButton(Component.literal("✕"), () -> {
                        offers.remove(offer);
                        dirty.run();
                        rebuild.run();
                    }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove"))
                            .setBounds(x + width - Theme.CONTROL_HEIGHT, fieldY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
                }
                form.gap(UiItemSlot.SIZE + 4);
            }
        }
        if (!readOnly && offers.size() < TradeData.MAX_OFFERS) {
            form.full(new UiButton(form.label("offers.add"), () -> {
                offers.add(new TradeData.Offer());
                dirty.run();
                rebuild.run();
            }), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("offers.add"));
        }
    }

    private static void slot(UiContainer content, UiForm form, int x, int y, Supplier<ItemStack> getter, Consumer<ItemStack> setter,
                             Runnable dirty, String key, boolean readOnly) {
        UiItemSlot slot = new UiItemSlot(getter, stack -> {
            setter.accept(stack);
            dirty.run();
        });
        slot.emptyHint(form.label(key));
        slot.setEnabled(!readOnly);
        content.add(slot).setBounds(x, y, UiItemSlot.SIZE, UiItemSlot.SIZE);
    }

    static List<ReputationTier> tierOptions() {
        List<ReputationTier> tiers = new ArrayList<>();
        tiers.add(null);
        tiers.addAll(Arrays.asList(ReputationTier.values()));
        return tiers;
    }

    static Component tierName(@Nullable ReputationTier tier) {
        return tier == null ? Lang.gui("editor.trading.any_tier") : tier.displayName();
    }

    /** Price, required reputation and NBT matching of one offer. */
    private static final class SettingsPopup extends UiPopup {
        static void open(UiHost host, UiButton anchor, TradeData.Offer offer, Runnable dirty) {
            SettingsPopup popup = new SettingsPopup();
            popup.placeNear(anchor, 230, 76, host.screenWidth(), host.screenHeight());
            UiForm form = new UiForm(popup, "editor.trading.settings", popup.getX() + 8, popup.getY() + 6, 214).onChange(dirty);
            form.number("price", 0, 1_000_000, 1, () -> offer.price, value -> offer.price = (long) value);
            List<ReputationTier> tiers = tierOptions();
            form.dropdown("required_tier", () -> tiers, TradeOffersEditor::tierName, () -> offer.requiredTier, value -> offer.requiredTier = value)
                    .emptyLabel(tierName(null));
            form.toggle("match_nbt", () -> offer.matchNbt, value -> offer.matchNbt = value);
            host.openPopup(popup);
        }
    }
}

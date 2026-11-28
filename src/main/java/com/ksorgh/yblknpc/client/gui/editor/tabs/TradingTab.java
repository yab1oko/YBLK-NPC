package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.editor.EditorExtensions;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.editor.TradeOffersEditor;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The NPC's offers and who may trade; an addon can show the offers read-only while they come from elsewhere. */
public final class TradingTab extends EditorTab {
    public TradingTab() {
        super(NpcSections.TRADING, new ItemStack(Items.EMERALD));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        TradeData data = editor.session().get(NpcSections.TRADING);
        UiForm form = form(editor, content, x, y, width);
        Runnable dirty = () -> editor.markDirty(NpcSections.TRADING);

        TradeOffersEditor.build(editor.ui(), content, form, data.offers, dirty, editor::rebuildTab,
                EditorExtensions.locked(editor, NpcSections.TRADING));

        form.section("rules");
        List<ReputationTier> tiers = tierOptions();
        form.dropdown("min_tier", () -> tiers, TradingTab::tierName, () -> data.minTier, value -> data.minTier = value)
                .emptyLabel(tierName(null));
        form.integer("reputation_per_trade", -1000, 1000, () -> data.reputationPerTrade, value -> data.reputationPerTrade = value);
        form.hint(form.label("rules.hint"));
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
}

package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiHost;
import com.ksorgh.yblknpc.client.gui.ui.UiItemSlot;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiPopup;
import com.ksorgh.yblknpc.data.DropsData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class DropsTab extends EditorTab {
    public DropsTab() {
        super(NpcSections.DROPS, new ItemStack(Items.BONE));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        DropsData data = editor.session().get(NpcSections.DROPS);
        UiForm form = form(editor, content, x, y, width);
        Runnable dirty = () -> editor.markDirty(NpcSections.DROPS);

        form.section("entries");
        if (data.entries.isEmpty()) {
            form.hint(form.label("entries.empty"));
        } else {
            int col = (width - UiItemSlot.SIZE - Theme.CONTROL_HEIGHT * 2 - 20) / 3;
            int headerY = form.y();
            header(content, form.label("entries.chance"), x + UiItemSlot.SIZE + 6, headerY, col);
            header(content, form.label("entries.min"), x + UiItemSlot.SIZE + 10 + col, headerY, col);
            header(content, form.label("entries.max"), x + UiItemSlot.SIZE + 14 + col * 2, headerY, col);
            form.gap(12);
            for (DropsData.Entry entry : List.copyOf(data.entries)) {
                int rowY = form.y();
                UiItemSlot slot = new UiItemSlot(() -> entry.item, stack -> {
                    entry.item = stack;
                    dirty.run();
                });
                slot.emptyHint(form.label("entries.pick"));
                content.add(slot).setBounds(x, rowY, UiItemSlot.SIZE, UiItemSlot.SIZE);
                int fieldY = rowY + 2;
                int fx = x + UiItemSlot.SIZE + 6;
                content.add(new UiNumberField(form.label("entries.chance"), 0, 100, 1, false, () -> entry.chance * 100.0, value -> {
                    entry.chance = (float) (value / 100.0);
                    dirty.run();
                })).tooltip(form.label("entries.chance"), form.tooltip("entries.chance")).setBounds(fx, fieldY, col, Theme.CONTROL_HEIGHT);
                content.add(new UiNumberField(form.label("entries.min"), 0, 1024, 1, true, () -> entry.min, value -> {
                    entry.min = (int) value;
                    entry.max = Math.max(entry.max, entry.min);
                    dirty.run();
                })).tooltip(form.label("entries.min"), form.tooltip("entries.min")).setBounds(fx + col + 4, fieldY, col, Theme.CONTROL_HEIGHT);
                content.add(new UiNumberField(form.label("entries.max"), 0, 1024, 1, true, () -> entry.max, value -> {
                    entry.max = Math.max((int) value, entry.min);
                    dirty.run();
                })).tooltip(form.label("entries.max"), form.tooltip("entries.max")).setBounds(fx + col * 2 + 8, fieldY, col, Theme.CONTROL_HEIGHT);
                UiButton[] conditions = new UiButton[1];
                conditions[0] = new UiButton(Component.literal("⚙"), () -> ConditionsPopup.open(editor.ui(), conditions[0], entry, dirty));
                conditions[0].style(hasConditions(entry) ? UiButton.Style.PRIMARY : UiButton.Style.SECONDARY);
                content.add(conditions[0]).tooltip(form.label("entries.conditions"), form.tooltip("entries.conditions"))
                        .setBounds(x + width - Theme.CONTROL_HEIGHT * 2 - 4, fieldY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
                content.add(new UiButton(Component.literal("✕"), () -> {
                    data.entries.remove(entry);
                    dirty.run();
                    editor.rebuildTab();
                }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove"))
                        .setBounds(x + width - Theme.CONTROL_HEIGHT, fieldY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
                form.gap(UiItemSlot.SIZE + 4);
            }
        }
        if (data.entries.size() < DropsData.MAX_ENTRIES) {
            form.full(new UiButton(form.label("entries.add"), () -> {
                data.entries.add(new DropsData.Entry());
                dirty.run();
                editor.rebuildTab();
            }), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("entries.add"));
        }

        form.section("loot");
        List<String> tables = new ArrayList<>();
        tables.add("");
        ListTag known = editor.session().context().getList("LootTables", Tag.TAG_STRING);
        for (int i = 0; i < known.size(); i++) {
            tables.add(known.getString(i));
        }
        form.dropdown("loot_table", () -> tables, id -> id.isEmpty() ? Lang.gui("common.none") : Component.literal(id),
                () -> data.lootTable, value -> data.lootTable = value).popupWidth(Math.max(220, width));

        form.section("options");
        form.toggle("drop_equipment", () -> data.dropEquipment, value -> data.dropEquipment = value);
        form.toggle("drop_inventory", () -> data.dropInventory, value -> data.dropInventory = value);
        form.integer("experience", 0, 100000, () -> data.experience, value -> data.experience = value);
        form.toggle("give_to_killer", () -> data.giveToKiller, value -> data.giveToKiller = value);
        form.hint(form.label("corpse_moved.hint"));
    }

    private static void header(UiContainer content, Component text, int x, int y, int width) {
        content.add(new UiLabel(text).color(Theme.TEXT_MUTED)).setBounds(x, y, width, 10);
    }

    private static boolean hasConditions(DropsData.Entry entry) {
        return entry.playerKillOnly || entry.lootingBonus > 0 || entry.minLooting > 0 || entry.minTier != null || entry.maxTier != null;
    }

    /** Optional conditions of one drop entry. */
    private static final class ConditionsPopup extends UiPopup {
        static void open(UiHost host, UiButton anchor, DropsData.Entry entry, Runnable dirty) {
            ConditionsPopup popup = new ConditionsPopup();
            popup.placeNear(anchor, 230, 132, host.screenWidth(), host.screenHeight());
            UiForm form = new UiForm(popup, "editor.drops.conditions", popup.getX() + 8, popup.getY() + 6, 214).onChange(dirty);
            form.toggle("player_kill_only", () -> entry.playerKillOnly, value -> entry.playerKillOnly = value);
            form.integer("looting_bonus", 0, 64, () -> entry.lootingBonus, value -> entry.lootingBonus = value);
            form.integer("min_looting", 0, 10, () -> entry.minLooting, value -> entry.minLooting = value);
            List<ReputationTier> tiers = new ArrayList<>();
            tiers.add(null);
            tiers.addAll(Arrays.asList(ReputationTier.values()));
            form.dropdown("min_tier", () -> tiers, DropsTab::tierName, () -> entry.minTier, value -> entry.minTier = value)
                    .emptyLabel(tierName(null));
            form.dropdown("max_tier", () -> tiers, DropsTab::tierName, () -> entry.maxTier, value -> entry.maxTier = value)
                    .emptyLabel(tierName(null));
            host.openPopup(popup);
        }
    }

    private static Component tierName(@Nullable ReputationTier tier) {
        return tier == null ? Lang.gui("editor.drops.conditions.any_tier") : tier.displayName();
    }
}

package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.ItemPickerPopup;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.data.InventoryData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

public final class InventoryTab extends EditorTab {
    private static final List<Integer> SIZES = List.of(9, 18, 27, 36, 45, 54);

    public InventoryTab() {
        super(NpcSections.INVENTORY, new ItemStack(Items.CHEST));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        InventoryData data = editor.session().get(NpcSections.INVENTORY);
        UiForm form = form(editor, content, x, y, width);

        form.section("storage");
        form.full(new UiButton(form.label("open"), () -> {
            if (editor.session().isDirty()) {
                editor.ui().toast(Lang.gui("editor.inventory.save_first"), Theme.WARNING);
                return;
            }
            editor.sendAction("open_inventory", new CompoundTag());
        }).style(UiButton.Style.PRIMARY), Theme.CONTROL_HEIGHT + 2).tooltip(form.tooltip("open"));
        form.dropdown("size", () -> SIZES, size -> Lang.gui("editor.inventory.size.slots", size), () -> data.size,
                value -> data.size = value);
        form.toggle("unlimited_potions", () -> data.unlimitedPotions, value -> data.unlimitedPotions = value);
        form.toggle("infinite_ammo", () -> data.infiniteAmmo, value -> data.infiniteAmmo = value);

        form.section("use");
        form.toggle("eat_food", () -> data.eatFood, value -> data.eatFood = value);
        form.toggle("drink_potions", () -> data.drinkPotions, value -> data.drinkPotions = value);
        form.toggle("throw_potions", () -> data.throwPotions, value -> data.throwPotions = value);
        form.toggle("use_shield", () -> data.useShield, value -> data.useShield = value);
        form.toggle("use_totem", () -> data.useTotem, value -> data.useTotem = value);
        form.toggle("switch_weapons", () -> data.switchWeapons, value -> data.switchWeapons = value);
        form.slider("heal_threshold", 0.05, 0.95, 0.05, () -> data.healThreshold, value -> data.healThreshold = (float) value,
                value -> Component.literal(Math.round(value * 100) + "%"));

        form.section("pickup");
        form.toggle("pickup_items", () -> data.pickupItems, value -> data.pickupItems = value);
        form.choice("filter_mode", InventoryData.FilterMode.class, () -> data.filterMode, value -> data.filterMode = value);
        if (data.filters.isEmpty()) {
            form.hint(form.label(data.filterMode == InventoryData.FilterMode.WHITELIST ? "filters.empty_whitelist" : "filters.empty_blacklist"));
        }
        for (String filter : List.copyOf(data.filters)) {
            int rowY = form.y();
            content.add(new UiLabel(Component.literal(filter)).color(Theme.TEXT)).setBounds(x, rowY, width - Theme.CONTROL_HEIGHT - 4, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(Component.literal("✕"), () -> {
                data.filters.remove(filter);
                editor.markDirty(NpcSections.INVENTORY);
                editor.rebuildTab();
            }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove"))
                    .setBounds(x + width - Theme.CONTROL_HEIGHT, rowY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 2);
        }
        if (data.filters.size() < InventoryData.MAX_FILTERS) {
            UiRow add = new UiRow();
            UiButton[] addItem = new UiButton[1];
            addItem[0] = new UiButton(form.label("filters.add_item"), () -> ItemPickerPopup.open(editor.ui(), addItem[0], stack -> {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (id != null && !data.filters.contains(id.toString())) {
                    data.filters.add(id.toString());
                    editor.markDirty(NpcSections.INVENTORY);
                    editor.rebuildTab();
                }
            }));
            add.add(addItem[0]).tooltip(form.tooltip("filters.add_item"));
            add.add(new UiButton(form.label("filters.add_tag"), () -> UiDialog.prompt(editor.ui(), form.label("filters.add_tag"), "#minecraft:",
                    Lang.gui("common.add"), text -> {
                        String value = text.trim();
                        if (!value.isEmpty() && !data.filters.contains(value)) {
                            data.filters.add(value.startsWith("#") || value.contains(":") ? value : "#" + value);
                            editor.markDirty(NpcSections.INVENTORY);
                            editor.rebuildTab();
                        }
                    }))).tooltip(form.tooltip("filters.add_tag"));
            form.full(add, Theme.CONTROL_HEIGHT);
        }
        form.hint(form.label("pickup.hint"));
    }
}

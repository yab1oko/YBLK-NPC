package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.StatsData;
import com.ksorgh.yblknpc.entity.NameVisibility;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;

public final class StatsTab extends EditorTab {
    public StatsTab() {
        super(NpcSections.STATS, new ItemStack(Items.GOLDEN_APPLE));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        StatsData data = editor.session().get(NpcSections.STATS);
        UiForm form = form(editor, content, x, y, width);

        form.section("identity");
        UiTextField name = form.text("name", () -> data.name, value -> data.name = value);
        name.maxLength(64).placeholder(Component.translatable(StatsData.DEFAULT_NAME_KEY));
        form.choice("name_visibility", NameVisibility.class, () -> data.nameVisibility, value -> data.nameVisibility = value);
        form.toggle("invulnerable", () -> data.invulnerable, value -> data.invulnerable = value);
        form.toggle("immovable", () -> data.immovable, value -> data.immovable = value);

        form.section("attributes");
        double healthLimit = editor.session().context().contains("MaxHealthLimit") ? editor.session().context().getDouble("MaxHealthLimit")
                : com.ksorgh.yblknpc.entity.NpcHealth.limit();
        form.number("max_health", 1, healthLimit, 1, () -> data.maxHealth, value -> { data.maxHealth = value; data.refillHealth = true; });
        form.number("attack_damage", 0, 2048, 0.5, () -> data.attackDamage, value -> data.attackDamage = value);
        form.slider("movement_speed", 0, 1, 0.01, () -> data.movementSpeed, value -> data.movementSpeed = value,
                value -> Component.literal(UiNumberField.format(value)));
        form.number("armor", 0, 30, 1, () -> data.armor, value -> data.armor = value);
        form.number("armor_toughness", 0, 20, 1, () -> data.armorToughness, value -> data.armorToughness = value);
        form.slider("knockback_resistance", 0, 1, 0.05, () -> data.knockbackResistance,
                value -> data.knockbackResistance = value, value -> Component.literal(Math.round(value * 100) + "%"));
        form.number("follow_range", 1, 128, 1, () -> data.followRange, value -> data.followRange = value);
        form.number("attack_knockback", 0, 5, 0.5, () -> data.attackKnockback, value -> data.attackKnockback = value);
        form.number("regeneration", 0, 1024, 0.5, () -> data.regeneration, value -> data.regeneration = value);

        form.section("resistances");
        form.hint(form.label("resistances.hint"));
        List<String> types = damageTypeOptions();
        for (StatsData.Resistance resistance : List.copyOf(data.resistances)) {
            int rowY = form.y();
            int numberWidth = 48;
            int removeWidth = Theme.CONTROL_HEIGHT;
            UiDropdown<String> type = new UiDropdown<>(() -> types, Component::literal, () -> resistance.type, value -> {
                resistance.type = value;
                editor.markDirty(NpcSections.STATS);
            });
            type.popupWidth(Math.max(160, width - numberWidth - removeWidth - 8));
            content.add(type).tooltip(form.label("resistances.type"), form.tooltip("resistances.type"))
                    .setBounds(x, rowY, width - numberWidth - removeWidth - 8, Theme.CONTROL_HEIGHT);
            UiNumberField multiplier = new UiNumberField(form.label("resistances.multiplier"), 0, 100, 0.1, false,
                    () -> resistance.multiplier, value -> {
                resistance.multiplier = (float) value;
                editor.markDirty(NpcSections.STATS);
            });
            content.add(multiplier).tooltip(form.label("resistances.multiplier"), form.tooltip("resistances.multiplier"))
                    .setBounds(x + width - numberWidth - removeWidth - 4, rowY, numberWidth, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(Component.literal("✕"), () -> {
                data.resistances.remove(resistance);
                editor.markDirty(NpcSections.STATS);
                editor.rebuildTab();
            }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove"))
                    .setBounds(x + width - removeWidth, rowY, removeWidth, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 4);
        }
        if (data.resistances.size() < StatsData.MAX_RESISTANCES) {
            form.full(new UiButton(form.label("resistances.add"), () -> {
                data.resistances.add(new StatsData.Resistance("#minecraft:is_projectile", 0.5F));
                editor.markDirty(NpcSections.STATS);
                editor.rebuildTab();
            }), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("resistances.add"));
        }
        buildTools(editor, form);
    }

    private static void buildTools(NpcEditorScreen editor, UiForm form) {
        form.section("tools");
        UiRow tools = new UiRow();
        tools.add(new UiButton(form.label("tools.heal"), () -> editor.sendAction("heal", new CompoundTag())))
                .tooltip(form.label("tools.heal"), form.tooltip("tools.heal"));
        tools.add(new UiButton(form.label("tools.teleport"), () -> editor.sendAction("teleport_to", new CompoundTag())))
                .tooltip(form.label("tools.teleport"), form.tooltip("tools.teleport"));
        tools.add(new UiButton(form.label("tools.summon"), () -> editor.sendAction("summon", new CompoundTag())))
                .tooltip(form.label("tools.summon"), form.tooltip("tools.summon"));
        form.full(tools, Theme.CONTROL_HEIGHT);
    }

    /** Damage type tags first (they cover groups like fire or projectiles), then single damage types. */
    private static List<String> damageTypeOptions() {
        List<String> tags = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            Registry<DamageType> registry = minecraft.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
            registry.getTagNames().forEach(tag -> tags.add("#" + tag.location()));
            registry.keySet().forEach(id -> ids.add(id.toString()));
        }
        tags.sort(null);
        ids.sort(null);
        tags.addAll(ids);
        return tags;
    }
}

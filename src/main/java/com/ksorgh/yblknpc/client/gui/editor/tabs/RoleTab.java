package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.api.role.RoleType;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.editor.EditorExtensions;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiFileField;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.ResourceGiverData;
import com.ksorgh.yblknpc.data.RoleData;
import com.ksorgh.yblknpc.role.RoleTypes;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;
import java.util.Locale;

/** The NPC's job and its settings: the built-in roles, then roles of addons with the settings their addon shows. */
public final class RoleTab extends EditorTab {
    public RoleTab() {
        super(NpcSections.ROLE, new ItemStack(Items.NAME_TAG));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        RoleData data = editor.session().get(NpcSections.ROLE);
        UiForm form = form(editor, content, x, y, width);
        Runnable dirty = () -> editor.markDirty(NpcSections.ROLE);

        form.section("role");
        List<RoleType<?>> roles = RoleTypes.all();
        if (!roles.contains(data.type)) {
            // The role of an addon that is not installed stays listed, so the NPC is not changed by accident.
            roles.add(data.type);
        }
        form.dropdown("type", () -> roles, RoleType::displayName, () -> data.type, value -> {
            data.type = value;
            editor.rebuildTab();
        });
        form.hint(data.type.hint());

        RoleType<?> type = data.type;
        if (type == RoleTypes.NONE) {
            form.hint(form.label("none.trading_quests"));
        } else if (type == RoleTypes.BANK) {
            form.text("bank_id", () -> data.bankId, value -> data.bankId = value.trim()).maxLength(64);
            form.integer("bank_rows", 1, 6, () -> data.bankRows, value -> data.bankRows = value);
         } else if (type == RoleTypes.RECRUITER) {
            form.text("recruitTab", () -> data.recruitTab, value -> data.recruitTab = value.trim()).maxLength(32);
            form.text("recruitFaction", () -> data.recruitFaction, value -> data.recruitFaction = value.trim()).maxLength(64);
            form.number("hire_price", 0, 1000000000, 1, () -> data.hirePrice, value -> data.hirePrice = (long)value);
            form.integer("recruitOwnerLimit", 1, 1024, () -> data.recruitOwnerLimit, value -> data.recruitOwnerLimit = value);
            form.integer("recruitTotalLimit", 0, 1024, () -> data.recruitTotalLimit, value -> data.recruitTotalLimit = value);
            form.integer("recruitCooldown", 0, 72000, () -> data.recruitCooldown, value -> data.recruitCooldown = value);
            form.integer("recruitDaily", 0, 1024, () -> data.recruitDaily, value -> data.recruitDaily = value);
            form.integer("recruitReputation", -100000, 100000, () -> data.recruitReputation, value -> data.recruitReputation = value);
            } else if (type == RoleTypes.FOLLOWER) {
            form.item("hire_item", () -> data.hireItem, stack -> data.hireItem = stack);
            form.number("hire_price", 0, 1_000_000_000, 1, () -> data.hirePrice, value -> data.hirePrice = (long) value);
            form.integer("hire_minutes", 0, 525600, () -> data.hireMinutes, value -> data.hireMinutes = value);
            form.toggle("hire_teleport",()->data.hireTeleport,value->data.hireTeleport=value);
            form.number("formation_spacing",1,8,.25,()->data.formationSpacing,value->data.formationSpacing=value);
            form.hint(form.label("follower.combat_hint"));
            if (!data.hiredBy.isEmpty()) {
                form.hint(Lang.gui("editor.role.hired_by", data.hiredBy));
                form.full(new UiButton(form.label(data.release ? "release.pending" : "release"), () -> {
                    data.release = true;
                    dirty.run();
                    editor.rebuildTab();
                }).style(UiButton.Style.DANGER).setEnabled(!data.release), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("release"));
            }
        } else if (type == RoleTypes.TRANSPORTER) {
            destinations(editor, content, form, data, dirty);
        } else if (type == RoleTypes.GUARD) {
            guard(form, data);
        } else if (type == RoleTypes.HEALER) {
            form.slider("heal_radius", 1, 32, 1, () -> data.healRadius, value -> data.healRadius = (float) value,
                    value -> Component.literal((int) value + ""));
            form.number("heal_amount", 0.5, 100, 0.5, () -> data.healAmount, value -> data.healAmount = (float) value);
            form.integer("heal_interval", 1, 600, () -> data.healInterval, value -> data.healInterval = value);
            form.toggle("heal_players", () -> data.healPlayers, value -> data.healPlayers = value);
            form.toggle("heal_allies", () -> data.healAllies, value -> data.healAllies = value);
            form.toggle("cure_effects", () -> data.cureEffects, value -> data.cureEffects = value);
        } else if (type == RoleTypes.BARD) {
            form.row("song", new UiFileField(FileKind.SOUNDS, "", () -> data.song, value -> {
                data.song = value;
                dirty.run();
            }).emptyLabel(Lang.gui("files.none")));
            form.integer("song_length", 1, 3600, () -> data.songLength, value -> data.songLength = value);
            form.slider("bard_radius", 4, 96, 1, () -> data.bardRadius, value -> data.bardRadius = (float) value,
                    value -> Component.literal((int) value + ""));
            form.toggle("notes", () -> data.notes, value -> data.notes = value);
        } else if (type == RoleTypes.RESOURCE_GIVER) {
            giver(editor, content, form, data.giver, dirty);
        } else if (!type.isUnknown()) {
            form.gap(addonRole(editor, content, data, type, form.x(), form.y(), form.width(), dirty) - form.y());
        }
        if (data.type == RoleTypes.FOLLOWER) {
            form.section("guard");
            form.hint(form.label("guard.follower_hint"));
            guard(form, data);
        }
    }

    /** An addon role's own settings, in a form with the addon's translation keys; returns where the form ended. */
    private static int addonRole(NpcEditorScreen editor, UiContainer content, RoleData data, RoleType<?> type, int x, int y, int width,
                                 Runnable dirty) {
        UiForm addon = new UiForm(content, "editor." + NpcSections.ROLE, x, y, width)
                .keys("gui." + type.id().getNamespace() + "." + type.id().getPath() + ".")
                .onChange(dirty);
        if (!EditorExtensions.buildRole(editor, content, addon, data, type, dirty)) {
            addon.hint(Lang.gui("editor.role.addon.no_settings"));
        }
        return addon.y();
    }

    /** What a resource giver hands out, how often, how much it has, to whom and how. */
    private static void giver(NpcEditorScreen editor, UiContainer content, UiForm form, ResourceGiverData giver, Runnable dirty) {
        Runnable rebuild = editor::rebuildTab;
        form.section("giver.gives");
        form.choice("giver_mode", ResourceGiverData.Mode.class, () -> giver.mode, value -> {
            giver.mode = value;
            rebuild.run();
        });
        if (giver.entries.isEmpty()) {
            form.hint(form.label("giver.empty"));
        }
        for (int i = 0; i < giver.entries.size(); i++) {
            ResourceGiverData.Entry entry = giver.entries.get(i);
            int index = i;
            form.section(Lang.gui("editor.role.giver.entry", i + 1));
            form.choice("giver_kind", ResourceGiverData.Kind.class, () -> entry.kind, value -> {
                entry.kind = value;
                rebuild.run();
            });
            switch (entry.kind) {
                case ITEM -> form.item("giver_item", () -> entry.item, stack -> entry.item = stack);
                case XP, CURRENCY -> form.integer("giver_amount", 1, 1_000_000, () -> entry.amount, value -> entry.amount = value);
                case COMMAND -> {
                    form.text("giver_command", () -> entry.command, value -> entry.command = value).maxLength(512);
                    form.hint(form.label("giver_command.hint"));
                }
                case LOOT_TABLE -> {
                    form.text("giver_loot_table", () -> entry.lootTable, value -> entry.lootTable = value.trim()).maxLength(256)
                            .placeholder(Component.literal("minecraft:chests/village/village_weaponsmith"));
                    form.integer("giver_rolls", 1, 64, () -> entry.amount, value -> entry.amount = value);
                }
            }
            if (giver.mode == ResourceGiverData.Mode.PICK_ONE) {
                form.integer("giver_weight", 1, 10000, () -> entry.weight, value -> entry.weight = value);
            }
            form.full(new UiButton(form.label("giver.remove"), () -> {
                giver.entries.remove(index);
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.DANGER), Theme.CONTROL_HEIGHT);
        }
        if (giver.entries.size() < ResourceGiverData.MAX_ENTRIES) {
            form.full(new UiButton(form.label("giver.add"), () -> {
                giver.entries.add(new ResourceGiverData.Entry());
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.PRIMARY), Theme.CONTROL_HEIGHT).tooltip(form.label("giver.add"), form.tooltip("giver.add"));
        }

        form.section("giver.limits");
        form.choice("giver_clock", ResourceGiverData.Clock.class, () -> giver.clock, value -> giver.clock = value);
        form.toggle("giver_daily", () -> giver.dailyReset, value -> {
            giver.dailyReset = value;
            rebuild.run();
        });
        if (!giver.dailyReset) {
            form.integer("giver_player_cooldown", 0, 31_536_000, () -> giver.playerCooldown, value -> giver.playerCooldown = value);
            form.integer("giver_global_cooldown", 0, 31_536_000, () -> giver.globalCooldown, value -> giver.globalCooldown = value);
        }
        form.integer("giver_stock", 0, 1_000_000, () -> giver.stock, value -> {
            giver.stock = value;
            rebuild.run();
        });
        if (giver.stock > 0) {
            form.integer("giver_restock_amount", 0, 1_000_000, () -> giver.restockAmount, value -> giver.restockAmount = value);
            form.integer("giver_restock_interval", 1, 31_536_000, () -> giver.restockInterval, value -> giver.restockInterval = value);
        }

        form.section("giver.who");
        form.hint(form.label("giver.conditions"));
        ActionEditors.conditions(content, form, giver.conditions, dirty, rebuild);

        form.section("giver.how");
        form.choice("giver_delivery", ResourceGiverData.Delivery.class, () -> giver.delivery, value -> {
            giver.delivery = value;
            rebuild.run();
        });
        form.hint(form.label("giver_delivery." + giver.delivery.name().toLowerCase(Locale.ROOT) + ".hint"));
        if (giver.delivery == ResourceGiverData.Delivery.AUTO) {
            form.slider("giver_radius", 1, 64, 1, () -> giver.radius, value -> giver.radius = (int) value,
                    value -> Component.literal((int) value + ""));
        }
    }

    private static void guard(UiForm form, RoleData data) {
        form.slider("guard_radius", 2, 64, 1, () -> data.guardRadius, value -> data.guardRadius = (float) value,
                value -> Component.literal((int) value + ""));
        form.toggle("guard_monsters", () -> data.guardMonsters, value -> data.guardMonsters = value);
        form.toggle("guard_players", () -> data.guardPlayers, value -> data.guardPlayers = value);
        form.hint(form.label("guard.combat_hint"));
    }

    private static void destinations(NpcEditorScreen editor, UiContainer content, UiForm form, RoleData data, Runnable dirty) {
        if (data.destinations.isEmpty()) {
            form.hint(form.label("destinations.empty"));
        }
        for (int i = 0; i < data.destinations.size(); i++) {
            RoleData.Destination destination = data.destinations.get(i);
            int index = i;
            form.section(Lang.gui("editor.role.destination", i + 1));
            form.text("destination_name", () -> destination.name, value -> destination.name = value).maxLength(64);
            form.number("x", -3.0E7, 3.0E7, 1, () -> destination.x, value -> destination.x = value);
            form.number("y", -2048, 2048, 1, () -> destination.y, value -> destination.y = value);
            form.number("z", -3.0E7, 3.0E7, 1, () -> destination.z, value -> destination.z = value);
            form.dropdown("dimension", ActionEditors::dimensionIds, Component::literal, () -> destination.dimension,
                    value -> destination.dimension = value);
            form.number("price", 0, 1_000_000_000, 1, () -> destination.price, value -> destination.price = (long) value);
            int half = (form.width() - 4) / 2;
            int rowY = form.y();
            content.add(new UiButton(form.label("here"), () -> {
                LocalPlayer player = Minecraft.getInstance().player;
                if (player != null) {
                    destination.x = Math.floor(player.getX()) + 0.5;
                    destination.y = Math.floor(player.getY());
                    destination.z = Math.floor(player.getZ()) + 0.5;
                    destination.yaw = player.getYRot();
                    destination.dimension = player.level().dimension().location().toString();
                    dirty.run();
                    editor.rebuildTab();
                }
            }).style(UiButton.Style.GHOST)).tooltip(form.tooltip("here")).setBounds(form.x(), rowY, half, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(form.label("destination_remove"), () -> {
                data.destinations.remove(index);
                dirty.run();
                editor.rebuildTab();
            }).style(UiButton.Style.DANGER)).setBounds(form.x() + half + 4, rowY, form.width() - half - 4, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 4);
        }
        if (data.destinations.size() < RoleData.MAX_DESTINATIONS) {
            form.full(new UiButton(form.label("destination_add"), () -> {
                data.destinations.add(new RoleData.Destination());
                dirty.run();
                editor.rebuildTab();
            }), Theme.CONTROL_HEIGHT);
        }
    }

}

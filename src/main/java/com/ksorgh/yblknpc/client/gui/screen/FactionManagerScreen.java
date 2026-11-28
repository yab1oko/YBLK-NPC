package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiList;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiSearchList;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.FactionEvents;
import com.ksorgh.yblknpc.faction.MobFactions;
import com.ksorgh.yblknpc.faction.Relation;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.faction.ReputationRules;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Creates, edits and deletes factions and their relations, and (in the "mobs" mode) sets the factions of ordinary
 * mobs; changes are applied on the server and shared.
 */
public class FactionManagerScreen extends UiScreen {
    private static final int[] NEW_COLORS = {0x4C8DFF, 0xF0883E, 0x6E56CF, 0x2EC4B6, 0xC961DE, 0xD29922};

    private enum Mode { FACTIONS, MOBS, DEFAULTS }

    // Remembered while the game runs, so the screen opens the way it was left.
    private static Mode mode = Mode.FACTIONS;
    @Nullable
    private String selected;
    @Nullable
    private EntityType<?> selectedMob;
    /** The mob faction settings being edited; null until the mobs mode is first shown. */
    @Nullable
    private CompoundTag mobsEdited;
    private CompoundTag edited = new CompoundTag();
    private CompoundTag defaultsEdited;
    private ReputationTier editingTier = ReputationTier.FRIENDLY;
    private UiScrollPanel ruleScroll;
    private boolean dirty;

    private void rebuildRules() {
        float offset = ruleScroll == null ? 0 : (float)ruleScroll.childScrollY();
        rebuild();
        if (ruleScroll != null) ruleScroll.scrollTo(offset, false);
    }

    public static void openReputation(Screen parent, String faction) {
        mode = Mode.FACTIONS;
        FactionManagerScreen screen = new FactionManagerScreen(parent);
        screen.select(faction);
        net.minecraft.client.Minecraft.getInstance().setScreen(screen);
    }

    private int seenVersion;

    public FactionManagerScreen(@Nullable Screen parent) {
        super(Lang.gui("factions.title"), parent);
        seenVersion = ClientFactions.version();
        List<Faction> all = ClientFactions.all();
        if (!all.isEmpty()) {
            select(all.get(0).id());
        }
    }
    public static void openSettings(Screen parent,boolean entities){mode=entities?Mode.MOBS:Mode.FACTIONS;net.minecraft.client.Minecraft.getInstance().setScreen(new FactionManagerScreen(parent));}

    private void select(String id) {
        Faction faction = ClientFactions.get(id);
        if (faction == null) {
            return;
        }
        selected = id;
        edited = faction.save();
        dirty = false;
    }

    private static Component colored(Faction faction) {
        return faction.displayName().copy().withStyle(style -> style.withColor(Theme.readable(0xFF000000 | faction.color) & 0xFFFFFF));
    }

    @Override
    protected void build() {
        int w = Math.min(width - 16, 540);
        int h = Math.min(height - 16, 330);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 6;
        int footer = Theme.CONTROL_HEIGHT + 12;
        int listWidth = Math.min(170, w / 3);
        int modeWidth = Math.min(294, w - 96);
        UiRow modes = UiRow.segmented(List.of(Mode.values()), value -> Lang.gui("factions.mode." + value.name().toLowerCase(Locale.ROOT)),
                () -> mode, value -> {
                    if (value != mode) {
                        if (dirty) {
                            save();
                        }
                        mode = value;
                        rebuild();
                    }
                });
        modes.tooltip(Lang.gui("factions.mode"), Lang.gui("factions.mode.tooltip"));
        panel.add(modes).setBounds(px + w - 8 - modeWidth, py + (panel.contentTop() - py - Theme.CONTROL_HEIGHT) / 2, modeWidth, Theme.CONTROL_HEIGHT);
        if (mode == Mode.DEFAULTS) {
            if (defaultsEdited == null) defaultsEdited = ClientFactions.rules().save();
            ruleScroll = panel.add(new UiScrollPanel());
            ruleScroll.setBounds(px + 8, top - 4, w - 16, h - (top - py) - footer);
            var form = new UiForm(ruleScroll, "factions", px + 14, top, w - 36).onChange(() -> dirty = true);
            rulesForm(form, defaultsEdited, true);
            int bottom = py + h - Theme.CONTROL_HEIGHT - 8;
            panel.add(new UiButton(Lang.gui("common.done"), this::onClose).style(UiButton.Style.PRIMARY))
                    .setBounds(px + w - 108, bottom, 100, Theme.CONTROL_HEIGHT);
            panel.add(new UiButton(Lang.gui("factions.save"), this::save)).setBounds(px + w - 212, bottom, 100, Theme.CONTROL_HEIGHT);
            return;
        }
        if (mode == Mode.MOBS) {
            buildMobs(panel, px, py, w, h, top, footer, listWidth);
            return;
        }

        UiList<Faction> list = panel.add(new UiList<>(FactionManagerScreen::colored));
        list.secondary(faction -> Component.literal(faction.id())).selected(() -> selected != null ? ClientFactions.get(selected) : null)
                .onSelect(faction -> {
                    if (dirty) {
                        save();
                    }
                    select(faction.id());
                    rebuild();
                })
                .setItems(ClientFactions.all());
        list.setBounds(px + 8, top, listWidth, h - (top - py) - footer - Theme.CONTROL_HEIGHT - 12);
        panel.add(new UiButton(Lang.gui("factions.new"), this::createFaction))
                .tooltip(Lang.gui("factions.new.tooltip"))
                .setBounds(px + 8, list.bottom() + 4, listWidth, Theme.CONTROL_HEIGHT);

        Faction faction = selected != null ? ClientFactions.get(selected) : null;
        int formX = px + listWidth + 18;
        UiScrollPanel scroll = panel.add(new UiScrollPanel());
        scroll.setBounds(formX - 4, top - 4, px + w - formX, h - (top - py) - footer);
        ruleScroll = scroll;
        if (faction != null) {
            buildForm(scroll, faction, formX, top, px + w - formX - 14);
        }

        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        int bw = 100;
        panel.add(new UiButton(Lang.gui("common.done"), this::onClose).style(UiButton.Style.PRIMARY))
                .setBounds(px + w - 8 - bw, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("factions.save"), this::save)).setEnabled(faction != null)
                .tooltip(Lang.gui("factions.save.tooltip"))
                .setBounds(px + w - 12 - bw * 2, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("factions.delete"), this::deleteFaction).style(UiButton.Style.DANGER))
                .setEnabled(faction != null && !faction.builtin)
                .tooltip(Lang.gui(faction != null && faction.builtin ? "factions.delete.builtin" : "factions.delete.tooltip"))
                .setBounds(px + 8, by, bw, Theme.CONTROL_HEIGHT);
    }

    private void buildForm(UiScrollPanel scroll, Faction faction, int x, int y, int width) {
        UiForm form = new UiForm(scroll, "factions", x, y, width).onChange(() -> dirty = true);
        form.section("settings");
        form.row("id", new UiLabel(Component.literal(faction.id())).color(Theme.TEXT_DIM), 16);
        UiTextField name = form.text("name", () -> edited.getString("Name"), value -> edited.putString("Name", value));
        name.maxLength(48);
        form.color("color", () -> edited.getInt("Color"), value -> edited.putInt("Color", value));
        form.integer("default_reputation", Reputation.MIN, Reputation.MAX, () -> edited.getInt("DefaultReputation"),
                value -> edited.putInt("DefaultReputation", value));
        rulesForm(form, edited, false);
        List<String> hostility = new ArrayList<>();
        hostility.add("never");
        for (ReputationTier tier : ReputationTier.values()) {
            hostility.add(tier.id());
        }
        form.dropdown("hostile_tier", () -> hostility, id -> id.equals("never") ? Lang.gui("factions.hostile_tier.never")
                        : ReputationTier.byName(id, ReputationTier.HATED).displayName(),
                () -> edited.getString("HostileTier"), value -> edited.putString("HostileTier", value));

        form.dropdown("peaceful_tier", () -> hostility, id -> id.equals("never") ? Lang.gui("factions.hostile_tier.never")
                : ReputationTier.byName(id, ReputationTier.FRIENDLY).displayName(),
                () -> edited.getString("PeacefulTier"), value -> edited.putString("PeacefulTier", value));
        bonusesForm(form);

        form.section("relations");
        CompoundTag relations = edited.getCompound("Relations");
        edited.put("Relations", relations);
        boolean any = false;
        for (Faction other : ClientFactions.all()) {
            if (other.id().equals(faction.id())) {
                continue;
            }
            any = true;
            UiLabel label = new UiLabel(colored(other));
            label.setBounds(x, form.y(), width * 2 / 5, Theme.ROW_HEIGHT);
            scroll.add(label);
            UiRow choice = UiRow.segmented(List.of(Relation.values()), Relation::displayName,
                    () -> Relation.byName(relations.getString(other.id())), relation -> {
                        if (relation == Relation.NEUTRAL) {
                            relations.remove(other.id());
                        } else {
                            relations.putString(other.id(), relation.getSerializedName());
                        }
                        dirty = true;
                    });
            choice.tooltip(form.label("relation"), form.tooltip("relation"));
            choice.setBounds(x + width * 2 / 5, form.y() + 2, width - width * 2 / 5, Theme.CONTROL_HEIGHT);
            scroll.add(choice);
            form.gap(Theme.ROW_HEIGHT);
        }
        if (!any) {
            form.hint(form.label("relations.none"));
        }
    }

    private void rulesForm(UiForm form, CompoundTag rules, boolean global) {
        form.section("kill_table");
        if (!global) {
            form.toggle("override_kills", () -> rules.contains("KillTable"), on -> {
                if (on) rules.put("KillTable", ClientFactions.rules().kills.save());
                else {
                    rules.remove("KillTable");
                    rules.putInt("EntityKillReputation", 0);
                    rules.putBoolean("EntityKillAffectRelated", false);
                }
                rebuildRules();
            });
        }
        boolean custom = global || rules.contains("KillTable");
        CompoundTag table = custom ? rules.getCompound("KillTable") : ClientFactions.rules().kills.save();
        for (String key : List.of("Own", "Allies", "Enemies")) {
            form.integer("kill_" + key.toLowerCase(Locale.ROOT), Reputation.MIN, Reputation.MAX,
                    () -> table.getInt(key), value -> table.putInt(key, value)).setEnabled(custom);
        }

        form.section("tier_limits");
        int[] inherited = global ? ReputationTier.thresholds() : ClientFactions.rules().thresholds();
        form.toggle("override_limits", () -> rules.contains("Thresholds"), on -> {
            if (on) rules.putIntArray("Thresholds", inherited.clone());
            else rules.remove("Thresholds");
            rebuildRules();
        });
        int[] limits = rules.contains("Thresholds") ? rules.getIntArray("Thresholds") : inherited;
        String[] keys = {"hated_max", "unfriendly_max", "friendly_min", "honored_min"};
        for (int i = 0; i < keys.length; i++) {
            final int index = i;
            form.integer(keys[i], Reputation.MIN, Reputation.MAX, () -> limits[index], value -> {
                int min = index == 0 ? Reputation.MIN : limits[index - 1] + (index == 2 ? 2 : 1);
                int max = index == 3 ? Reputation.MAX : limits[index + 1] - (index == 1 ? 2 : 1);
                limits[index] = net.minecraft.util.Mth.clamp(value, min, max);
                rules.putIntArray("Thresholds", limits);
            }).setEnabled(rules.contains("Thresholds"));
        }
    }

    private void bonusesForm(UiForm form) {
        form.section("bonuses");
        form.dropdown("bonus_tier", () -> List.of(ReputationTier.values()), ReputationTier::displayName, () -> editingTier, value -> {
            editingTier = value;
            rebuildRules();
        });
        var all = edited.getCompound("TierBonuses");
        edited.put("TierBonuses", all);
        if (!all.contains(editingTier.id())) all.put(editingTier.id(), new ReputationRules.Bonus().save());
        var bonus = all.getCompound(editingTier.id());
        form.toggle("pricing", () -> bonus.getBoolean("Pricing"), value -> bonus.putBoolean("Pricing", value));
        form.integer("discount", -100, 99, () -> bonus.getInt("Discount"), value -> bonus.putInt("Discount", value));
        form.toggle("deny_trade", () -> bonus.getBoolean("DenyTrade"), value -> bonus.putBoolean("DenyTrade", value));
        form.toggle("guard", () -> bonus.getBoolean("Guard"), value -> bonus.putBoolean("Guard", value));
        form.integer("guard_radius", 1, 64, () -> bonus.getInt("GuardRadius"), value -> bonus.putInt("GuardRadius", value));
        form.toggle("effect", () -> bonus.getBoolean("Effect"), value -> bonus.putBoolean("Effect", value));
        form.dropdown("effect_id", () -> ForgeRegistries.MOB_EFFECTS.getKeys().stream()
                        .filter(id -> !ForgeRegistries.MOB_EFFECTS.getValue(id).isInstantenous())
                        .map(ResourceLocation::toString).sorted().toList(), Component::literal,
                () -> bonus.getString("EffectId"), value -> bonus.putString("EffectId", value)).popupWidth(210);
        form.integer("amplifier", 0, 255, () -> bonus.getInt("Amplifier"), value -> bonus.putInt("Amplifier", value));
    }

    // ---- mobs --------------------------------------------------------------------------------------------------

    /** Every living entity type except players and NPCs, by name. */
    private static List<EntityType<?>> mobTypes() {
        List<EntityType<?>> types = new ArrayList<>();
        for (EntityType<?> type : ForgeRegistries.ENTITY_TYPES.getValues()) {
            if (type != EntityType.PLAYER && type != ModEntities.NPC.get()) {
                types.add(type);
            }
        }
        types.sort(Comparator.comparing(type -> type.getDescription().getString(), String.CASE_INSENSITIVE_ORDER));
        return types;
    }

    private Component factionName(String id) {
        Faction faction = ClientFactions.get(id);
        return faction != null ? colored(faction) : Component.literal(id);
    }

    /** Mobs mode: a searchable list of creatures with their factions, tag rules and the defaults. */
    private void buildMobs(UiPanel panel, int px, int py, int w, int h, int top, int footer, int listWidth) {
        if (mobsEdited == null) {
            mobsEdited = ClientFactions.mobs().save();
        }
        MobFactions mobs = new MobFactions();
        mobs.load(mobsEdited);
        List<String> factionIds = new ArrayList<>();
        ClientFactions.all().forEach(faction -> factionIds.add(faction.id()));
        Runnable changed = () -> {
            mobs.clearCache();
            mobsEdited = mobs.save();
            dirty = true;
        };

        UiSearchList<EntityType<?>> search = panel.add(new UiSearchList<>(EntityType::getDescription));
        search.list().secondary(type -> {
            String id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(type));
            Component faction = factionName(mobs.factionOf(type));
            return Component.literal(id+" · ").append(mobs.types.containsKey(id)?faction
                    : Lang.gui(mobs.isMapped(type) ? "factions.mobs.by_tag" : "factions.mobs.by_default", faction));
        }).color(type -> {
            Faction faction = ClientFactions.get(mobs.factionOf(type));
            return faction != null ? Theme.readable(0xFF000000 | faction.color) : Theme.TEXT;
        }).icon(type->{var egg=net.minecraft.world.item.SpawnEggItem.byId(type);return new net.minecraft.world.item.ItemStack(egg==null?net.minecraft.world.item.Items.NAME_TAG:egg);}).rowHeight(24).selected(() -> selectedMob).onSelect(type -> {
            selectedMob = type;
            rebuild();
        }).setItems(mobTypes());
        search.setBounds(px + 8, top, listWidth, h - (top - py) - footer - 4);

        int formX = px + listWidth + 18;
        UiScrollPanel scroll = panel.add(new UiScrollPanel());
        scroll.setBounds(formX - 4, top - 4, px + w - formX, h - (top - py) - footer);
        int width = px + w - formX - 14;
        UiForm form = new UiForm(scroll, "factions.mobs", formX, top, width);

        form.section("selected");
        if (selectedMob != null) {
            EntityType<?> type = selectedMob;
            String typeId = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(type));
            form.row("mob", new UiLabel(type.getDescription().copy().append(Component.literal("  " + typeId))), 16);
            List<String> choices = new ArrayList<>();
            choices.add("");
            choices.addAll(factionIds);
            form.dropdown("faction", () -> choices, id -> id.isEmpty() ? Lang.gui("factions.mobs.inherit") : factionName(id),
                    () -> mobs.types.getOrDefault(typeId, ""), value -> {
                        if (value.isEmpty()) {
                            mobs.types.remove(typeId);
                        } else if (mobs.types.size() < MobFactions.MAX_ENTRIES) {
                            mobs.types.put(typeId, value);
                        }
                        changed.run();
                        rebuild();
                    }).popupWidth(180);
        } else {
            form.hint(form.label("select_hint"));
        }

        form.section("tags");
        for (String tagId : List.copyOf(mobs.tags.keySet())) {
            UiRow row = new UiRow().fixedLast(56);
            row.add(new UiDropdown<>(() -> factionIds, this::factionName, () -> mobs.tags.get(tagId), value -> {
                mobs.tags.put(tagId, value);
                changed.run();
            })).tooltip(form.label("tag_faction"), form.tooltip("tag_faction"));
            row.add(new UiButton(form.label("tag_remove"), () -> {
                mobs.tags.remove(tagId);
                changed.run();
                rebuild();
            }).style(UiButton.Style.GHOST)).tooltip(form.label("tag_remove"), form.tooltip("tag_remove"));
            form.row(Component.literal("#" + tagId), form.tooltip("tag_faction"), row, Theme.ROW_HEIGHT);
        }
        UiTextField newTag = new UiTextField(form.label("new_tag"));
        newTag.placeholder(Component.literal("#minecraft:raiders")).maxLength(128);
        UiRow add = new UiRow();
        add.add(newTag);
        add.add(new UiButton(form.label("add_tag"), () -> {
            String id = newTag.getValue().trim().replaceFirst("^#", "");
            ResourceLocation tagId = id.isEmpty() ? null : ResourceLocation.tryParse(id);
            if (tagId == null || mobs.tags.size() >= MobFactions.MAX_ENTRIES) {
                ui.toast(form.label("bad_tag"), Theme.WARNING);
                return;
            }
            mobs.tags.put(tagId.toString(), Faction.HOSTILE);
            changed.run();
            rebuild();
        })).tooltip(form.label("add_tag"), form.tooltip("add_tag"));
        form.row("new_tag", add);

        form.section("defaults");
        form.dropdown("monsters", () -> factionIds, this::factionName, () -> mobs.monsters, value -> {
            mobs.monsters = value;
            changed.run();
        }).popupWidth(180);
        form.dropdown("others", () -> factionIds, this::factionName, () -> mobs.others, value -> {
            mobs.others = value;
            changed.run();
        }).popupWidth(180);
        form.toggle("mobs_attack_npcs", () -> mobs.mobsAttackNpcs, value -> {
            mobs.mobsAttackNpcs = value;
            changed.run();
        });
        form.toggle("protect_allied_npcs",()->mobs.protectAlliedNpcs,value->{mobs.protectAlliedNpcs=value;changed.run();});
        form.hint(form.label("hint"));

        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        int bw = 100;
        panel.add(new UiButton(Lang.gui("common.done"), this::onClose).style(UiButton.Style.PRIMARY))
                .setBounds(px + w - 8 - bw, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("factions.save"), this::save)).tooltip(Lang.gui("factions.save.tooltip"))
                .setBounds(px + w - 12 - bw * 2, by, bw, Theme.CONTROL_HEIGHT);
    }

    private void createFaction() {
        UiDialog.prompt(ui, Lang.gui("factions.new"), "", Lang.gui("factions.create"), name -> {
            if (name.isBlank()) {
                return;
            }
            CompoundTag tag = new CompoundTag();
            tag.putString("Name", name.trim());
            tag.putInt("Color", NEW_COLORS[ClientFactions.all().size() % NEW_COLORS.length]);
            NbtTransfer.sendToServer(FactionEvents.CHANNEL_CREATE, tag);
            pendingSelect = Faction.idFromName(name);
        });
    }

    @Nullable
    private String pendingSelect;

    private void deleteFaction() {
        Faction faction = selected != null ? ClientFactions.get(selected) : null;
        if (faction == null || faction.builtin) {
            return;
        }
        UiDialog.open(ui, Lang.gui("factions.delete"), Lang.gui("factions.delete.confirm", colored(faction)), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("factions.delete"), UiButton.Style.DANGER, () -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Id", faction.id());
                    NbtTransfer.sendToServer(FactionEvents.CHANNEL_DELETE, tag);
                    selected = null;
                    dirty = false;
                })));
    }

    private void save() {
        if (mode == Mode.DEFAULTS) {
            ui.setFocused(null);
            if (defaultsEdited != null) NbtTransfer.sendToServer(FactionEvents.CHANNEL_RULES, defaultsEdited);
            dirty = false;
            ui.toast(Lang.gui("factions.saved"), Theme.SUCCESS);
            return;
        }
        if (mode == Mode.MOBS) {
            ui.setFocused(null);
            if (mobsEdited != null) {
                NbtTransfer.sendToServer(FactionEvents.CHANNEL_MOBS, mobsEdited);
            }
            dirty = false;
            ui.toast(Lang.gui("factions.saved"), Theme.SUCCESS);
            return;
        }
        if (selected == null) {
            return;
        }
        ui.setFocused(null);
        CompoundTag tag = edited.copy();
        tag.putString("Id", selected);
        NbtTransfer.sendToServer(FactionEvents.CHANNEL_UPDATE, tag);
        dirty = false;
        ui.toast(Lang.gui("factions.saved"), Theme.SUCCESS);
    }

    @Override
    public void tick() {
        super.tick();
        if (ClientFactions.version() != seenVersion) {
            seenVersion = ClientFactions.version();
            if (pendingSelect != null && ClientFactions.get(pendingSelect) != null) {
                select(pendingSelect);
                pendingSelect = null;
            } else if (selected == null || ClientFactions.get(selected) == null) {
                List<Faction> all = ClientFactions.all();
                if (!all.isEmpty()) {
                    select(all.get(0).id());
                }
            } else if (!dirty) {
                select(selected);
            }
            if (!dirty) {
                mobsEdited = null;
                defaultsEdited = null;
            }
            if (!ui.hasPopup()) {
                if (mode == Mode.MOBS) rebuild();
                else rebuildRules();
            }
        }
    }

    @Override
    public void onClose() {
        if (dirty) {
            save();
        }
        super.onClose();
    }
}

package com.ksorgh.yblknpc.client.gui.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.Compare;
import com.ksorgh.yblknpc.action.ConditionType;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.action.Param;
import com.ksorgh.yblknpc.action.VarOp;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiFileField;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.quest.QuestState;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Editable cards for lists of conditions and actions, shared by dialogs, scripts and quests. Each card shows the
 * type and one field per parameter, chosen by the parameter's kind.
 */
public final class ActionEditors {
    private ActionEditors() {
    }

    public static void conditions(UiContainer target, UiForm form, List<CompoundTag> list, Runnable changed, Runnable rebuild) {
        cards(target, form, list, true, changed, rebuild);
    }

    public static void actions(UiContainer target, UiForm form, List<CompoundTag> list, Runnable changed, Runnable rebuild) {
        cards(target, form, list, false, changed, rebuild);
    }

    private static void cards(UiContainer target, UiForm form, List<CompoundTag> list, boolean conditions, Runnable changed, Runnable rebuild) {
        int x = form.x();
        int width = form.width();
        int button = Theme.CONTROL_HEIGHT;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.get(i);
            int index = i;
            int top = form.y();
            Card card = target.add(new Card());
            List<String> typeIds = conditions
                    ? Conditions.all().stream().map(ConditionType::id).toList()
                    : Actions.all().stream().map(ActionType::id).toList();
            UiDropdown<String> type = new UiDropdown<>(() -> typeIds, id -> label(conditions, id), () -> entry.getString("Type"), id -> {
                CompoundTag fresh = conditions ? Conditions.create(Conditions.get(id)) : Actions.create(Actions.get(id));
                list.set(index, fresh);
                changed.run();
                rebuild.run();
            });
            type.popupWidth(Math.max(180, width / 2));
            int controlsWidth = button * 3 + 8 + (conditions ? 60 : 0);
            target.add(type).tooltip(() -> List.of(label(conditions, entry.getString("Type")), tooltip(conditions, entry.getString("Type"))))
                    .setBounds(x + 6, top + 4, width - controlsWidth - 10, button);
            int bx = x + width - button * 3 - 8;
            if (conditions) {
                target.add(new UiButton(() -> Lang.gui(entry.getBoolean("Invert") ? "condition.not" : "condition.is"), () -> {
                    entry.putBoolean("Invert", !entry.getBoolean("Invert"));
                    changed.run();
                }).selected(() -> entry.getBoolean("Invert"))).tooltip(Lang.gui("condition.invert.tooltip"))
                        .setBounds(bx - 58, top + 4, 54, button);
            }
            target.add(new UiButton(Component.literal("▲"), () -> {
                if (index > 0) {
                    Collections.swap(list, index, index - 1);
                    changed.run();
                    rebuild.run();
                }
            }).style(UiButton.Style.GHOST)).setEnabled(index > 0).setBounds(bx, top + 4, button, button);
            target.add(new UiButton(Component.literal("▼"), () -> {
                if (index < list.size() - 1) {
                    Collections.swap(list, index, index + 1);
                    changed.run();
                    rebuild.run();
                }
            }).style(UiButton.Style.GHOST)).setEnabled(index < list.size() - 1).setBounds(bx + button + 2, top + 4, button, button);
            target.add(new UiButton(Component.literal("✕"), () -> {
                list.remove(index);
                changed.run();
                rebuild.run();
            }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove")).setBounds(bx + button * 2 + 4, top + 4, button, button);

            form.gap(button + 8);
            List<Param> params = conditions
                    ? (Conditions.get(entry.getString("Type")) != null ? Conditions.get(entry.getString("Type")).params() : List.of())
                    : (Actions.get(entry.getString("Type")) != null ? Actions.get(entry.getString("Type")).params() : List.of());
            int paramsEnd = params(target, entry, params, x + 10, form.y(), width - 18, changed);
            form.gap(paramsEnd - form.y() + 4);
            card.setBounds(x, top, width, form.y() - top - 2);
        }
        String addKey = conditions ? "condition.add" : "action.add";
        form.full(new UiButton(Lang.gui(addKey), () -> {
            list.add(conditions ? Conditions.create(Conditions.all().iterator().next()) : Actions.create(Actions.all().iterator().next()));
            changed.run();
            rebuild.run();
        }), Theme.CONTROL_HEIGHT).tooltip(Lang.gui(addKey + ".tooltip"));
    }

    /** The name of an action or condition type; an unknown one (from a removed addon) shows its id. */
    public static Component label(boolean condition, String id) {
        if (condition) {
            ConditionType type = Conditions.get(id);
            return type != null ? type.label() : Component.literal(id);
        }
        ActionType type = Actions.get(id);
        return type != null ? type.label() : Component.literal(id);
    }

    public static Component tooltip(boolean condition, String id) {
        if (condition) {
            ConditionType type = Conditions.get(id);
            return type != null ? type.tooltip() : Component.empty();
        }
        ActionType type = Actions.get(id);
        return type != null ? type.tooltip() : Component.empty();
    }

    /**
     * The fields of an action's or condition's parameters, from {@code y} down; returns where they end. Parameters of
     * addons are labelled with their own translation keys.
     */
    public static int params(UiContainer target, CompoundTag entry, List<Param> params, int x, int y, int width, Runnable changed) {
        UiForm own = new UiForm(target, "param", x, y, width).onChange(changed);
        if (com.ksorgh.yblknpc.script.MotionClip.ACTION.equals(entry.getString("Type"))) {
            var clip = com.ksorgh.yblknpc.script.MotionClip.read(entry.getCompound("Motion"));
            var actor = entry.getBoolean("Player") ? Lang.gui("motion.player") : Component.literal("NPC");
            var label = Lang.gui("motion.edit").append("   ·   ").append(actor).append(" / ").append(Lang.gui("motion." + clip.name));
            own.full(new UiButton(label, () -> {
                var client = net.minecraft.client.Minecraft.getInstance();
                client.setScreen(new com.ksorgh.yblknpc.client.gui.screen.AnimatorScreen(client.screen, entry, changed));
            }), Theme.CONTROL_HEIGHT);
        }
        for (Param param : params) {
            if (param.labelKey() != null) {
                UiForm addon = new UiForm(target, "param", x, own.y(), width).keys("").onChange(changed);
                param(addon, entry, param, param.labelKey());
                own.gap(addon.y() - own.y());
            } else {
                param(own, entry, param, param.key().toLowerCase(Locale.ROOT));
            }
        }
        return own.y();
    }

    private static void param(UiForm form, CompoundTag entry, Param param, String formKey) {
        String key = param.key();
        switch (param.kind()) {
            case TEXT -> form.text(formKey, () -> entry.getString(key), value -> entry.putString(key, value)).maxLength(1024);
            case NUMBER -> form.number(formKey, -1e9, 1e9, 1, () -> entry.getDouble(key), value -> entry.putDouble(key, value));
            case INTEGER -> form.integer(formKey, -1_000_000_000, 1_000_000_000, () -> entry.getInt(key), value -> entry.putInt(key, value));
            case BOOLEAN -> form.toggle(formKey, () -> entry.getBoolean(key), value -> entry.putBoolean(key, value));
            case ITEM -> form.item(formKey, () -> NbtUtil.getItem(entry, key), stack -> {
                entry.remove(key);
                NbtUtil.putItem(entry, key, stack);
            });
            case FACTION -> stringChoice(form, formKey, entry, key, () -> ClientFactions.all().stream().map(Faction::id).toList(), id -> {
                Faction faction = ClientFactions.get(id);
                return faction != null
                        ? faction.displayName().copy().withStyle(style -> style.withColor(Theme.readable(0xFF000000 | faction.color) & 0xFFFFFF))
                        : Component.literal(id);
            });
            case TIER -> stringChoice(form, formKey, entry, key, () -> Arrays.stream(ReputationTier.values()).map(ReputationTier::id).toList(),
                    id -> ReputationTier.byName(id, ReputationTier.NEUTRAL).displayName());
            case COMPARE -> stringChoice(form, formKey, entry, key, () -> Arrays.stream(Compare.values()).map(Compare::id).toList(),
                    id -> Lang.gui("compare." + Compare.byId(id).name().toLowerCase(Locale.ROOT)));
            case OPERATION -> stringChoice(form, formKey, entry, key, () -> Arrays.stream(VarOp.values()).map(VarOp::id).toList(),
                    id -> Lang.gui("operation." + id));
            case QUEST -> stringChoice(form, formKey, entry, key, ClientIndex::questIds, id -> Component.literal(ClientIndex.questTitle(id)));
            case QUEST_STATE -> stringChoice(form, formKey, entry, key, () -> Arrays.stream(QuestState.values()).map(QuestState::id).toList(),
                    id -> Lang.gui("quest.state." + id));
            case DIALOG -> stringChoice(form, formKey, entry, key, ClientIndex::dialogIds, id -> Component.literal(ClientIndex.dialogTitle(id)));
            case SCRIPT -> stringChoice(form, formKey, entry, key, ClientIndex::scriptIds, id -> Component.literal(ClientIndex.scriptTitle(id)));
            case SOUND -> form.row(formKey, new UiFileField(FileKind.SOUNDS, "", () -> entry.getString(key), value -> {
                entry.putString(key, value);
                form.changed().run();
            }).emptyLabel(Lang.gui("files.none")));
            case DIMENSION -> stringChoice(form, formKey, entry, key, ActionEditors::dimensionIds, Component::literal);
            case ENTITY_TYPE -> stringChoice(form, formKey, entry, key, ActionEditors::entityTypeIds, id -> {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                EntityType<?> type = rl != null ? BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null) : null;
                return type != null ? type.getDescription() : Component.literal(id);
            });
        }
    }

    private static void stringChoice(UiForm form, String formKey, CompoundTag entry, String key,
                                     java.util.function.Supplier<List<String>> options, Function<String, Component> label) {
        form.dropdown(formKey, options, label, () -> entry.getString(key), value -> entry.putString(key, value))
                .popupWidth(Math.max(180, form.width()));
    }

    public static List<String> dimensionIds() {
        List<String> ids = new ArrayList<>();
        if (Minecraft.getInstance().getConnection() != null) {
            for (ResourceKey<Level> key : Minecraft.getInstance().getConnection().levels()) {
                ids.add(key.location().toString());
            }
        }
        if (ids.isEmpty()) {
            ids.add(Level.OVERWORLD.location().toString());
        }
        ids.sort(null);
        return ids;
    }

    public static List<String> entityTypeIds() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            ids.add(id.toString());
        }
        ids.sort(null);
        return ids;
    }

    /** Background of one condition or action. */
    private static final class Card extends UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS, Theme.SURFACE);
            UiRender.roundedRect(g, x, y + 4, 2, height - 8, 1, Theme.accent(0x90));
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return false;
        }
    }
}

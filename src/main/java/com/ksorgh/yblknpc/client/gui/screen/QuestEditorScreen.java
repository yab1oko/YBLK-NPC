package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiItemSlot;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestManager;
import com.ksorgh.yblknpc.quest.QuestTexts;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Editor of the world's quests. New quests are made with a step-by-step wizard; the simple form edits texts, objectives
 * and rewards with a preview, the advanced one also flow, requirements, reward actions and finer objective options.
 */
public class QuestEditorScreen extends UiScreen {
    @Nullable
    private static QuestEditorScreen open;

    @Nullable
    private Quest quest;
    @Nullable
    private String loadedId;
    private boolean dirty;
    private float scroll;
    @Nullable
    private UiScrollPanel body;
    /** A new quest being made step by step; null while editing. */
    @Nullable
    private QuestWizard wizard;
    /** The simple form (texts, objectives, rewards) is the default; the advanced one shows everything. */
    private static boolean advanced;

    public QuestEditorScreen(@Nullable Screen parent, @Nullable String initialQuest) {
        super(Lang.gui("quest_editor.title"), parent);
        open = this;
        NbtTransfer.sendToServer(QuestManager.CHANNEL_LIST, new CompoundTag());
        if (initialQuest != null && !initialQuest.isEmpty()) {
            send(QuestManager.CHANNEL_GET, initialQuest);
        }
    }

    @Nullable
    public static QuestEditorScreen current() {
        return open;
    }

    public void onIndex() {
        rebuildKeepingScroll();
    }

    public void onEntry(CompoundTag tag) {
        quest = Quest.load(tag.getCompound("Quest"));
        loadedId = quest.id;
        dirty = false;
        scroll = 0;
        rebuild();
    }

    @Override
    public void removed() {
        super.removed();
        if (open == this) {
            open = null;
        }
    }

    private static void send(String channel, String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id);
        NbtTransfer.sendToServer(channel, tag);
    }

    private void markDirty() {
        dirty = true;
    }

    private void rebuildKeepingScroll() {
        scroll = body != null ? (float) body.childScrollY() : 0;
        rebuild();
    }

    @Override
    protected void build() {
        int w = Math.min(width - 12, 460);
        int h = height - 12;
        int px = (width - w) / 2;
        int py = 6;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);

        int barY = panel.contentTop() + 2;
        int bx = px + w - 8;
        bx = button(panel, bx, barY, "quest_editor.save", UiButton.Style.PRIMARY, this::save, quest != null && wizard == null);
        int advancedWidth = Math.max(56, font.width(Lang.gui("quest_editor.advanced")) + 14);
        panel.add(new UiButton(Lang.gui("quest_editor.advanced"), () -> {
            advanced = !advanced;
            rebuildKeepingScroll();
        }).style(UiButton.Style.SECONDARY).selected(() -> advanced))
                .tooltip(Lang.gui("quest_editor.advanced"), Lang.gui("quest_editor.advanced.tooltip"))
                .setBounds(bx - advancedWidth, barY, advancedWidth, Theme.CONTROL_HEIGHT);
        bx -= advancedWidth + 4;
        bx = button(panel, bx, barY, "quest_editor.delete", UiButton.Style.DANGER, this::delete, loadedId != null);
        bx = button(panel, bx, barY, "quest_editor.new", UiButton.Style.SECONDARY, this::create, true);
        UiDropdown<String> list = new UiDropdown<>(ClientIndex::questIds, id -> Component.literal(ClientIndex.questTitle(id)),
                () -> loadedId, id -> confirmIfDirty(() -> send(QuestManager.CHANNEL_GET, id)));
        list.emptyLabel(Lang.gui("quest_editor.choose")).popupWidth(Math.max(220, bx - px - 8));
        panel.add(list).tooltip(Lang.gui("quest_editor.choose")).setBounds(px + 8, barY, bx - px - 8, Theme.CONTROL_HEIGHT);

        int top = barY + Theme.CONTROL_HEIGHT + 6;
        if (wizard != null) {
            wizard.build(panel, px + 10, top, w - 20, py + h - top - 8, this::rebuild, () -> {
                wizard = null;
                rebuild();
            }, this::finishWizard);
            return;
        }
        if (quest == null) {
            panel.add(new Hint()).setBounds(px + 8, top, w - 16, py + h - top - 8);
            return;
        }
        body = panel.add(new UiScrollPanel());
        body.setBounds(px + 4, top, w - 8, py + h - top - 6);
        buildForm(body, quest, px + 8, top + 2, w - 24);
        body.scrollTo(scroll, false);
    }

    /** The simple form: what players read, what to do and what it gives, with a preview of the quest log entry. */
    private void buildSimpleForm(UiScrollPanel target, Quest q, int x, int y, int width) {
        UiForm form = new UiForm(target, "quest_editor", x, y, width).onChange(this::markDirty);
        form.section("simple.quest");
        form.text("quest_title", () -> q.title, value -> q.title = value).maxLength(96);
        form.text("description", () -> q.description, value -> q.description = value).maxLength(4096);

        turnInControls(form, q);
        form.section("objectives");
        if (q.objectives.isEmpty()) {
            form.hint(form.label("objectives.empty"));
        }
        for (int i = 0; i < q.objectives.size(); i++) {
            objective(target, form, q, i, true);
        }
        if (q.objectives.size() < Quest.MAX_OBJECTIVES) {
            form.full(new UiButton(form.label("objective_add"), () -> {
                q.objectives.add(new Quest.Objective());
                markDirty();
                rebuildKeepingScroll();
            }), Theme.CONTROL_HEIGHT);
        }

        form.section("rewards");
        rewardSlots(target, form, q, x);
        form.integer("reward_xp", 0, 1_000_000, () -> q.rewardXp, value -> q.rewardXp = value);
        form.number("reward_money", 0, 1_000_000_000, 1, () -> q.rewardMoney, value -> q.rewardMoney = (long) value);

        form.section("simple.preview");
        form.full(new Preview(q), 100);
        form.hint(form.label("simple.advanced_hint"));
    }

    private void rewardSlots(UiScrollPanel target, UiForm form, Quest q, int x) {
        int slotY = form.y();
        for (int i = 0; i < Quest.MAX_REWARD_ITEMS; i++) {
            int index = i;
            UiItemSlot slot = new UiItemSlot(() -> index < q.rewardItems.size() ? q.rewardItems.get(index) : ItemStack.EMPTY, stack -> {
                if (index < q.rewardItems.size()) {
                    if (stack.isEmpty()) {
                        q.rewardItems.remove(index);
                    } else {
                        q.rewardItems.set(index, stack);
                    }
                } else if (!stack.isEmpty()) {
                    q.rewardItems.add(stack);
                }
                markDirty();
            });
            slot.emptyHint(form.label("reward_item"));
            target.add(slot).setBounds(x + i * (UiItemSlot.SIZE + 3), slotY, UiItemSlot.SIZE, UiItemSlot.SIZE);
        }
        form.gap(UiItemSlot.SIZE + 4);
        form.hint(form.label("reward_items.hint"));
        form.integer("choice_count",0,18,()->q.choiceCount,value->q.choiceCount=value);
        form.hint(form.label("choice_items_hint"));
        int choiceY=form.y();
        for(int i=0;i<18;i++){
            final int index=i;var slot=new UiItemSlot(()->index<q.choiceRewards.size()?q.choiceRewards.get(index):ItemStack.EMPTY,stack->{if(index<q.choiceRewards.size()){if(stack.isEmpty())q.choiceRewards.remove(index);else q.choiceRewards.set(index,stack);}else if(!stack.isEmpty())q.choiceRewards.add(stack);markDirty();});
            target.add(slot).setBounds(x+(i%6)*(UiItemSlot.SIZE+3),choiceY+(i/6)*(UiItemSlot.SIZE+3),UiItemSlot.SIZE,UiItemSlot.SIZE);
        }
        form.gap(3*(UiItemSlot.SIZE+3)+3);
    }

    private void turnInControls(UiForm form, Quest q) {
        form.choice("turn_in", Quest.TurnIn.class, q::turnIn, value -> {
            q.setTurnIn(value);
            rebuildKeepingScroll();
        });
        if (q.turnIn() == Quest.TurnIn.NPC) {
            form.text("recipient", () -> q.recipient, value -> q.recipient = value).maxLength(64);
            form.hint(form.label("recipient_hint"));
        }
    }

    private void buildForm(UiScrollPanel target, Quest q, int x, int y, int width) {
        if (!advanced) {
            buildSimpleForm(target, q, x, y, width);
            return;
        }
        UiForm form = new UiForm(target, "quest_editor", x, y, width).onChange(this::markDirty);
        form.section("general");
        form.text("id", () -> q.id, value -> q.id = value.trim().toLowerCase(Locale.ROOT)).maxLength(64)
                .validator(value -> Quest.isValidId(value.trim().toLowerCase(Locale.ROOT)));
        form.text("quest_title", () -> q.title, value -> q.title = value).maxLength(96);
        form.text("category", () -> q.category, value -> q.category = value).maxLength(48);
        form.text("description", () -> q.description, value -> q.description = value).maxLength(4096);
        form.text("completion_text", () -> q.completionText, value -> q.completionText = value).maxLength(2048);
        form.hint(form.label("texts.hint"));

        form.section("flow");
        turnInControls(form, q);
        form.toggle("abandonable", () -> q.abandonable, value -> q.abandonable = value);
        form.choice("repeat", Quest.Repeat.class, () -> q.repeat, value -> {
            q.repeat = value;
            rebuildKeepingScroll();
        });
        if (q.repeat == Quest.Repeat.REPEATABLE) {
            form.integer("cooldown", 0, 525600, () -> q.cooldownMinutes, value -> q.cooldownMinutes = value);
        }
        List<String> quests = new ArrayList<>();
        quests.add("");
        quests.addAll(ClientIndex.questIds());
        form.dropdown("next", () -> quests, id -> id.isEmpty() ? Lang.gui("common.none") : Component.literal(ClientIndex.questTitle(id)),
                () -> q.next, value -> q.next = value).popupWidth(Math.max(200, width / 2));

        form.section("requirements");
        form.hint(form.label("requirements.hint"));
        ActionEditors.conditions(target, form, q.conditions, this::markDirty, this::rebuildKeepingScroll);

        form.section("objectives");
        if (q.objectives.isEmpty()) {
            form.hint(form.label("objectives.empty"));
        }
        for (int i = 0; i < q.objectives.size(); i++) {
            objective(target, form, q, i, false);
        }
        if (q.objectives.size() < Quest.MAX_OBJECTIVES) {
            form.full(new UiButton(form.label("objective_add"), () -> {
                q.objectives.add(new Quest.Objective());
                markDirty();
                rebuildKeepingScroll();
            }), Theme.CONTROL_HEIGHT);
        }

        form.section("rewards");
        rewardSlots(target, form, q, x);
        form.integer("reward_xp", 0, 1_000_000, () -> q.rewardXp, value -> q.rewardXp = value);
        form.number("reward_money", 0, 1_000_000_000, 1, () -> q.rewardMoney, value -> q.rewardMoney = (long) value);
        form.hint(form.label("reward_actions"));
        ActionEditors.actions(target, form, q.rewardActions, this::markDirty, this::rebuildKeepingScroll);
    }

    /** One objective; the simple form leaves out the finer options (victim name, keeping items, area, own text). */
    private void objective(UiScrollPanel target, UiForm form, Quest q, int index, boolean simple) {
        Quest.Objective objective = q.objectives.get(index);
        form.section(Lang.gui("quest_editor.objective", index + 1));
        form.choice("type", Quest.ObjectiveType.class, () -> objective.type, value -> {
            objective.type = value;
            rebuildKeepingScroll();
        });
        switch (objective.type) {
            case KILL -> {
                List<String> types = new ArrayList<>();
                types.add("");
                types.addAll(ActionEditors.entityTypeIds());
                form.dropdown("entity", () -> types, QuestEditorScreen::entityName, () -> objective.target, value -> objective.target = value)
                        .popupWidth(Math.max(200, form.width() / 2));
                if (!simple) {
                    form.text("victim_name", () -> objective.name, value -> objective.name = value).maxLength(64);
                }
                form.integer("count", 1, 100000, () -> objective.count, value -> objective.count = value);
            }
            case ITEM -> {
                form.item("item", () -> objective.item, stack -> objective.item = stack.copyWithCount(1));
                form.integer("count", 1, 100000, () -> objective.count, value -> objective.count = value);
                if (!simple) {
                    form.toggle("consume", () -> objective.consume, value -> objective.consume = value);
                }
            }
            case TALK -> form.text("npc_name", () -> objective.target, value -> objective.target = value.trim()).maxLength(64);
            case LOCATION -> {
                form.number("x", -3.0E7, 3.0E7, 1, () -> objective.x, value -> objective.x = value);
                form.number("y", -2048, 2048, 1, () -> objective.y, value -> objective.y = value);
                form.number("z", -3.0E7, 3.0E7, 1, () -> objective.z, value -> objective.z = value);
                if (!simple) {
                    form.number("radius", 1, 512, 1, () -> objective.radius, value -> objective.radius = value);
                    form.dropdown("dimension", ActionEditors::dimensionIds, Component::literal, () -> objective.dimension,
                            value -> objective.dimension = value);
                }
                form.full(new UiButton(form.label("here"), () -> {
                    LocalPlayer player = Minecraft.getInstance().player;
                    if (player != null) {
                        objective.x = Math.floor(player.getX()) + 0.5;
                        objective.y = Math.floor(player.getY());
                        objective.z = Math.floor(player.getZ()) + 0.5;
                        objective.dimension = player.level().dimension().location().toString();
                        markDirty();
                        rebuildKeepingScroll();
                    }
                }).style(UiButton.Style.GHOST), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("here"));
            }
            case MANUAL -> {
                form.integer("count", 1, 100000, () -> objective.count, value -> objective.count = value);
                form.hint(form.label("manual.hint"));
            }
        }
        if (!simple) {
            form.text("objective_text", () -> objective.text, value -> objective.text = value).maxLength(256)
                    .placeholder(form.label("objective_text.auto"));
        }
        form.full(new UiButton(form.label("objective_remove"), () -> {
            q.objectives.remove(index);
            markDirty();
            rebuildKeepingScroll();
        }).style(UiButton.Style.DANGER), Theme.CONTROL_HEIGHT);
    }

    static Component entityName(String id) {
        if (id.isEmpty()) {
            return Lang.gui("quest_editor.entity.any");
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        EntityType<?> type = key != null ? BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElse(null) : null;
        return type != null ? Component.empty().append(type.getDescription()).append(Component.literal("  " + id)) : Component.literal(id);
    }

    private int button(UiPanel panel, int right, int y, String key, UiButton.Style style, Runnable action, boolean enabled) {
        int width = Math.max(56, font.width(Lang.gui(key)) + 14);
        panel.add(new UiButton(Lang.gui(key), action).style(style)).setEnabled(enabled).tooltip(Lang.gui(key + ".tooltip"))
                .setBounds(right - width, y, width, Theme.CONTROL_HEIGHT);
        return right - width - 4;
    }

    /** "New" starts the step-by-step wizard; the advanced mode keeps the plain prompt for an empty quest. */
    private void create() {
        if (!advanced) {
            confirmIfDirty(() -> {
                wizard = new QuestWizard();
                rebuild();
            });
            return;
        }
        confirmIfDirty(() -> UiDialog.prompt(ui, Lang.gui("quest_editor.new"), "", Lang.gui("quest_editor.create"), name -> {
            String id = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]+", "_");
            if (!Quest.isValidId(id)) {
                ui.toast(Lang.gui("dialog_editor.bad_id"), Theme.DANGER);
                return;
            }
            quest = new Quest(id);
            quest.title = name.trim();
            quest.objectives.add(new Quest.Objective());
            loadedId = null;
            dirty = true;
            scroll = 0;
            rebuild();
        }));
    }

    /** The wizard is done: the quest gets an id from its title and is saved right away. */
    private void finishWizard(Quest made) {
        // The faction id rules suit quests too: readable ASCII, Cyrillic transliterated.
        String base = Faction.idFromName(made.title);
        if (base.isEmpty()) {
            base = "quest";
        }
        String id = base;
        for (int n = 2; ClientIndex.questIds().contains(id); n++) {
            id = base + "_" + n;
        }
        made.id = id;
        quest = made;
        loadedId = null;
        wizard = null;
        scroll = 0;
        save();
        rebuild();
    }

    private void save() {
        if (quest == null) {
            return;
        }
        ui.setFocused(null);
        if (!Quest.isValidId(quest.id)) {
            ui.toast(Lang.gui("dialog_editor.bad_id"), Theme.DANGER);
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Quest", quest.save());
        tag.putString("OldId", loadedId != null ? loadedId : "");
        NbtTransfer.sendToServer(QuestManager.CHANNEL_SAVE, tag);
        loadedId = quest.id;
        dirty = false;
        ui.toast(Lang.gui("quest_editor.saved"), Theme.SUCCESS);
    }

    private void delete() {
        if (loadedId == null) {
            return;
        }
        String id = loadedId;
        UiDialog.open(ui, Lang.gui("quest_editor.delete"), Lang.gui("quest_editor.delete.confirm", id), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("quest_editor.delete"), UiButton.Style.DANGER, () -> {
                    send(QuestManager.CHANNEL_DELETE, id);
                    quest = null;
                    loadedId = null;
                    dirty = false;
                    rebuild();
                })));
    }

    private void confirmIfDirty(Runnable then) {
        if (!dirty) {
            then.run();
            return;
        }
        UiDialog.open(ui, Lang.gui("editor.unsaved.title"), Lang.gui("quest_editor.discard"), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("editor.discard"), UiButton.Style.DANGER, () -> {
                    dirty = false;
                    then.run();
                })));
    }

    @Override
    public void onClose() {
        confirmIfDirty(super::onClose);
    }

    /** How the quest will look in the quest log: title, description, objectives and rewards. */
    static final class Preview extends UiElement {
        private final Quest quest;

        Preview(Quest quest) {
            this.quest = quest;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Font font = font();
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS, 0x40000000);
            UiRender.text(g, font, UiRender.ellipsize(font, Component.literal(quest.displayTitle()), width - 12), x + 6, y + 5, Theme.accent());
            int lineY = y + 17;
            List<FormattedCharSequence> description = font.split(Component.literal(quest.description), width - 12);
            for (int i = 0; i < description.size() && i < 2; i++) {
                UiRender.text(g, font, description.get(i), x + 6, lineY, Theme.TEXT_DIM);
                lineY += 10;
            }
            for (Quest.Objective objective : quest.objectives) {
                if (lineY > y + height - 22) {
                    break;
                }
                UiRender.text(g, font, UiRender.ellipsize(font, Component.literal("☐ ").append(QuestTexts.objective(objective)), width - 12),
                        x + 6, lineY, Theme.TEXT);
                lineY += 10;
            }
            List<String> rewards = new ArrayList<>();
            for (ItemStack stack : quest.rewardItems) {
                rewards.add(stack.getCount() + "× " + stack.getHoverName().getString());
            }
            if (quest.rewardXp > 0) {
                rewards.add(Lang.gui("quest_editor.preview.xp", quest.rewardXp).getString());
            }
            if (quest.rewardMoney > 0) {
                rewards.add(Lang.gui("quest_editor.preview.money", Currency.format(quest.rewardMoney)).getString());
            }
            Component line = Lang.gui("quest_editor.preview.rewards", rewards.isEmpty() ? "—" : String.join(", ", rewards));
            UiRender.text(g, font, UiRender.ellipsize(font, line, width - 12), x + 6, y + height - 13, Theme.SUCCESS);
        }
    }

    private final class Hint extends UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.textCentered(g, font(), Lang.gui("quest_editor.empty"), x + width / 2.0F, y + height / 2.0F - 4, Theme.TEXT_MUTED);
        }
    }
}

package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiItemSlot;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestTexts;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Making a quest step by step: what kind of task, its target, how many, the reward, then a name and a preview. Each
 * step has sensible defaults, so "Next" through all of them already gives a working quest.
 */
final class QuestWizard {
    enum Step { TYPE, TARGET, AMOUNT, REWARD, DONE }

    private Step step = Step.TYPE;
    private final Quest quest = new Quest("new_quest");
    private final Quest.Objective objective = new Quest.Objective();
    private boolean titleEdited;
    private boolean descriptionEdited;

    QuestWizard() {
        objective.target = "minecraft:zombie";
        objective.count = 10;
        quest.objectives.add(objective);
        quest.rewardXp = 50;
    }

    private boolean hasAmount() {
        return objective.type == Quest.ObjectiveType.KILL || objective.type == Quest.ObjectiveType.ITEM
                || objective.type == Quest.ObjectiveType.MANUAL;
    }

    private void go(int direction) {
        int index = step.ordinal() + direction;
        if (index >= 0 && index < Step.values().length) {
            step = Step.values()[index];
            if (step == Step.AMOUNT && !hasAmount()) {
                go(direction);
            }
        }
    }

    /** Fills title and description from the task until the user writes their own. */
    private void suggestTexts() {
        if (!titleEdited) {
            quest.title = QuestTexts.objective(objective).getString();
        }
        if (!descriptionEdited) {
            quest.description = Lang.gui("quest_editor.wizard.description." + objective.type.name().toLowerCase(Locale.ROOT)).getString();
        }
    }

    void build(UiContainer panel, int x, int y, int width, int height, Runnable rebuild, Runnable cancel, Consumer<Quest> finish) {
        int stepIndex = step.ordinal();
        String stepKey = "quest_editor.wizard.step." + step.name().toLowerCase(Locale.ROOT);
        panel.add(new UiLabel(Lang.gui("quest_editor.wizard.progress", stepIndex + 1, Step.values().length, Lang.gui(stepKey)))
                .color(Theme.TEXT)).setBounds(x, y, width, 10);
        panel.add(new Progress(stepIndex)).setBounds(x, y + 13, width, 4);
        panel.add(new UiLabel(Lang.gui(stepKey + ".hint")).color(Theme.TEXT_MUTED).wrap()).setBounds(x, y + 22, width, 20);
        int top = y + 44;
        UiForm form = new UiForm(panel, "quest_editor.wizard", x, top, width);
        switch (step) {
            case TYPE -> {
                for (Quest.ObjectiveType type : Quest.ObjectiveType.values()) {
                    String key = "quest_editor.wizard.type." + type.name().toLowerCase(Locale.ROOT);
                    UiButton button = new UiButton(Lang.gui(key), () -> {
                        if (objective.type != type) {
                            objective.type = type;
                            objective.count = switch (type) {
                                case KILL -> 10;
                                case ITEM -> 5;
                                default -> 1;
                            };
                            if (type == Quest.ObjectiveType.ITEM && objective.item.isEmpty()) {
                                objective.item = new ItemStack(Items.WHEAT);
                            }
                        }
                        go(1);
                        rebuild.run();
                    }).style(objective.type == type ? UiButton.Style.PRIMARY : UiButton.Style.SECONDARY);
                    // One task per row. Its explanation belongs to the tooltip, not a second task label.
                    form.full(button, Theme.ROW_HEIGHT).tooltip(Lang.gui(key), Lang.gui(key + ".description"));
                }
            }
            case TARGET -> {
                switch (objective.type) {
                    case KILL -> {
                        List<String> types = new ArrayList<>();
                        types.add("");
                        types.addAll(ActionEditors.entityTypeIds());
                        form.dropdown("entity", () -> types, QuestEditorScreen::entityName, () -> objective.target,
                                value -> objective.target = value).popupWidth(Math.max(200, width / 2));
                    }
                    case ITEM -> form.item("item", () -> objective.item, stack -> objective.item = stack.copyWithCount(1));
                    case TALK -> {
                        form.text("npc_name", () -> objective.target, value -> objective.target = value.trim()).maxLength(64);
                        form.button("nearest_npc", () -> {
                            NpcEntity nearest = nearestNpc();
                            if (nearest != null) {
                                objective.target = nearest.getName().getString();
                                rebuild.run();
                            }
                        });
                    }
                    case LOCATION -> {
                        form.button("here", () -> {
                            LocalPlayer player = Minecraft.getInstance().player;
                            if (player != null) {
                                objective.x = Math.floor(player.getX()) + 0.5;
                                objective.y = Math.floor(player.getY());
                                objective.z = Math.floor(player.getZ()) + 0.5;
                                objective.dimension = player.level().dimension().location().toString();
                                rebuild.run();
                            }
                        });
                        form.number("x", -3.0E7, 3.0E7, 1, () -> objective.x, value -> objective.x = value);
                        form.number("y", -2048, 2048, 1, () -> objective.y, value -> objective.y = value);
                        form.number("z", -3.0E7, 3.0E7, 1, () -> objective.z, value -> objective.z = value);
                        form.number("radius", 1, 512, 1, () -> objective.radius, value -> objective.radius = value);
                    }
                    case MANUAL -> form.hint(form.label("manual.hint"));
                }
            }
            case AMOUNT -> form.integer("count", 1, 100000, () -> objective.count, value -> objective.count = value);
            case REWARD -> {
                int slotY = form.y();
                for (int i = 0; i < Quest.MAX_REWARD_ITEMS; i++) {
                    int index = i;
                    UiItemSlot slot = new UiItemSlot(() -> index < quest.rewardItems.size() ? quest.rewardItems.get(index) : ItemStack.EMPTY,
                            stack -> {
                                if (index < quest.rewardItems.size()) {
                                    if (stack.isEmpty()) {
                                        quest.rewardItems.remove(index);
                                    } else {
                                        quest.rewardItems.set(index, stack);
                                    }
                                } else if (!stack.isEmpty()) {
                                    quest.rewardItems.add(stack);
                                }
                            });
                    slot.emptyHint(form.label("reward_item"));
                    panel.add(slot).setBounds(x + i * (UiItemSlot.SIZE + 3), slotY, UiItemSlot.SIZE, UiItemSlot.SIZE);
                }
                form.gap(UiItemSlot.SIZE + 4);
                form.integer("reward_xp", 0, 1_000_000, () -> quest.rewardXp, value -> quest.rewardXp = value);
                form.number("reward_money", 0, 1_000_000_000, 1, () -> quest.rewardMoney, value -> quest.rewardMoney = (long) value);
            }
            case DONE -> {
                suggestTexts();
                form.text("quest_title", () -> quest.title, value -> {
                    quest.title = value;
                    titleEdited = true;
                }).maxLength(96);
                form.text("description", () -> quest.description, value -> {
                    quest.description = value;
                    descriptionEdited = true;
                }).maxLength(4096);
                UiForm destination = new UiForm(panel, "quest_editor", x, form.y(), width);
                destination.choice("turn_in", Quest.TurnIn.class, quest::turnIn, quest::setTurnIn);
                // As tall as fits above the buttons.
                int previewHeight = Math.min(90, y + height - Theme.CONTROL_HEIGHT - 6 - destination.y());
                if (previewHeight >= 30) {
                    destination.full(new QuestEditorScreen.Preview(quest), previewHeight);
                }
            }
        }

        int by = y + height - Theme.CONTROL_HEIGHT;
        int bw = 90;
        panel.add(new UiButton(Lang.gui("common.cancel"), cancel).style(UiButton.Style.GHOST)).setBounds(x, by, bw, Theme.CONTROL_HEIGHT);
        if (step != Step.DONE) {
            panel.add(new UiButton(Lang.gui("quest_editor.wizard.next"), () -> {
                go(1);
                rebuild.run();
            }).style(UiButton.Style.PRIMARY)).setBounds(x + width - bw, by, bw, Theme.CONTROL_HEIGHT);
        } else {
            panel.add(new UiButton(Lang.gui("quest_editor.wizard.create"), () -> finish.accept(quest)).style(UiButton.Style.PRIMARY))
                    .tooltip(Lang.gui("quest_editor.wizard.create"), Lang.gui("quest_editor.wizard.create.tooltip"))
                    .setBounds(x + width - bw - 20, by, bw + 20, Theme.CONTROL_HEIGHT);
        }
        if (step != Step.TYPE) {
            panel.add(new UiButton(Lang.gui("quest_editor.wizard.back"), () -> {
                go(-1);
                rebuild.run();
            }).style(UiButton.Style.SECONDARY)).setBounds(x + width - bw * 2 - 24, by, bw, Theme.CONTROL_HEIGHT);
        }
    }

    private static NpcEntity nearestNpc() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return null;
        }
        NpcEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (NpcEntity npc : minecraft.level.getEntitiesOfClass(NpcEntity.class, minecraft.player.getBoundingBox().inflate(32.0))) {
            double distance = npc.distanceToSqr(minecraft.player);
            if (distance < bestDistance) {
                best = npc;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Which of the five steps the wizard is on. */
    private static final class Progress extends UiElement {
        private final int step;

        Progress(int step) {
            this.step = step;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int count = Step.values().length;
            float segment = (width - (count - 1) * 3.0F) / count;
            for (int i = 0; i < count; i++) {
                UiRender.rect(g, x + i * (segment + 3.0F), y, segment, height, i <= step ? Theme.accent() : Theme.SURFACE_ACTIVE);
            }
        }
    }
}

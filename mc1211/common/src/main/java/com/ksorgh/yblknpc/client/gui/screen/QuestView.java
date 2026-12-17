package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiItemIcon;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestTexts;
import com.ksorgh.yblknpc.util.Lang;

/** Description, objectives and rewards of a quest, shared by the quest offer and the quest log. */
final class QuestView {
    private QuestView() {
    }

    /** Adds the quest's details below {@code y}; returns the y after them. */
    static int build(UiContainer target, Quest quest, @Nullable int[] progress, int x, int y, int width) {
        y = wrapped(target, quest.returnLabel(), Theme.WARNING, x, y, width) + 5;
        if (!quest.description.isBlank()) {
            y = wrapped(target, Component.literal(quest.description.replace("\\n", "\n")), Theme.TEXT, x, y, width) + 6;
        }
        if (!quest.objectives.isEmpty()) {
            y = header(target, Lang.gui("quest.objectives"), x, y, width);
            for (int i = 0; i < quest.objectives.size(); i++) {
                Quest.Objective objective = quest.objectives.get(i);
                int required = objective.required();
                int done = progress != null ? Math.min(required, progress[i]) : 0;
                boolean complete = progress != null && done >= required;
                Component text = Component.literal(complete ? "✔ " : "• ").append(QuestTexts.objective(objective));
                if (progress != null && required > 1) {
                    text = Component.empty().append(text).append(Component.literal("  " + done + "/" + required));
                }
                y = wrapped(target, text, complete ? Theme.SUCCESS : Theme.TEXT_DIM, x + 4, y, width - 4) + 2;
            }
            y += 4;
        }
        if (!quest.rewardItems.isEmpty() || quest.rewardXp > 0 || quest.rewardMoney > 0||quest.choiceCount>0) {
            y = header(target, Lang.gui("quest.rewards"), x, y, width);
            if (!quest.rewardItems.isEmpty()) {
                int ix = x;
                for (ItemStack stack : quest.rewardItems) {
                    target.add(new UiItemIcon(stack)).setBounds(ix, y, 18, 18);
                    ix += 20;
                }
                y += 22;
            }
            if (quest.rewardXp > 0) {
                y = wrapped(target, Lang.gui("quest.reward.xp", quest.rewardXp), Theme.SUCCESS, x, y, width) + 2;
            }
            if(quest.choiceCount>0){y=wrapped(target,Lang.gui("quest_rewards.summary",quest.choiceCount,quest.choiceRewards.size()),Theme.SUCCESS,x,y,width)+3;int column=0;for(var stack:quest.choiceRewards){target.add(new UiItemIcon(stack)).setBounds(x+column*22,y,20,20);column++;if(column>=Math.max(1,width/22)){column=0;y+=23;}}if(column>0)y+=24;}
            if (quest.rewardMoney > 0) {
                y = wrapped(target, Lang.gui("quest.reward.money", Currency.format(quest.rewardMoney)), Theme.WARNING, x, y, width) + 2;
            }
        }
        return y;
    }

    private static int header(UiContainer target, Component text, int x, int y, int width) {
        target.add(new UiLabel(text).color(Theme.accent())).setBounds(x, y, width, 10);
        return y + 13;
    }

    private static int wrapped(UiContainer target, Component text, int color, int x, int y, int width) {
        UiLabel label = new UiLabel(text).color(color).wrap();
        label.setBounds(x, y, width, 10);
        label.setBounds(x, y, width, label.wrappedHeight());
        target.add(label);
        return y + label.getHeight();
    }
}

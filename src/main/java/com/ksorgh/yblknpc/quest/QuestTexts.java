package com.ksorgh.yblknpc.quest;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import com.ksorgh.yblknpc.util.Lang;

/** Texts of quests built from translation keys, so both sides can use them. */
public final class QuestTexts {
    private QuestTexts() {
    }

    public static Component objective(Quest.Objective objective) {
        if (!objective.text.isBlank()) {
            return Component.literal(objective.text);
        }
        return switch (objective.type) {
            case KILL -> Lang.gui("quest.objective.kill", target(objective), objective.required());
            case ITEM -> Lang.gui(objective.consume ? "quest.objective.deliver" : "quest.objective.gather",
                    objective.item.isEmpty() ? Component.literal("?") : objective.item.getHoverName(), objective.required());
            case TALK -> Lang.gui("quest.objective.talk", objective.target.isBlank() ? Component.literal("?") : Component.literal(objective.target));
            case LOCATION -> Lang.gui("quest.objective.location", Math.round(objective.x), Math.round(objective.y), Math.round(objective.z));
            case MANUAL -> Lang.gui("quest.objective.manual");
        };
    }

    private static Component target(Quest.Objective objective) {
        if (!objective.name.isBlank()) {
            return Component.literal(objective.name);
        }
        return EntityType.byString(objective.target).map(EntityType::getDescription)
                .orElse(Lang.gui("quest.objective.anything"));
    }
}

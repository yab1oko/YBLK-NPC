package com.ksorgh.yblknpc.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The player's quests on the client: definitions from the quest log, progress from the synced player data. */
public final class ClientQuests {
    private static final Map<String, Quest> QUESTS = new LinkedHashMap<>();

    private ClientQuests() {
    }

    public static void onLog(CompoundTag tag) {
        QUESTS.clear();
        ListTag list = tag.getList("Quests", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Quest quest = Quest.load(list.getCompound(i));
            QUESTS.put(quest.id, quest);
        }
    }

    public static void clear() {
        QUESTS.clear();
    }

    @Nullable
    public static Quest get(String id) {
        return QUESTS.get(id);
    }

    private static CompoundTag entry(String id) {
        return ClientFactions.player().quests().getCompound(id);
    }

    public static QuestState state(String id) {
        return QuestState.byId(entry(id).getString("State"));
    }

    public static int[] progress(Quest quest) {
        int[] stored = entry(quest.id).getIntArray("Progress");
        int[] progress = new int[quest.objectives.size()];
        System.arraycopy(stored, 0, progress, 0, Math.min(stored.length, progress.length));
        return progress;
    }

    public static String giver(String id) {
        return entry(id).getString("Giver");
    }

    public static boolean isOpen(String id) {
        QuestState state = state(id);
        return state == QuestState.ACTIVE || state == QuestState.READY;
    }

    /** Quests in progress (or completed, if asked for), by category and title. */
    public static List<Quest> list(boolean completed) {
        List<Quest> result = new ArrayList<>();
        for (Quest quest : QUESTS.values()) {
            QuestState state = state(quest.id);
            if (completed ? state == QuestState.COMPLETED : state == QuestState.ACTIVE || state == QuestState.READY) {
                result.add(quest);
            }
        }
        result.sort(Comparator.comparing((Quest quest) -> quest.category.toLowerCase()).thenComparing(quest -> quest.displayTitle().toLowerCase()));
        return result;
    }

    /** The quest shown on the HUD: the tracked one if it is still open. */
    @Nullable
    public static Quest tracked() {
        Quest quest = QUESTS.get(ClientFactions.player().trackedQuest());
        return quest != null && isOpen(quest.id) ? quest : null;
    }
}

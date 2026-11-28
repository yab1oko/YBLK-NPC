package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/** The "Quests" tab: quests this NPC hands out and accepts back. */
public final class QuestLinkData implements SectionData {
    public static final int MAX_QUESTS = 32;

    public final List<String> quests = new ArrayList<>();

    public QuestLinkData copy() {
        QuestLinkData copy = new QuestLinkData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.put("Quests", NbtUtil.strings(quests));
    }

    @Override
    public void load(CompoundTag tag) {
        quests.clear();
        for (String id : NbtUtil.getStrings(tag, "Quests", MAX_QUESTS, 64)) {
            if (!quests.contains(id)) {
                quests.add(id);
            }
        }
    }
}

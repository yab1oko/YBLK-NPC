package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.List;

/**
 * The "Dialogs" tab: which conversation starts when a player talks to the NPC. The NPC takes the first entry whose
 * conditions the player meets, so it can offer a quest, ask how it goes, take it in and thank afterwards; an entry
 * without conditions always matches.
 */
public final class DialogLinkData implements SectionData {
    public static final int MAX_ENTRIES = 16;

    public static final class Entry {
        /** Dialog tree id. */
        public String dialog = "";
        /** Optional start node; empty uses the tree's own start (and its entry points). */
        public String node = "";
        public final List<CompoundTag> conditions = new ArrayList<>();

        public Entry() {
        }

        public Entry(String dialog, String node) {
            this.dialog = dialog;
            this.node = node;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Dialog", dialog);
            tag.putString("Node", node);
            ListTag list = new ListTag();
            conditions.forEach(condition -> list.add(condition.copy()));
            tag.put("Conditions", list);
            return tag;
        }

        static Entry load(CompoundTag tag) {
            Entry entry = new Entry(NbtUtil.getString(tag, "Dialog", "", 64), NbtUtil.getString(tag, "Node", "", 48));
            entry.conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", 16));
            return entry;
        }
    }

    public final List<Entry> entries = new ArrayList<>();

    public DialogLinkData copy() {
        DialogLinkData copy = new DialogLinkData();
        copy.load(toTag());
        return copy;
    }

    public boolean isEmpty() {
        return entries.stream().allMatch(entry -> entry.dialog.isEmpty());
    }

    @Override
    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        entries.forEach(entry -> list.add(entry.save()));
        tag.put("Entries", list);
    }

    @Override
    public void load(CompoundTag tag) {
        entries.clear();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Entries", MAX_ENTRIES)) {
            entries.add(Entry.load(entry));
        }
        // Version 1.0 linked one dialog (and start node) without conditions.
        if (!tag.contains("Entries") && !tag.getString("Dialog").isEmpty()) {
            entries.add(new Entry(NbtUtil.getString(tag, "Dialog", "", 64), NbtUtil.getString(tag, "Node", "", 48)));
        }
    }
}

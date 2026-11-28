package com.ksorgh.yblknpc.script;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.ArrayList;
import java.util.List;

/** "When <event>, if <conditions>, do <actions>": one rule of an NPC script. */
public final class ScriptRule {
    public ScriptEventType event = ScriptEventType.INTERACT;
    public String name = "";
    public boolean enabled = true;
    /** Seconds between runs of a timer rule. */
    public int interval = 10;
    /** Minimum seconds between two runs of the rule (0 = no limit). */
    public int cooldown;
    public final List<CompoundTag> conditions = new ArrayList<>();
    public final List<CompoundTag> actions = new ArrayList<>();

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        NbtUtil.putEnum(tag, "Event", event);
        tag.putString("Name", name);
        tag.putBoolean("Enabled", enabled);
        tag.putInt("Interval", interval);
        tag.putInt("Cooldown", cooldown);
        tag.put("Conditions", list(conditions));
        tag.put("Actions", list(actions));
        return tag;
    }

    public static ScriptRule load(CompoundTag tag) {
        ScriptRule rule = new ScriptRule();
        rule.event = NbtUtil.getEnum(tag, "Event", ScriptEventType.INTERACT);
        rule.name = NbtUtil.getString(tag, "Name", "", 64);
        rule.enabled = NbtUtil.getBool(tag, "Enabled", true);
        rule.interval = NbtUtil.getInt(tag, "Interval", 10, 1, 86400);
        rule.cooldown = NbtUtil.getInt(tag, "Cooldown", 0, 0, 86400);
        rule.conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", 32));
        rule.actions.addAll(NbtUtil.getCompounds(tag, "Actions", 64));
        return rule;
    }

    private static ListTag list(List<CompoundTag> tags) {
        ListTag list = new ListTag();
        for (CompoundTag tag : tags) {
            list.add(tag.copy());
        }
        return list;
    }
}

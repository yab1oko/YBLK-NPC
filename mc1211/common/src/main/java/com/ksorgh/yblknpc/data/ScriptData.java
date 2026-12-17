package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import com.ksorgh.yblknpc.script.ScriptRule;

import java.util.ArrayList;
import java.util.List;

/**
 * The "Scripts" tab: the NPC's rules. {@link #backend} names the script engine; the built-in "rules" engine runs
 * the rules, and {@link #source} is kept for other engines (e.g. a future JavaScript backend).
 */
public final class ScriptData implements SectionData {
    public static final int MAX_RULES = 64;

    public String backend = "rules";
    public String source = "";
    public final List<ScriptRule> rules = new ArrayList<>();

    public ScriptData copy() {
        ScriptData copy = new ScriptData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putString("Backend", backend);
        tag.putString("Source", source);
        ListTag list = new ListTag();
        for (ScriptRule rule : rules) {
            list.add(rule.save());
        }
        tag.put("Rules", list);
    }

    @Override
    public void load(CompoundTag tag) {
        backend = NbtUtil.getString(tag, "Backend", "rules", 32);
        source = NbtUtil.getString(tag, "Source", "", 65536);
        rules.clear();
        for (CompoundTag rule : NbtUtil.getCompounds(tag, "Rules", MAX_RULES)) {
            rules.add(ScriptRule.load(rule));
        }
    }
}

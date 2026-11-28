package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** Per-model authoring data. Only the attacking server advances the cursor or samples randomness. */
public final class AttackAnimations implements SectionData {
    public static final int MAX_ENTRIES = 64;
    public enum Mode { RANDOM, SEQUENTIAL, WEIGHTED, BY_WEAPON_DISTANCE }
    public enum Use { ANY, MELEE, RANGED }
    public static final class Entry {
        public String clip, controller = "";
        public int weight = 1;
        public Use use = Use.ANY;
        public double minDistance, maxDistance = -1;

        public Entry(String clip) { this.clip = clip; }

        boolean matches(boolean ranged, double distance) {
            return (use == Use.ANY || ranged == (use == Use.RANGED))
                    && distance >= minDistance && (maxDistance < 0 || distance <= maxDistance);
        }
    }

    public Mode mode = Mode.RANDOM;
    /** Zero keeps the sequence until a new NPC is loaded. */
    public int resetTicks;
    public final List<Entry> entries = new ArrayList<>();
    /** Imported models are client assets. Keep the detected names with the NPC for server-side Auto. */
    public final List<String> importedAuto = new ArrayList<>();

    public void clear() {
        entries.clear();
        importedAuto.clear();
        mode = Mode.RANDOM;
        resetTicks = 0;
    }

    public Entry choose(List<Entry> choices, RandomSource random, int sequence, boolean ranged, double distance) {
        if (choices.isEmpty()) return null;
        if (choices.size() == 1) return choices.get(0);
        return switch (mode) {
            case SEQUENTIAL -> choices.get(Math.floorMod(sequence, choices.size()));
            case RANDOM -> choices.get(random.nextInt(choices.size()));
            case BY_WEAPON_DISTANCE -> choices.stream().filter(e -> e.matches(ranged, distance)).findFirst().orElse(choices.get(0));
            case WEIGHTED -> {
                int total = choices.stream().mapToInt(e -> e.weight).sum();
                int draw = random.nextInt(total);
                Entry picked = choices.get(0);
                for (Entry entry : choices) {
                    if (draw < entry.weight) { picked = entry; break; }
                    draw -= entry.weight;
                }
                yield picked;
            }
        };
    }

    @Override public void save(CompoundTag tag) {
        NbtUtil.putEnum(tag, "Mode", mode);
        tag.putInt("ResetTicks", resetTicks);
        var list = new ListTag();
        for (var entry : entries) {
            var item = new CompoundTag();
            item.putString("Clip", entry.clip);
            item.putString("Controller", entry.controller);
            item.putInt("Weight", entry.weight);
            NbtUtil.putEnum(item, "Use", entry.use);
            item.putDouble("MinDistance", entry.minDistance);
            item.putDouble("MaxDistance", entry.maxDistance);
            list.add(item);
        }
        tag.put("Entries", list);
        var names = new ListTag();
        for (String clip : importedAuto) names.add(StringTag.valueOf(clip));
        tag.put("ImportedAuto", names);
    }

    @Override public void load(CompoundTag tag) {
        clear();
        mode = NbtUtil.getEnum(tag, "Mode", Mode.RANDOM);
        resetTicks = NbtUtil.getInt(tag, "ResetTicks", 0, 0, 72000);
        for (Tag value : tag.getList("Entries", Tag.TAG_COMPOUND)) {
            if (entries.size() >= MAX_ENTRIES) break;
            var item = (CompoundTag)value;
            String clip = NbtUtil.getString(item, "Clip", "", 256);
            if (clip.isBlank() || clip.equals("-")) continue;
            var entry = new Entry(clip);
            entry.controller = NbtUtil.getString(item, "Controller", "", 256);
            entry.weight = NbtUtil.getInt(item, "Weight", 1, 1, 1000);
            entry.use = NbtUtil.getEnum(item, "Use", Use.ANY);
            entry.minDistance = NbtUtil.getDouble(item, "MinDistance", 0, 0, 1024);
            entry.maxDistance = NbtUtil.getDouble(item, "MaxDistance", -1, -1, 1024);
            entries.add(entry);
        }
        for (Tag value : tag.getList("ImportedAuto", Tag.TAG_STRING)) {
            String name = value.getAsString();
            if (importedAuto.size() >= 512) break;
            if (!name.isBlank() && name.length() <= 256 && !importedAuto.contains(name)) importedAuto.add(name);
        }
    }
}

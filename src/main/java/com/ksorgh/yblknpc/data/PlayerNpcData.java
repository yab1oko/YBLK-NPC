package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Everything the mod remembers about one player: reputation, flags and variables for scripts and dialogs,
 * quest progress, read dialogs, bank storage and money. Attached to players as a capability, copied over on
 * death and partly mirrored to the owning client.
 */
public final class PlayerNpcData {
    public static final Capability<PlayerNpcData> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
    });
    public static final int MAX_FLAGS = 1024;
    public static final int MAX_VARIABLES = 1024;

    private final Map<String, Integer> reputation = new HashMap<>();
    private final Set<String> flags = new HashSet<>();
    private final Map<String, Double> variables = new LinkedHashMap<>();
    private final Set<String> readDialogs = new HashSet<>();
    private final CompoundTag quests = new CompoundTag();
    private final Map<String, ListTag> banks = new HashMap<>();
    private long money;
    private String trackedQuest = "";
    /** Factions the player has met (talked to one of their NPCs, or gained or lost reputation with them). */
    private final Set<String> knownFactions = new LinkedHashSet<>();
    /** Whether the tracked quest is shown on the screen. */
    private boolean questHud = true;
    /** When this player last received something from each resource giver (by NPC UUID). */
    private final CompoundTag gifts = new CompoundTag();
    private boolean dirty;

    /** The data of a player; a detached empty instance if the capability is missing (should not happen). */
    public static PlayerNpcData get(Player player) {
        return player.getCapability(CAPABILITY).orElseGet(PlayerNpcData::new);
    }

    // ---- reputation ----------------------------------------------------------------------------------------

    public boolean hasReputation(String faction) {
        return reputation.containsKey(faction);
    }

    public int reputation(String faction, int fallback) {
        return reputation.getOrDefault(faction, fallback);
    }

    public void setReputation(String faction, int value) {
        reputation.put(faction, value);
        knownFactions.add(faction);
        dirty = true;
    }

    public void clearReputation(String faction) {
        reputation.remove(faction);
        dirty = true;
    }

    public Map<String, Integer> reputations() {
        return Collections.unmodifiableMap(reputation);
    }

    // ---- flags and variables -------------------------------------------------------------------------------

    public boolean hasFlag(String flag) {
        return flags.contains(flag);
    }

    public void setFlag(String flag, boolean value) {
        boolean changed = value ? flags.size() < MAX_FLAGS && flags.add(flag) : flags.remove(flag);
        dirty |= changed;
    }

    public Set<String> flags() {
        return Collections.unmodifiableSet(flags);
    }

    public double variable(String name) {
        return variables.getOrDefault(name, 0.0);
    }

    public void setVariable(String name, double value) {
        if (variables.containsKey(name) || variables.size() < MAX_VARIABLES) {
            variables.put(name, value);
            dirty = true;
        }
    }

    public Map<String, Double> variables() {
        return Collections.unmodifiableMap(variables);
    }

    // ---- dialogs, quests, banks, money -------------------------------------------------------------------------

    public boolean hasRead(String dialogId) {
        return readDialogs.contains(dialogId);
    }

    public void markRead(String dialogId) {
        dirty |= readDialogs.add(dialogId);
    }

    /** Quest progress is owned by the quest system and kept here as raw NBT keyed by quest id. */
    public CompoundTag quests() {
        return quests;
    }

    /** The quest shown on the HUD; empty for none. */
    public String trackedQuest() {
        return trackedQuest;
    }

    public void setTrackedQuest(String id) {
        dirty |= !trackedQuest.equals(id);
        trackedQuest = id;
    }

    public Set<String> knownFactions() {
        return Collections.unmodifiableSet(knownFactions);
    }

    /** Remembers a faction the player came across. */
    public void meetFaction(String faction) {
        dirty |= knownFactions.add(faction);
    }

    public boolean questHud() {
        return questHud;
    }

    public void setQuestHud(boolean questHud) {
        dirty |= this.questHud != questHud;
        this.questHud = questHud;
    }

    /** Raw per-giver records of the resource giver role, keyed by the NPC's UUID. */
    public CompoundTag gifts() {
        return gifts;
    }

    public ListTag bank(String bankId) {
        return banks.computeIfAbsent(bankId, id -> new ListTag());
    }

    public void setBank(String bankId, ListTag items) {
        banks.put(bankId, items);
        dirty = true;
    }

    public long money() {
        return money;
    }

    public void setMoney(long money) {
        this.money = Math.max(0, money);
        dirty = true;
    }

    // ---- persistence and sync --------------------------------------------------------------------------------

    public void markDirty() {
        dirty = true;
    }

    /** Whether the client copy is outdated; cleared by the sync. */
    public boolean consumeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        CompoundTag rep = new CompoundTag();
        reputation.forEach(rep::putInt);
        tag.put("Reputation", rep);
        tag.put("Flags", NbtUtil.strings(flags));
        CompoundTag vars = new CompoundTag();
        variables.forEach(vars::putDouble);
        tag.put("Variables", vars);
        tag.put("ReadDialogs", NbtUtil.strings(readDialogs));
        tag.put("Quests", quests.copy());
        CompoundTag bankTag = new CompoundTag();
        banks.forEach(bankTag::put);
        tag.put("Banks", bankTag);
        tag.putLong("Money", money);
        tag.putString("TrackedQuest", trackedQuest);
        tag.put("KnownFactions", NbtUtil.strings(knownFactions));
        tag.putBoolean("QuestHud", questHud);
        tag.put("Gifts", gifts.copy());
        return tag;
    }

    public void load(CompoundTag tag) {
        reputation.clear();
        CompoundTag rep = tag.getCompound("Reputation");
        for (String key : rep.getAllKeys()) {
            reputation.put(key, rep.getInt(key));
        }
        flags.clear();
        flags.addAll(NbtUtil.getStrings(tag, "Flags", MAX_FLAGS, 128));
        variables.clear();
        CompoundTag vars = tag.getCompound("Variables");
        for (String key : vars.getAllKeys()) {
            variables.put(key, vars.getDouble(key));
        }
        readDialogs.clear();
        ListTag read = tag.getList("ReadDialogs", Tag.TAG_STRING);
        for (int i = 0; i < read.size(); i++) {
            readDialogs.add(read.getString(i));
        }
        for (String key : Set.copyOf(quests.getAllKeys())) {
            quests.remove(key);
        }
        quests.merge(tag.getCompound("Quests"));
        banks.clear();
        CompoundTag bankTag = tag.getCompound("Banks");
        for (String key : bankTag.getAllKeys()) {
            banks.put(key, bankTag.getList(key, Tag.TAG_COMPOUND));
        }
        money = Math.max(0, tag.getLong("Money"));
        trackedQuest = NbtUtil.getString(tag, "TrackedQuest", "", 64);
        knownFactions.clear();
        knownFactions.addAll(NbtUtil.getStrings(tag, "KnownFactions", 256, 64));
        // Players from before the list still know the factions they have reputation with.
        knownFactions.addAll(reputation.keySet());
        questHud = NbtUtil.getBool(tag, "QuestHud", true);
        for (String key : Set.copyOf(gifts.getAllKeys())) {
            gifts.remove(key);
        }
        gifts.merge(tag.getCompound("Gifts"));
        dirty = true;
    }

    public void copyFrom(PlayerNpcData other) {
        load(other.save());
    }

    /** What the client needs: reputation, flags and variables (for UI), quests and money. Bank items stay server-side. */
    public CompoundTag clientTag() {
        CompoundTag tag = save();
        tag.remove("Banks");
        tag.remove("Gifts");
        return tag;
    }
}

package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.api.role.RoleSettings;
import com.ksorgh.yblknpc.api.role.RoleType;
import com.ksorgh.yblknpc.role.RoleTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The "Role" tab: the NPC's job. Trading and quest giving have their own tabs and work with any role.
 * {@link #hiredBy} and {@link #release} only travel between the editor and the server and are never stored.
 * Built-in roles keep their settings in the fields below; addon roles keep theirs in {@code Addon}, by role id.
 */
public final class RoleData implements SectionData {
    public static final int MAX_DESTINATIONS = 24;
    private static final int MAX_ADDON_ROLES = 32;

    public static final class Destination {
        public String name = "";
        public double x;
        public double y = 64;
        public double z;
        public float yaw;
        public String dimension = "minecraft:overworld";
        public long price;

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Name", name);
            tag.putDouble("X", x);
            tag.putDouble("Y", y);
            tag.putDouble("Z", z);
            tag.putFloat("Yaw", yaw);
            tag.putString("Dimension", dimension);
            tag.putLong("Price", price);
            return tag;
        }

        public static Destination load(CompoundTag tag) {
            Destination destination = new Destination();
            destination.name = NbtUtil.getString(tag, "Name", "", 64);
            destination.x = NbtUtil.getDouble(tag, "X", 0, -3.0E7, 3.0E7);
            destination.y = NbtUtil.getDouble(tag, "Y", 64, -2048, 2048);
            destination.z = NbtUtil.getDouble(tag, "Z", 0, -3.0E7, 3.0E7);
            destination.yaw = NbtUtil.getFloat(tag, "Yaw", 0, -360, 360);
            destination.dimension = NbtUtil.getString(tag, "Dimension", "minecraft:overworld", 128);
            destination.price = Math.max(0, tag.getLong("Price"));
            return destination;
        }
    }

    public RoleType<?> type = RoleTypes.NONE;

    // Bank: NPCs with the same bank id open the same storage of each player.
    public String bankId = "default";
    public int bankRows = 3;

    // Follower / mercenary.
    public ItemStack hireItem = ItemStack.EMPTY;
    public long hirePrice;
    public String recruitTab = "", recruitFaction = "";
    public int recruitOwnerLimit = 8, recruitTotalLimit = 16, recruitCooldown = 100, recruitDaily, recruitReputation;
    /** Length of one hire in real minutes; 0 = until dismissed. */
    public int hireMinutes = 60;
    public boolean hireTeleport = true;
    public double formationSpacing = 2.5;

    // Transporter.
    public final List<Destination> destinations = new ArrayList<>();

    // Guard (also used by hired followers ordered to guard).
    public float guardRadius = 16.0F;
    public boolean guardMonsters = true;
    public boolean guardPlayers = true;

    // Healer.
    public float healRadius = 8.0F;
    public float healAmount = 2.0F;
    public int healInterval = 5;
    public boolean healPlayers = true;
    public boolean healAllies = true;
    public boolean cureEffects;

    // Bard.
    public String song = "minecraft:music_disc.cat";
    public int songLength = 185;
    public float bardRadius = 24.0F;
    public boolean notes = true;

    // Resource giver.
    public final ResourceGiverData giver = new ResourceGiverData();

    public String hiredBy = "";
    public boolean release;

    /** Stored settings of addon roles by role id, kept while another role is chosen (like the built-in fields). */
    private final Map<String, CompoundTag> addonSettings = new TreeMap<>();
    /** Settings objects handed out by {@link #settings}, written back on save. */
    private final Map<String, RoleSettings> liveSettings = new HashMap<>();

    /** The settings of an addon role (its defaults if this NPC never had the role). */
    @SuppressWarnings("unchecked")
    public <S extends RoleSettings> S settings(RoleType<S> role) {
        String key = role.id().toString();
        RoleSettings live = liveSettings.get(key);
        if (live == null) {
            live = role.createSettings();
            live.load(addonSettings.getOrDefault(key, new CompoundTag()).copy());
            liveSettings.put(key, live);
        }
        return (S) live;
    }

    public RoleData copy() {
        RoleData copy = new RoleData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putString("Type", type.storedName());
        tag.putString("BankId", bankId);
        tag.putInt("BankRows", bankRows);
        NbtUtil.putItem(tag, "HireItem", hireItem);
        tag.putInt("recruitOwnerLimit", recruitOwnerLimit);
        tag.putInt("recruitTotalLimit", recruitTotalLimit);
        tag.putInt("recruitCooldown", recruitCooldown);
        tag.putInt("recruitDaily", recruitDaily);
        tag.putInt("recruitReputation", recruitReputation);
        tag.putString("RecruitTab", recruitTab);
        tag.putString("RecruitFaction", recruitFaction);
        tag.putLong("HirePrice", hirePrice);
        tag.putInt("HireMinutes", hireMinutes);
        tag.putBoolean("HireTeleport",hireTeleport);tag.putDouble("FormationSpacing",formationSpacing);
        ListTag list = new ListTag();
        destinations.forEach(destination -> list.add(destination.save()));
        tag.put("Destinations", list);
        tag.putFloat("GuardRadius", guardRadius);
        tag.putBoolean("GuardMonsters", guardMonsters);
        tag.putBoolean("GuardPlayers", guardPlayers);
        tag.putFloat("HealRadius", healRadius);
        tag.putFloat("HealAmount", healAmount);
        tag.putInt("HealInterval", healInterval);
        tag.putBoolean("HealPlayers", healPlayers);
        tag.putBoolean("HealAllies", healAllies);
        tag.putBoolean("CureEffects", cureEffects);
        tag.putString("Song", song);
        tag.putInt("SongLength", songLength);
        tag.putFloat("BardRadius", bardRadius);
        tag.putBoolean("Notes", notes);
        tag.put("Giver", giver.save());
        if (!hiredBy.isEmpty()) {
            tag.putString("HiredBy", hiredBy);
        }
        if (release) {
            tag.putBoolean("Release", true);
        }
        liveSettings.forEach((key, settings) -> {
            CompoundTag stored = new CompoundTag();
            settings.save(stored);
            addonSettings.put(key, stored);
        });
        if (!addonSettings.isEmpty()) {
            CompoundTag addon = new CompoundTag();
            addonSettings.forEach((key, stored) -> addon.put(key, stored.copy()));
            tag.put("Addon", addon);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        type = RoleTypes.byStoredName(NbtUtil.getString(tag, "Type", "", 128));
        bankId = NbtUtil.getString(tag, "BankId", "default", 64);
        if (bankId.isBlank()) {
            bankId = "default";
        }
        bankRows = NbtUtil.getInt(tag, "BankRows", 3, 1, 6);
        hireItem = NbtUtil.getItem(tag, "HireItem");
        recruitOwnerLimit = NbtUtil.getInt(tag, "recruitOwnerLimit", 8, 1, 1024);
        recruitTotalLimit = NbtUtil.getInt(tag, "recruitTotalLimit", 16, 0, 1024);
        recruitCooldown = NbtUtil.getInt(tag, "recruitCooldown", 100, 0, 72000);
        recruitDaily = NbtUtil.getInt(tag, "recruitDaily", 0, 0, 1024);
        recruitReputation = NbtUtil.getInt(tag, "recruitReputation", 0, -100000, 100000);
        recruitTab = NbtUtil.getString(tag, "RecruitTab", "", 32);
        recruitFaction = NbtUtil.getString(tag, "RecruitFaction", "", 64);
        hirePrice = Math.max(0, tag.getLong("HirePrice"));
        hireMinutes = NbtUtil.getInt(tag, "HireMinutes", 60, 0, 525600);
        hireTeleport=NbtUtil.getBool(tag,"HireTeleport",true);formationSpacing=NbtUtil.getDouble(tag,"FormationSpacing",2.5,1,8);
        destinations.clear();
        for (CompoundTag destination : NbtUtil.getCompounds(tag, "Destinations", MAX_DESTINATIONS)) {
            destinations.add(Destination.load(destination));
        }
        guardRadius = NbtUtil.getFloat(tag, "GuardRadius", 16.0F, 2.0F, 64.0F);
        guardMonsters = NbtUtil.getBool(tag, "GuardMonsters", true);
        guardPlayers = NbtUtil.getBool(tag, "GuardPlayers", true);
        healRadius = NbtUtil.getFloat(tag, "HealRadius", 8.0F, 1.0F, 32.0F);
        healAmount = NbtUtil.getFloat(tag, "HealAmount", 2.0F, 0.5F, 100.0F);
        healInterval = NbtUtil.getInt(tag, "HealInterval", 5, 1, 600);
        healPlayers = NbtUtil.getBool(tag, "HealPlayers", true);
        healAllies = NbtUtil.getBool(tag, "HealAllies", true);
        cureEffects = NbtUtil.getBool(tag, "CureEffects", false);
        song = NbtUtil.getString(tag, "Song", "minecraft:music_disc.cat", 128);
        songLength = NbtUtil.getInt(tag, "SongLength", 185, 1, 3600);
        bardRadius = NbtUtil.getFloat(tag, "BardRadius", 24.0F, 4.0F, 96.0F);
        notes = NbtUtil.getBool(tag, "Notes", true);
        giver.load(tag.getCompound("Giver"));
        hiredBy = NbtUtil.getString(tag, "HiredBy", "", 64);
        release = NbtUtil.getBool(tag, "Release", false);
        addonSettings.clear();
        liveSettings.clear();
        CompoundTag addon = tag.getCompound("Addon");
        for (String key : addon.getAllKeys()) {
            if (addonSettings.size() < MAX_ADDON_ROLES && key.length() <= 128 && addon.contains(key, Tag.TAG_COMPOUND)) {
                addonSettings.put(key, addon.getCompound(key).copy());
            }
        }
    }
}

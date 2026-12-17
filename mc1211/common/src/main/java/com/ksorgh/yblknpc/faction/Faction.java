package com.ksorgh.yblknpc.faction;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * A faction NPCs can belong to. Players have a reputation with every faction; NPCs attack players whose
 * reputation tier is at or below {@link #hostileTier}, and NPCs of enemy factions fight each other.
 */
public final class Faction {
    public static final String NEUTRAL = "neutral";
    public static final String HOSTILE = "hostile";
    public static final String FRIENDLY = "friendly";

    private final String id;
    public String name;
    public int color;
    public int defaultReputation;
    public int entityKillReputation;
    public boolean entityKillAffectRelated;
    /** Players at or below this tier are attacked; null means never. */
    @Nullable
    public ReputationTier hostileTier = ReputationTier.HATED;
    @Nullable public ReputationTier peacefulTier;
    @Nullable public ReputationRules.Kills killTable;
    @Nullable public int[] thresholds;
    private final Map<ReputationTier, ReputationRules.Bonus> bonuses = new java.util.EnumMap<>(ReputationTier.class);
    public boolean builtin;

    public ReputationRules.Bonus bonus(ReputationTier tier) {
        return bonuses.computeIfAbsent(tier, ignored -> new ReputationRules.Bonus());
    }

    public boolean hasGuardBonus() {
        return bonuses.values().stream().anyMatch(bonus -> bonus.guard);
    }

    public boolean hasEffects() {
        return bonuses.values().stream().anyMatch(bonus -> bonus.effect);
    }

    public ReputationRules.Kills kills(ReputationRules world) {
        if (killTable != null) return killTable;
        // Older integrations directly configure the assigned-entity fields.
        if (entityKillReputation != 0 || entityKillAffectRelated)
            return ReputationRules.Kills.legacy(entityKillReputation, entityKillAffectRelated);
        return world.kills;
    }

    public int[] thresholds(ReputationRules world) {
        return thresholds == null ? world.thresholds() : thresholds;
    }

    private final Map<String, Relation> relations = new LinkedHashMap<>();

    public Faction(String id, String name, int color) {
        this.id = id;
        this.name = name;
        this.color = color;
    }

    public String id() {
        return id;
    }

    /** Built-in factions are named by translation so they appear in each player's language. */
    public Component displayName() {
        if (builtin && name.equals(defaultName(id))) {
            return com.ksorgh.yblknpc.util.Lang.gui("faction.builtin." + id);
        }
        return Component.literal(name);
    }

    public Relation relationTo(String other) {
        if (other.equals(id)) {
            return Relation.ALLY;
        }
        return relations.getOrDefault(other, Relation.NEUTRAL);
    }

    public void setRelation(String other, Relation relation) {
        if (other.equals(id)) {
            return;
        }
        if (relation == Relation.NEUTRAL) {
            relations.remove(other);
        } else {
            relations.put(other, relation);
        }
    }

    public void removeRelation(String other) {
        relations.remove(other);
    }

    public Map<String, Relation> relations() {
        return relations;
    }

    public boolean isHostileTo(ReputationTier tier) {
        return (peacefulTier == null || tier.ordinal() < peacefulTier.ordinal())
                && hostileTier != null && tier.ordinal() <= hostileTier.ordinal();
    }

    public static String defaultName(String id) {
        return switch (id) {
            case NEUTRAL -> "Neutral";
            case HOSTILE -> "Hostile";
            case FRIENDLY -> "Friendly";
            default -> id;
        };
    }

    /**
     * Command-friendly id derived from a display name: ASCII letters, digits and underscores. Names without any
     * (e.g. Cyrillic only) get an id from their hash, so every faction can still be typed in commands.
     */
    public static String idFromName(String name) {
        String id = transliterate(name.trim().toLowerCase(Locale.ROOT)).replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
        if (id.isEmpty() && !name.isBlank()) {
            id = "faction_" + Integer.toHexString(name.trim().hashCode() & 0xFFFFFF);
        }
        return id.length() > 32 ? id.substring(0, 32) : id;
    }

    private static final String CYRILLIC = "абвгдеёжзийклмнопрстуфхцчшщъыьэюяіїєґ";
    private static final String[] LATIN = {"a", "b", "v", "g", "d", "e", "e", "zh", "z", "i", "y", "k", "l", "m", "n", "o", "p",
            "r", "s", "t", "u", "f", "kh", "ts", "ch", "sh", "shch", "", "y", "", "e", "yu", "ya", "i", "yi", "ye", "g"};

    /** Cyrillic names still get readable ids, e.g. "Королевская стража" becomes korolevskaya_strazha. */
    private static String transliterate(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            int index = CYRILLIC.indexOf(c);
            out.append(index >= 0 ? LATIN[index] : String.valueOf(c));
        }
        return out.toString();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id);
        tag.putString("Name", name);
        tag.putInt("Color", color);
        tag.putInt("DefaultReputation", defaultReputation);
        tag.putInt("EntityKillReputation", entityKillReputation);
        tag.putBoolean("EntityKillAffectRelated", entityKillAffectRelated);
        tag.putString("HostileTier", hostileTier != null ? hostileTier.id() : "never");
        tag.putBoolean("Builtin", builtin);
        tag.putString("PeacefulTier", peacefulTier == null ? "never" : peacefulTier.id());
        if (killTable != null || entityKillReputation != 0 || entityKillAffectRelated) {
            var table = killTable != null ? killTable : ReputationRules.Kills.legacy(entityKillReputation, entityKillAffectRelated);
            tag.put("KillTable", table.save());
        }
        if (thresholds != null) tag.putIntArray("Thresholds", thresholds);
        CompoundTag tiers = new CompoundTag();
        bonuses.forEach((tier, value) -> tiers.put(tier.id(), value.save()));
        tag.put("TierBonuses", tiers);
        CompoundTag rel = new CompoundTag();
        relations.forEach((other, relation) -> rel.putString(other, relation.getSerializedName()));
        tag.put("Relations", rel);
        return tag;
    }

    @Nullable
    public static Faction load(CompoundTag tag) {
        String id = NbtUtil.getString(tag, "Id", "", 32);
        if (id.isEmpty()) {
            return null;
        }
        Faction faction = new Faction(id, NbtUtil.getString(tag, "Name", id, 48), NbtUtil.getInt(tag, "Color", 0xAAAAAA, 0, 0xFFFFFF));
        faction.loadSettings(tag);
        faction.builtin = tag.getBoolean("Builtin");
        return faction;
    }

    /** Applies editable fields from an edited copy (used by the faction manager screen). */
    public void loadSettings(CompoundTag tag) {
        name = NbtUtil.getString(tag, "Name", name, 48);
        if (name.isBlank()) {
            name = defaultName(id);
        }
        color = NbtUtil.getInt(tag, "Color", color, 0, 0xFFFFFF);
        defaultReputation = NbtUtil.getInt(tag, "DefaultReputation", 0, ReputationRules.MIN, ReputationRules.MAX);
        entityKillReputation = NbtUtil.getInt(tag,"EntityKillReputation",0,ReputationRules.MIN,ReputationRules.MAX);
        entityKillAffectRelated = tag.getBoolean("EntityKillAffectRelated");
        String hostile = tag.getString("HostileTier");
        hostileTier = hostile.equals("never") ? null : ReputationTier.byName(hostile, ReputationTier.HATED);
        peacefulTier = ReputationTier.byName(tag.getString("PeacefulTier"), null);
        killTable = tag.contains("KillTable", 10) ? ReputationRules.Kills.read(tag.getCompound("KillTable")) : null;
        thresholds = ReputationRules.readThresholds(tag);
        bonuses.clear();
        CompoundTag tiers = tag.getCompound("TierBonuses");
        for (ReputationTier tier : ReputationTier.values()) {
            if (tiers.contains(tier.id(), 10)) bonuses.put(tier, ReputationRules.Bonus.read(tiers.getCompound(tier.id())));
        }
        relations.clear();
        CompoundTag rel = tag.getCompound("Relations");
        for (String other : rel.getAllKeys()) {
            setRelation(other, Relation.byName(rel.getString(other)));
        }
    }
}

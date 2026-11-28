package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import com.ksorgh.yblknpc.faction.Faction;

/** The "Faction" tab: which faction the NPC belongs to and what killing it costs. */
public final class FactionData implements SectionData {
    public String faction = Faction.NEUTRAL;
    public boolean overrideKill;
    /** Older scripts and integrations may still write the two former fields directly. */
    public boolean customKill() {
        return overrideKill || killReputation != -25 || !affectRelated;
    }
    /** Individual reputation change with this NPC's faction. */
    public int killReputation = -25;
    /** Allies of the faction lose half as much, enemies gain half as much. */
    public boolean affectRelated = true;

    public FactionData copy() {
        FactionData copy = new FactionData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putString("Faction", faction);
        tag.putBoolean("OverrideKill", customKill());
        tag.putInt("KillReputation", killReputation);
        tag.putBoolean("AffectRelated", affectRelated);
    }

    @Override
    public void load(CompoundTag tag) {
        faction = NbtUtil.getString(tag, "Faction", Faction.NEUTRAL, 32);
        if (faction.isBlank()) {
            faction = Faction.NEUTRAL;
        }
        killReputation = NbtUtil.getInt(tag, "KillReputation", -25, -1000, 1000);
        affectRelated = NbtUtil.getBool(tag, "AffectRelated", true);
        overrideKill = NbtUtil.getBool(tag, "OverrideKill", killReputation != -25 || !affectRelated);
    }
}

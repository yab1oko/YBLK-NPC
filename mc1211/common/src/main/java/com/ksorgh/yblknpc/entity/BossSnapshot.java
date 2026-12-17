package com.ksorgh.yblknpc.entity;

import net.minecraft.nbt.*;

public final class BossSnapshot {
    public static void resetSavedEncounter(CompoundTag tag){restoreBaseline(tag,tag.getCompound(NpcEntity.TAG_NPC).getCompound("BossState").getCompound("Baseline"));}
    static void restoreBaseline(CompoundTag tag,CompoundTag baseline){
        var data=tag.getCompound(NpcEntity.TAG_NPC);data.remove("BossState");if(baseline.isEmpty())return;
        var attributes=tag.getList("Attributes",Tag.TAG_COMPOUND);var values=baseline.getCompound("Attributes");for(var value:attributes){var row=(CompoundTag)value;String id=row.getString("Name");if(values.contains(id))row.putDouble("Base",values.getDouble(id));}
        data.put("Combat",baseline.getCompound("Combat").copy());data.getCompound("Appearance").put("ModelAnimations",baseline.getCompound("Animations").copy());
    }
}

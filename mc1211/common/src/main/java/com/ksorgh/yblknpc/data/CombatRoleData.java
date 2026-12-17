package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;

/** Combat archetypes are independent of the NPC's economic/dialog job. */
public final class CombatRoleData implements SectionData {
    public enum Kind { NONE, TANK, HEALER, MAGE, RANGED, MELEE }
    public Kind kind=Kind.NONE;
    public double distance=4,armorBonus,tauntRadius=12,healThreshold=.6,healAmount=6,projectilePower=6;
    public int tauntCooldown=100,healCooldown=60,projectileCooldown=40;
    public boolean shield=true;
    public String effect="minecraft:slowness";
    public void preset(Kind value){kind=value;armorBonus=value==Kind.TANK?12:0;distance=switch(value){case TANK,MELEE->1.8;case HEALER,MAGE->10;case RANGED->8;default->4;};tauntRadius=12;tauntCooldown=100;healThreshold=.6;healAmount=6;healCooldown=60;projectilePower=6;projectileCooldown=40;shield=true;effect="minecraft:slowness";}
    @Override public void save(CompoundTag tag){NbtUtil.putEnum(tag,"Kind",kind);tag.putDouble("Distance",distance);tag.putDouble("ArmorBonus",armorBonus);tag.putDouble("TauntRadius",tauntRadius);tag.putInt("TauntCooldown",tauntCooldown);tag.putDouble("HealThreshold",healThreshold);tag.putDouble("HealAmount",healAmount);tag.putInt("HealCooldown",healCooldown);tag.putDouble("ProjectilePower",projectilePower);tag.putInt("ProjectileCooldown",projectileCooldown);tag.putBoolean("Shield",shield);tag.putString("Effect",effect);}
    @Override public void load(CompoundTag tag){kind=NbtUtil.getEnum(tag,"Kind",Kind.NONE);distance=NbtUtil.getDouble(tag,"Distance",4,.5,32);armorBonus=NbtUtil.getDouble(tag,"ArmorBonus",0,0,30);tauntRadius=NbtUtil.getDouble(tag,"TauntRadius",12,1,32);tauntCooldown=NbtUtil.getInt(tag,"TauntCooldown",100,20,1200);healThreshold=NbtUtil.getDouble(tag,"HealThreshold",.6,.05,1);healAmount=NbtUtil.getDouble(tag,"HealAmount",6,.5,1000);healCooldown=NbtUtil.getInt(tag,"HealCooldown",60,5,1200);projectilePower=NbtUtil.getDouble(tag,"ProjectilePower",6,.1,1000);projectileCooldown=NbtUtil.getInt(tag,"ProjectileCooldown",40,5,1200);shield=NbtUtil.getBool(tag,"Shield",true);effect=NbtUtil.getString(tag,"Effect","minecraft:slowness",128);}
}

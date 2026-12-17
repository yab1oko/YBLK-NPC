package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;

/** Personal memories and optional environmental reactions, separate from faction reputation. */
public final class PersonalityData implements SectionData {
    public boolean memory=true,callForHelp=true,rainCover,nightTorches,warnWeapons;
    public double fadeDays=7,helpRadius;
    public String friendlyGreeting="",neutralGreeting="",hostileGreeting="",weaponWarning="";
    @Override public void save(CompoundTag tag){tag.putBoolean("Memory",memory);tag.putDouble("FadeDays",fadeDays);tag.putBoolean("CallForHelp",callForHelp);tag.putDouble("HelpRadius",helpRadius);tag.putBoolean("RainCover",rainCover);tag.putBoolean("NightTorches",nightTorches);tag.putBoolean("WarnWeapons",warnWeapons);tag.putString("FriendlyGreeting",friendlyGreeting);tag.putString("NeutralGreeting",neutralGreeting);tag.putString("HostileGreeting",hostileGreeting);tag.putString("WeaponWarning",weaponWarning);}
    @Override public void load(CompoundTag tag){memory=NbtUtil.getBool(tag,"Memory",true);fadeDays=NbtUtil.getDouble(tag,"FadeDays",7,0,3650);callForHelp=NbtUtil.getBool(tag,"CallForHelp",true);helpRadius=NbtUtil.getDouble(tag,"HelpRadius",0,0,64);rainCover=tag.getBoolean("RainCover");nightTorches=tag.getBoolean("NightTorches");warnWeapons=tag.getBoolean("WarnWeapons");friendlyGreeting=NbtUtil.getString(tag,"FriendlyGreeting","",512);neutralGreeting=NbtUtil.getString(tag,"NeutralGreeting","",512);hostileGreeting=NbtUtil.getString(tag,"HostileGreeting","",512);weaponWarning=NbtUtil.getString(tag,"WeaponWarning","",512);}
}

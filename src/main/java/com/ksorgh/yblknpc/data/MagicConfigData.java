package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.*;
import java.util.*;

/** Dependency-free settings survive temporarily removing Iron's Spells. */
public final class MagicConfigData implements SectionData {
    public enum Source { MANUAL, SCROLLS, SPELLBOOK }
    public enum Purpose { AUTO, ATTACK, DEFENSE, HEAL_SELF, HEAL_ALLIES, MOVEMENT }
    public boolean enabled,consumeScrolls=true,avoidAllies=true;
    public double maxMana=100,regeneration=5,cooldownMultiplier=1,spellPower=1;
    public Source source=Source.MANUAL;
    public int bookSlot;
    public final List<Spell> spells=new ArrayList<>();
    @Override public void save(CompoundTag tag){tag.putBoolean("Enabled",enabled);tag.putBoolean("ConsumeScrolls",consumeScrolls);tag.putBoolean("AvoidAllies",avoidAllies);tag.putDouble("MaxMana",maxMana);tag.putDouble("Regeneration",regeneration);tag.putDouble("CooldownMultiplier",cooldownMultiplier);tag.putDouble("SpellPower",spellPower);NbtUtil.putEnum(tag,"Source",source);tag.putInt("BookSlot",bookSlot);var list=new ListTag();spells.forEach(s->list.add(s.toTag()));tag.put("Spells",list);}
    @Override public void load(CompoundTag tag){enabled=tag.getBoolean("Enabled");consumeScrolls=NbtUtil.getBool(tag,"ConsumeScrolls",true);avoidAllies=NbtUtil.getBool(tag,"AvoidAllies",true);maxMana=NbtUtil.getDouble(tag,"MaxMana",100,0,1_000_000);regeneration=NbtUtil.getDouble(tag,"Regeneration",5,0,10000);cooldownMultiplier=NbtUtil.getDouble(tag,"CooldownMultiplier",1,.05,100);spellPower=NbtUtil.getDouble(tag,"SpellPower",1,.05,100);source=NbtUtil.getEnum(tag,"Source",Source.MANUAL);bookSlot=NbtUtil.getInt(tag,"BookSlot",0,0,53);spells.clear();for(var row:NbtUtil.getCompounds(tag,"Spells",64)){var spell=new Spell();spell.load(row);if(!spell.id.isBlank())spells.add(spell);}}
    public static final class Spell implements SectionData {
        public String id="irons_spellbooks:firebolt";public int level=1;public double minRange,maxRange=24;public Purpose purpose=Purpose.AUTO;
        @Override public void save(CompoundTag tag){tag.putString("Id",id);tag.putInt("Level",level);tag.putDouble("MinRange",minRange);tag.putDouble("MaxRange",maxRange);NbtUtil.putEnum(tag,"Purpose",purpose);}
        @Override public void load(CompoundTag tag){id=NbtUtil.getString(tag,"Id","",128);level=NbtUtil.getInt(tag,"Level",1,1,100);minRange=NbtUtil.getDouble(tag,"MinRange",0,0,64);maxRange=NbtUtil.getDouble(tag,"MaxRange",24,minRange,64);purpose=NbtUtil.getEnum(tag,"Purpose",Purpose.AUTO);}
    }
}

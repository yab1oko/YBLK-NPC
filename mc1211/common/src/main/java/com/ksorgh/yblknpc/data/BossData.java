package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.*;
import net.minecraft.world.BossEvent;
import java.util.*;

/** Encounter configuration; fired phases and viewers are runtime state, never shared by templates. */
public final class BossData implements SectionData {
    public static final int MAX_PHASES=16;
    public boolean enabled;
    public String name="",music="";
    public BossEvent.BossBarColor color=BossEvent.BossBarColor.RED;
    public BossEvent.BossBarOverlay style=BossEvent.BossBarOverlay.PROGRESS;
    public int musicTicks=2400;
    public final List<Phase> phases=new ArrayList<>();
    @Override public void save(CompoundTag tag){tag.putBoolean("Enabled",enabled);tag.putString("Name",name);tag.putString("Music",music);tag.putInt("MusicTicks",musicTicks);NbtUtil.putEnum(tag,"Color",color);NbtUtil.putEnum(tag,"Style",style);var list=new ListTag();phases.forEach(p->list.add(p.toTag()));tag.put("Phases",list);}
    @Override public void load(CompoundTag tag){enabled=tag.getBoolean("Enabled");name=NbtUtil.getString(tag,"Name","",256);music=NbtUtil.getString(tag,"Music","",128);musicTicks=NbtUtil.getInt(tag,"MusicTicks",2400,20,72000);color=NbtUtil.getEnum(tag,"Color",BossEvent.BossBarColor.RED);style=NbtUtil.getEnum(tag,"Style",BossEvent.BossBarOverlay.PROGRESS);phases.clear();for(var value:tag.getList("Phases",Tag.TAG_COMPOUND)){if(phases.size()>=MAX_PHASES)break;var phase=new Phase();phase.load((CompoundTag)value);if(phases.stream().anyMatch(p->p.id.equals(phase.id)))phase.id=UUID.randomUUID();phases.add(phase);}}
    public static final class Phase implements SectionData {
        public UUID id=UUID.randomUUID();
        public double threshold=50,maxHealth,attackDamage=-1,armor=-1,movementSpeed=-1,attackSpeed=-1,projectilePower=-1;
        public int attackTicks=-1,hitTick=-1,minionCount;
        public boolean changeRole;
        public CombatRoleData.Kind role=CombatRoleData.Kind.MELEE;
        public String minion="minecraft:zombie",line="",sound="",music="";
        public final EnumMap<ModelAnimationData.State,String> animations=new EnumMap<>(ModelAnimationData.State.class);
        @Override public void save(CompoundTag tag){tag.putUUID("Id",id);tag.putDouble("Threshold",threshold);tag.putDouble("MaxHealth",maxHealth);tag.putDouble("AttackDamage",attackDamage);tag.putDouble("Armor",armor);tag.putDouble("MovementSpeed",movementSpeed);tag.putDouble("AttackSpeed",attackSpeed);tag.putDouble("ProjectilePower",projectilePower);tag.putInt("AttackTicks",attackTicks);tag.putInt("HitTick",hitTick);tag.putBoolean("ChangeRole",changeRole);NbtUtil.putEnum(tag,"Role",role);tag.putString("Minion",minion);tag.putInt("MinionCount",minionCount);tag.putString("Line",line);tag.putString("Sound",sound);tag.putString("Music",music);var map=new CompoundTag();animations.forEach((k,v)->map.putString(k.name(),v));tag.put("Animations",map);}
        @Override public void load(CompoundTag tag){id=tag.hasUUID("Id")?tag.getUUID("Id"):UUID.randomUUID();threshold=NbtUtil.getDouble(tag,"Threshold",50,0,100);maxHealth=NbtUtil.getDouble(tag,"MaxHealth",0,0,1_000_000);attackDamage=NbtUtil.getDouble(tag,"AttackDamage",-1,-1,10000);armor=NbtUtil.getDouble(tag,"Armor",-1,-1,30);movementSpeed=NbtUtil.getDouble(tag,"MovementSpeed",-1,-1,10);attackSpeed=NbtUtil.getDouble(tag,"AttackSpeed",-1,-1,5);projectilePower=NbtUtil.getDouble(tag,"ProjectilePower",-1,-1,1000);attackTicks=NbtUtil.getInt(tag,"AttackTicks",-1,-1,1200);hitTick=NbtUtil.getInt(tag,"HitTick",-1,-1,1199);changeRole=tag.getBoolean("ChangeRole");role=NbtUtil.getEnum(tag,"Role",CombatRoleData.Kind.MELEE);minion=NbtUtil.getString(tag,"Minion","minecraft:zombie",128);minionCount=NbtUtil.getInt(tag,"MinionCount",0,0,16);line=NbtUtil.getString(tag,"Line","",512);sound=NbtUtil.getString(tag,"Sound","",128);music=NbtUtil.getString(tag,"Music","",128);animations.clear();for(var state:ModelAnimationData.State.values()){String name=NbtUtil.getString(tag.getCompound("Animations"),state.name(),"",256);if(!name.isBlank())animations.put(state,name);}}
    }
}

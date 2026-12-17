package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.*;
import java.util.*;

/** Captured identifiers/state, never foreign code or assets. Additive to old Appearance NBT. */
public final class ModelAnimationProfile implements SectionData {
    public String type="", variant="", geometry="", texture="", resource="";
    public final List<String> controllers=new ArrayList<>(), animations=new ArrayList<>();
    public final List<Attack> attacks=new ArrayList<>();
    public final List<CompoundTag> triggers=new ArrayList<>();
    public CompoundTag physical=new CompoundTag();

    public record Signal(String owner,String field,Tag value) {
        public CompoundTag tag(){var tag=new CompoundTag();tag.putString("Owner",owner);tag.putString("Field",field);tag.put("Value",value.copy());return tag;}
    }
    public record Attack(String animation,String controller,String trigger,String mechanism,int duration,int hit,List<Signal> signals) {
        public Attack {signals=List.copyOf(signals);}
        public CompoundTag tag(){var t=new CompoundTag();t.putString("Animation",animation);t.putString("Controller",controller);t.putString("Trigger",trigger);t.putString("Mechanism",mechanism);t.putInt("Duration",duration);t.putInt("Hit",hit);var list=new ListTag();signals.forEach(s->list.add(s.tag()));t.put("Signals",list);return t;}
    }
    public boolean hasClips(AppearanceData data) { return type.equals(data.entityType) && variant.equals(data.entityNbt) && !animations.isEmpty(); }
    public boolean matches(AppearanceData data){return type.equals(data.entityType)&&variant.equals(data.entityNbt)&&!attacks.isEmpty();}
    /** A registered attack wins over similarly named unused or historical clips in the same file. */
    public void orderAttacks() {
        Set<String> oneShots = new HashSet<>();
        for (var entry : triggers) if (entry.getBoolean("PlayOnce")) oneShots.add(entry.getString("Trigger") + "/" + entry.getString("Animation"));
        attacks.sort(Comparator.comparingInt((Attack attack) -> attack.trigger().isEmpty() ? 2 :
                        oneShots.contains(attack.trigger() + "/" + attack.animation()) ? 0 : 1)
                .thenComparingInt(attack -> com.ksorgh.yblknpc.model.ModelClipNames.score(ModelAnimationData.State.ATTACK, attack.animation()))
                .thenComparing(Attack::animation).thenComparing(Attack::controller).thenComparing(Attack::trigger));
    }
    public void clear(){type="";variant="";geometry="";texture="";resource="";controllers.clear();animations.clear();attacks.clear();triggers.clear();physical=new CompoundTag();}
    @Override public void save(CompoundTag t){t.putInt("Version",1);t.putString("Type",type);t.putString("Variant",variant);t.putString("Geometry",geometry);t.putString("Texture",texture);t.putString("Resource",resource);t.put("Controllers",strings(controllers));t.put("Animations",strings(animations));var list=new ListTag();attacks.forEach(a->list.add(a.tag()));t.put("Attacks",list);var triggerList=new ListTag();triggers.forEach(v->triggerList.add(v.copy()));t.put("Triggers",triggerList);t.put("Physical",physical.copy());}
    @Override public void load(CompoundTag t){
        clear();if(t.getInt("Version")!=1)return;
        type=NbtUtil.getString(t,"Type","",128);variant=NbtUtil.getString(t,"Variant","",2048);geometry=NbtUtil.getString(t,"Geometry","",256);texture=NbtUtil.getString(t,"Texture","",256);resource=NbtUtil.getString(t,"Resource","",256);
        readStrings(t.getList("Controllers",Tag.TAG_STRING),controllers,64);readStrings(t.getList("Animations",Tag.TAG_STRING),animations,512);
        for(var raw:t.getList("Triggers",Tag.TAG_COMPOUND)){if(triggers.size()>=128)break;var value=(CompoundTag)raw;var clean=new CompoundTag();for(String key:List.of("Controller","Trigger","Animation"))clean.putString(key,NbtUtil.getString(value,key,"",256));if(value.contains("PlayOnce"))clean.putBoolean("PlayOnce",value.getBoolean("PlayOnce"));triggers.add(clean);}
        for(var value:t.getList("Attacks",Tag.TAG_COMPOUND)){
            if(attacks.size()>=512)break;var a=(CompoundTag)value;String name=NbtUtil.getString(a,"Animation","",256);if(name.isEmpty()||!animations.contains(name))continue;
            List<Signal> signals=new ArrayList<>();for(var raw:a.getList("Signals",Tag.TAG_COMPOUND)){if(signals.size()>=8)break;var s=(CompoundTag)raw;var tag=s.get("Value");String owner=NbtUtil.getString(s,"Owner","",256),field=NbtUtil.getString(s,"Field","",128);if(tag instanceof NumericTag||tag instanceof StringTag str&&str.getAsString().length()<=256)signals.add(new Signal(owner,field,tag.copy()));}
            int duration=NbtUtil.getInt(a,"Duration",20,1,1200),hit=NbtUtil.getInt(a,"Hit",0,0,duration-1);
            attacks.add(new Attack(name,NbtUtil.getString(a,"Controller","",256),NbtUtil.getString(a,"Trigger","",256),NbtUtil.getString(a,"Mechanism","fallback",128),duration,hit,signals));
        }
        orderAttacks();
        var mob=new ModelMobData();mob.load(t.getCompound("Physical"));physical=mob.toTag();
    }
    private static ListTag strings(List<String> values){var list=new ListTag();values.forEach(v->list.add(StringTag.valueOf(v)));return list;}
    private static void readStrings(ListTag from,List<String> to,int max){for(var tag:from){if(to.size()>=max)break;String s=tag.getAsString();if(!s.isEmpty()&&s.length()<=256&&!to.contains(s))to.add(s);}}
}

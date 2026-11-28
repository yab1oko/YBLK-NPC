package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.data.NbtUtil;
import net.minecraft.nbt.*;
import java.util.*;

/** Bounded per-NPC/per-player event history in game time, with configurable exponential fading. */
public final class NpcMemory {
    public enum Event {
        HELPED(5),GIFTED(4),HIT(-10),KILLED_ALLY(-25),QUEST_COMPLETED(12);
        public final int weight;Event(int weight){this.weight=weight;}
        public static Event parse(String name){try{return valueOf(name.toUpperCase(Locale.ROOT));}catch(IllegalArgumentException failure){return null;}}
    }
    private record Fact(Event event,long time) { }
    private final LinkedHashMap<UUID,Deque<Fact>> players=new LinkedHashMap<>();
    public void remember(UUID player,Event event,long now){
        var facts=players.get(player);
        if(facts==null){if(players.size()>=256)players.remove(players.keySet().iterator().next());facts=new ArrayDeque<>();players.put(player,facts);}
        var latest=facts.stream().filter(f->f.event==event).reduce((a,b)->b).orElse(null);
        if(latest!=null&&now-latest.time<(event==Event.HELPED?100:20))return;
        facts.addLast(new Fact(event,Math.max(0,now)));while(facts.size()>64)facts.removeFirst();
    }
    public boolean recalls(UUID player,Event event,long now,long within){var facts=players.get(player);return facts!=null&&facts.stream().anyMatch(f->f.event==event&&(within<=0||now-f.time<=within));}
    public double relation(UUID player,long now,double fadeDays){var facts=players.get(player);if(facts==null)return 0;double halfLife=fadeDays*24000,score=0;for(var fact:facts)score+=fact.event.weight*(halfLife<=0?1:Math.pow(.5,Math.max(0,now-fact.time)/halfLife));return Math.max(-100,Math.min(100,score));}
    public CompoundTag save(){var tag=new CompoundTag();var list=new ListTag();players.forEach((player,facts)->{var row=new CompoundTag();row.putUUID("Player",player);var events=new ListTag();for(var fact:facts){var value=new CompoundTag();value.putString("Event",fact.event.name());value.putLong("Time",fact.time);events.add(value);}row.put("Events",events);list.add(row);});tag.put("Players",list);return tag;}
    public void load(CompoundTag tag){players.clear();for(var row:NbtUtil.getCompounds(tag,"Players",256)){if(!row.hasUUID("Player"))continue;Deque<Fact> facts=new ArrayDeque<>();for(var value:NbtUtil.getCompounds(row,"Events",64)){var event=Event.parse(value.getString("Event"));if(event!=null)facts.add(new Fact(event,Math.max(-9_000_000_000_000_000L,Math.min(9_000_000_000_000_000L,value.getLong("Time")))));}players.put(row.getUUID("Player"),facts);}}
}

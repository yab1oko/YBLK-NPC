package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.entity.NpcGesture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import java.util.*;

/** Ordered day-time ranges. First matching row wins; a range may cross midnight. */
public final class ScheduleData implements SectionData {
    public enum Activity { GO_TO, WANDER, WORK, SLEEP, STAY, PATROL }
    public static final int MAX_ENTRIES=64;
    public static final class Entry implements SectionData {
        public int from,to=12000,radius=8;
        public Activity activity=Activity.GO_TO;
        public BlockPos point=BlockPos.ZERO;
        public double speed=1;
        public NpcGesture gesture=NpcGesture.THINK;
        public String animation="";
        public boolean matches(long dayTime){int t=(int)Math.floorMod(dayTime,24000);if(from==to)return true;return from<to?t>=from&&t<to:t>=from||t<to;}
        @Override public void save(CompoundTag tag){tag.putInt("From",from);tag.putInt("To",to);NbtUtil.putEnum(tag,"Activity",activity);NbtUtil.putPos(tag,"Point",point);tag.putInt("Radius",radius);tag.putDouble("Speed",speed);NbtUtil.putEnum(tag,"Gesture",gesture);tag.putString("Animation",animation);}
        @Override public void load(CompoundTag tag){from=NbtUtil.getInt(tag,"From",0,0,23999);to=NbtUtil.getInt(tag,"To",12000,0,23999);activity=NbtUtil.getEnum(tag,"Activity",Activity.GO_TO);var p=NbtUtil.getPos(tag,"Point");point=p==null?BlockPos.ZERO:p;radius=NbtUtil.getInt(tag,"Radius",8,1,64);speed=NbtUtil.getDouble(tag,"Speed",1,.1,3);gesture=NbtUtil.getEnum(tag,"Gesture",NpcGesture.THINK);animation=NbtUtil.getString(tag,"Animation","",256);}
    }
    public boolean enabled;
    public final List<Entry> entries=new ArrayList<>();
    public Entry active(long dayTime){if(!enabled)return null;for(var entry:entries)if(entry.matches(dayTime))return entry;return null;}
    @Override public void save(CompoundTag tag){tag.putBoolean("Enabled",enabled);var list=new ListTag();entries.forEach(e->list.add(e.toTag()));tag.put("Entries",list);}
    @Override public void load(CompoundTag tag){enabled=tag.getBoolean("Enabled");entries.clear();for(var row:NbtUtil.getCompounds(tag,"Entries",MAX_ENTRIES)){var entry=new Entry();entry.load(row);entries.add(entry);}}
}

package com.ksorgh.yblknpc.dialog;

import com.ksorgh.yblknpc.data.SectionData;
import net.minecraft.nbt.CompoundTag;
import java.util.HashMap;
import java.util.Map;

/** Placements are indexed by visible slot, independent of node IDs, names and response contents. */
public final class DialogLayout implements SectionData {
    public static final int PANEL=-3, PORTRAIT=-2, PARTNER=-1;
    public record Rect(int x,int y,int w,int h) {
        public boolean contains(double mx,double my) {
            return mx>=x && mx<x+w && my>=y && my<y+h;
        }
        public Rect translate(int dx,int dy) { return new Rect(x+dx,y+dy,w,h); }
    }
    private final Map<Integer,Rect> boxes = new HashMap<>();
    private static int clamp(int n,int min,int max) { return Math.max(min, Math.min(n,max)); }
    private static int relative(int pos,int room) {
        return room<=0?0:clamp(Math.round(pos*10000f/room),0,10000);
    }

    // Store fractions of remaining travel, rather than raw screen coordinates. For scrollable
    // answers keep a vertical displacement from the auto-layout row to follow text wrapping.
    public void place(int slot,Rect r,Rect area,int baseY) {
        if (slot<PANEL || slot>=256) return;
        boxes.put(slot,new Rect(relative(r.x-area.x,area.w-r.w),
                slot<0?relative(r.y-area.y,area.h-r.h):clamp(r.y-baseY,-2048,2048),
                clamp(r.w,1,4096),clamp(r.h,1,4096)));
    }

    public Rect resolve(int slot,Rect base,Rect area,int minW,int minH) {
        Rect entry=boxes.get(slot);
        if (entry==null) return base;
        int w=clamp(entry.w,Math.min(area.w,minW),area.w);
        int h=slot<0?clamp(entry.h,Math.min(area.h,minH),area.h):clamp(entry.h,minH,Math.max(minH,area.h));
        int x=area.x+Math.round(entry.x*(area.w-w)/10000f);
        int y=slot<0?area.y+Math.round(entry.y*(area.h-h)/10000f):Math.max(area.y,base.y+entry.y);
        return new Rect(x,y,w,h);
    }

    public static Rect resizeFromStart(Rect start,Rect area,int dx,int dy,int minW,int minH) {
        int right=start.x+start.w, bottom=start.y+start.h;
        int x=clamp(start.x+dx,area.x,right-Math.min(start.w,minW));
        int y=clamp(start.y+dy,area.y,bottom-Math.min(start.h,minH));
        return new Rect(x,y,right-x,bottom-y);
    }

    public static Rect drag(Rect start,Rect area,int dx,int dy,boolean resize,int minW,int minH) {
        if(resize) return new Rect(start.x,start.y,
                clamp(start.w+dx,Math.min(start.w,minW),area.x+area.w-start.x),
                clamp(start.h+dy,Math.min(start.h,minH),area.y+area.h-start.y));
        return new Rect(clamp(start.x+dx,area.x,area.x+area.w-start.w),
                clamp(start.y+dy,area.y,area.y+area.h-start.h),start.w,start.h);
    }
    public int width(int slot,int fallback) { return has(slot)?boxes.get(slot).w:fallback; }
    public boolean has(int slot) { return boxes.containsKey(slot); }
    public void remove(int slot) { boxes.remove(slot); }
    public void clearAnswers() { boxes.keySet().removeIf(id->id>=0); }
    public void clear() { boxes.clear(); }
    public boolean isEmpty() { return boxes.isEmpty(); }
    @Override public void save(CompoundTag tag) {
        boxes.forEach((key,r)->{
            CompoundTag t=new CompoundTag();
            t.putInt("X",r.x); t.putInt("Y",r.y); t.putInt("W",r.w); t.putInt("H",r.h);
            tag.put(Integer.toString(key),t);
        });
    }
    @Override public void load(CompoundTag tag) {
        clear();
        for(String key:tag.getAllKeys()) {
            int id;
            try { id=Integer.parseInt(key); } catch(NumberFormatException e) { continue; }
            if(id<PANEL || id>=256 || !Integer.toString(id).equals(key)) continue;
            var t=tag.getCompound(key);
            if(t.getInt("W")<1 || t.getInt("H")<1) continue;
            boxes.put(id,new Rect(clamp(t.getInt("X"),0,10000),
                    id<0?clamp(t.getInt("Y"),0,10000):clamp(t.getInt("Y"),-2048,2048),
                    clamp(t.getInt("W"),1,4096),clamp(t.getInt("H"),1,4096)));
        }
    }
}

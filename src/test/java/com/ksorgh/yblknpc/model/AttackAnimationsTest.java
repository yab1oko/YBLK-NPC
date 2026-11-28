package com.ksorgh.yblknpc.model;

import com.ksorgh.yblknpc.data.AttackAnimations;
import com.ksorgh.yblknpc.data.ModelAnimationData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.Arrays;

final class AttackAnimationsTest {
    private static void require(boolean condition, String check) {
        if (!condition) throw new AssertionError(check);
    }

    static void run() {
        var list = new AttackAnimations();
        for (int i=0; i<6; i++) list.entries.add(new AttackAnimations.Entry("attack"+i));
        var random=RandomSource.create(7384);
        list.mode=AttackAnimations.Mode.SEQUENTIAL;
        for (int i=0; i<19; i++) require(list.choose(list.entries,random,i,false,0)==list.entries.get(i%6),"six-entry wraparound");
        list.entries.get(0).weight=10;
        int[] uniform = sample(list,AttackAnimations.Mode.RANDOM);
        require(Arrays.stream(uniform).allMatch(v->v>=1750 && v<=2250),"uniform draw ignores weights");
        int[] weighted = sample(list,AttackAnimations.Mode.WEIGHTED);
        require(weighted[0]>7400 && weighted[0]<8550 && Arrays.stream(weighted,1,6).allMatch(v->v>=650 && v<=950),"proportional draw");
        list.mode=AttackAnimations.Mode.BY_WEAPON_DISTANCE;
        for (var e:list.entries) e.use=AttackAnimations.Use.MELEE;
        var band=list.entries.get(2);band.use=AttackAnimations.Use.RANGED;band.minDistance=3;band.maxDistance=9;band.controller="action";
        require(list.choose(list.entries,random,0,true,3)==band && list.choose(list.entries,random,0,true,9)==band,"inclusive range");
        require(list.choose(list.entries,random,0,true,12)==list.entries.get(0),"unmatched condition fallback");
        list.resetTicks=70;
        var copy=new AttackAnimations();copy.load(list.toTag());
        require(copy.toTag().equals(list.toTag()),"selection, order, conditions, controller, reset interval and weights survive save/load");
        var old=new CompoundTag();var mappings=new CompoundTag();mappings.putString("ATTACK","attack6");old.put("Mappings",mappings);
        old.putString("Overrides","ATTACK");var settings=new ModelAnimationData();settings.load(old);
        require(settings.attacks.entries.size()==1 && settings.attacks.entries.get(0).clip.equals("attack6"),"explicit old attack migrates");
        settings.load(settings.toTag());require(settings.attacks.entries.size()==1,"migration is idempotent");
        old.putString("Overrides","");settings.load(old);require(settings.attacks.entries.isEmpty(),"old auto-detected suggestion remains Auto");
    }

    private static int[] sample(AttackAnimations list, AttackAnimations.Mode mode) {
        var rng=RandomSource.create(7628);list.mode=mode;
        int[] totals=new int[list.entries.size()];
        for (int i=0;i<12000;i++) totals[list.entries.indexOf(list.choose(list.entries,rng,0,false,0))]++;
        return totals;
    }
}

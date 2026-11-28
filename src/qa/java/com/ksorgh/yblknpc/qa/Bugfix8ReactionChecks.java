package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.ai.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.*;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import java.util.*;

final class Bugfix8ReactionChecks {
    private static ServerLevel rainLevel;private static NpcEntity rainNpc;private static List<BlockPos> rainRoof;private static List<String> rainLog;
    private static void check(List<String> log,String text,boolean result){log.add((result?"PASS ":"FAIL ")+text);System.out.println(log.get(log.size()-1));if(!result)throw new AssertionError(text);}
    static void run(ServerLevel level,BlockPos point,List<String> log){
        var npc=ModEntities.NPC.get().create(level);npc.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5);npc.setTransient(true);npc.spawnData().respawn=false;var combat=npc.combat().copy();combat.enabled=false;npc.setCombat(combat);level.setChunkForced(npc.chunkPosition().x,npc.chunkPosition().z,true);level.addFreshEntity(npc);
        var behavior=npc.behavior().copy();behavior.home=point;behavior.schedule.enabled=true;var row=new ScheduleData.Entry();row.from=0;row.to=0;row.activity=ScheduleData.Activity.SLEEP;row.point=point;behavior.schedule.entries.add(row);npc.setBehavior(behavior);
        var head=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH).setValue(BedBlock.PART,BedPart.HEAD);var foot=head.setValue(BedBlock.PART,BedPart.FOOT);level.setBlock(point,head,2);level.setBlock(point.south(),foot,2);var schedule=new NpcScheduleGoal(npc);schedule.start();schedule.tick();check(log,"scheduled sleep uses real bed head",npc.isSleeping()&&npc.getSleepingPos().orElse(BlockPos.ZERO).equals(point));schedule.stop();check(log,"waking releases bed occupancy",!level.getBlockState(point).getValue(BedBlock.OCCUPIED)&&npc.getPose()==Pose.STANDING);level.setBlock(point,Blocks.AIR.defaultBlockState(),3);level.setBlock(point.south(),Blocks.AIR.defaultBlockState(),3);npc.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5);
        npc.behavior().schedule.enabled=false;npc.behavior().personality.nightTorches=true;npc.inventory().setItem(0,new ItemStack(Items.TORCH,2));long day=level.getDayTime();boolean grief=level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);level.setDayTime(18000);level.updateSkyBrightness();level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,level.getServer());npc.tickCount=80;NpcPersonality.tick(npc);check(log,"night reaction places and consumes a torch",npc.inventory().countItem(Items.TORCH)==1);level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false,level.getServer());npc.tickCount=160;NpcPersonality.tick(npc);check(log,"torches respect mobGriefing",npc.inventory().countItem(Items.TORCH)==1);level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(grief,level.getServer());for(var pos:BlockPos.betweenClosed(point.offset(-3,0,-3),point.offset(3,1,3)))if(level.getBlockState(pos).is(Blocks.TORCH))level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);level.setDayTime(day);level.updateSkyBrightness();
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level),"fillbiome "+(point.getX()-12)+" "+(point.getY()-3)+" "+(point.getZ()-12)+" "+(point.getX()+12)+" "+(point.getY()+5)+" "+(point.getZ()+12)+" minecraft:plains");npc.behavior().personality.nightTorches=false;npc.behavior().personality.rainCover=true;npc.setOnGround(true);npc.getRandom().setSeed(42);List<BlockPos> roof=new ArrayList<>();for(var pos:BlockPos.betweenClosed(point.offset(-12,3,-12),point.offset(12,3,12)))if(pos.getX()!=point.getX()||pos.getZ()!=point.getZ()){roof.add(pos.immutable());level.setBlock(pos,Blocks.STONE.defaultBlockState(),2);}level.setWeatherParameters(0,600,true,false);level.setRainLevel(1);check(log,"rain fixture receives actual rain",level.isRainingAt(npc.blockPosition()));rainLevel=level;rainNpc=npc;rainRoof=roof;rainLog=log;
    }
    static void verifyRain(){
        if(rainNpc==null)return;
        try{boolean sheltered=!rainLevel.canSeeSky(rainNpc.blockPosition());var cover=new NpcRainCoverGoal(rainNpc);boolean found=sheltered;for(int i=0;i<1600&&!found;i++)found=cover.canUse();check(rainLog,"rain reaction finds reachable roof",found);if(!sheltered&&found){cover.start();cover.tick();}check(rainLog,"rain shelter navigation starts",sheltered||!rainNpc.getNavigation().isDone());}
        finally{cleanup();}
    }
    static void cleanup(){if(rainNpc==null)return;for(var pos:rainRoof)rainLevel.setBlock(pos,Blocks.AIR.defaultBlockState(),2);rainLevel.setWeatherParameters(600,0,false,false);rainLevel.setRainLevel(0);rainNpc.discard();rainNpc=null;}
}

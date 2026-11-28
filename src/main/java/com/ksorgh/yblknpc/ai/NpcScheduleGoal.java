package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.data.ScheduleData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import java.util.EnumSet;

/** Combat interrupts this goal; the clock and persistent patrol state determine where it resumes. */
public final class NpcScheduleGoal extends Goal {
    private final NpcEntity npc;private ScheduleData.Entry active;private int repath;private BlockPos destination;
    public NpcScheduleGoal(NpcEntity npc){this.npc=npc;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    public static ScheduleData.Entry active(NpcEntity npc){return npc.hire()==null&&!npc.behavior().aiDisabled?npc.behavior().schedule.active(npc.level().getDayTime()):null;}
    @Override public boolean canUse(){var row=active(npc);return row!=null&&row.activity!=ScheduleData.Activity.PATROL&&!npc.isFrozen()&&npc.getTarget()==null;}
    @Override public boolean canContinueToUse(){return canUse();}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void start(){repath=0;active=null;destination=null;}
    @Override public void stop(){npc.getNavigation().stop();npc.setActivityAnimation("");if(npc.isSleeping())npc.stopSleeping();else if(npc.getPose()==Pose.SLEEPING)npc.setPose(Pose.STANDING);active=null;}
    @Override public void tick(){
        var row=active(npc);if(row==null)return;
        if(row!=active){if(npc.isSleeping())npc.stopSleeping();if(npc.getPose()==Pose.SLEEPING)npc.setPose(Pose.STANDING);npc.setActivityAnimation("");npc.getNavigation().stop();active=row;destination=row.point;repath=0;}
        if(row.activity==ScheduleData.Activity.WANDER){
            if(npc.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(row.point))>row.radius*row.radius)destination=row.point;
            else if(npc.getNavigation().isDone()&&--repath<=0){var point=LandRandomPos.getPos(npc,Math.min(row.radius,12),6);if(point!=null&&point.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(row.point))<=row.radius*row.radius)destination=BlockPos.containing(point);repath=60;}
        }
        if(!NpcMovement.isAt(npc,destination,.8)){
            if(npc.isSleeping())npc.stopSleeping();npc.pathRequests().moveTo(this, destination, 0, row.speed);return;
        }
        if(row.activity!=ScheduleData.Activity.WANDER)npc.getNavigation().stop();
        if(row.activity==ScheduleData.Activity.WORK){
            npc.getLookControl().setLookAt(row.point.getX()+.5,row.point.getY()+.5,row.point.getZ()+.5);npc.setActivityAnimation(row.animation);
            if(npc.tickCount%40==0&&row.gesture!=com.ksorgh.yblknpc.entity.NpcGesture.NONE)npc.playGesture(row.gesture,40);
        }else if(row.activity==ScheduleData.Activity.SLEEP&&!npc.isSleeping()){
            BlockPos bed=null;for(var pos:BlockPos.betweenClosed(row.point.offset(-2,-1,-2),row.point.offset(2,1,2))){if(!npc.level().isLoaded(pos))continue;var state=npc.level().getBlockState(pos);if(state.getBlock() instanceof net.minecraft.world.level.block.BedBlock&&!state.getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED)&&state.getValue(net.minecraft.world.level.block.BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.HEAD){bed=pos.immutable();break;}}
            if(bed!=null){destination=bed;npc.startSleeping(bed);}
            else{npc.setPose(Pose.SLEEPING);npc.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);}
        }
    }
}

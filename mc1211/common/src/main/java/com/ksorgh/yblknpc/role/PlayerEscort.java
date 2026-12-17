package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;

/** Solo follow is independent from a formation. Always choose water on the approach side. */
final class PlayerEscort {
    static BlockPos target(NpcEntity npc,HireState hire) {
        var sea=(ServerLevel)npc.level();
        var boat=npc.getVehicle();
        var owner=sea.getPlayerByUUID(hire.owner);
        if(owner==null || !owner.isAlive() || owner.isSpectator() || owner.getVehicle()==boat
                || npc.isNoAi() || npc.isFrozen() || owner.distanceToSqr(boat)>256*256) {
            hire.escortGoal=null;
            return null;
        }
        if(sea.getGameTime()<hire.nextEscortCheck)return hire.escortGoal;
        hire.nextEscortCheck=sea.getGameTime()+10;
        Vec3 line=boat.position().subtract(owner.position()).multiply(1,0,1);
        double distance=line.length();
        double gap=owner.isPassenger()?16:9;
        if(distance<gap+2)return hire.escortGoal=null;
        Vec3 axis=line.normalize();
        var sample=new BlockPos.MutableBlockPos();
        int y=(int)Math.floor(boat.getY()-.35);
        for(double back=gap;back<=Math.min(distance-2,gap+22);back+=1) {
            sample.set(owner.getX()+axis.x*back,y,owner.getZ()+axis.z*back);
            if(!sea.hasChunkAt(sample) || !sea.getWorldBorder().isWithinBounds(sample))continue;
            if(!sea.getFluidState(sample).is(FluidTags.WATER)) sample.move(0,-1,0);
            if(!sea.getFluidState(sample).is(FluidTags.WATER) || !sea.getFluidState(sample.below()).is(FluidTags.WATER)
                    || !sea.getBlockState(sample.above()).getCollisionShape(sea,sample.above()).isEmpty())continue;
            BlockPos point=new BlockPos(sample.getX(),0,sample.getZ());
            if(hire.escortGoal==null || hire.escortGoal.distSqr(point)>=4)hire.escortGoal=point;
            return hire.escortGoal;
        }
        hire.escortGoal=null;
        return null;
    }
}

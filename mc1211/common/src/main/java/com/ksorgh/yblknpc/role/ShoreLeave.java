package com.ksorgh.yblknpc.role;

import com.ksorgh.yblknpc.entity.NpcEntity;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

final class ShoreLeave {
    private record Spot(NpcEntity rider, BlockPos pos, AABB bounds) {}

    /** Reserve every landing place before moving anyone. No players or foreign hires are moved. */
    static boolean land(NpcEntity captain) {
        Entity boat=captain.getVehicle();
        if(boat==null || boat.getControllingPassenger()!=captain || !(boat.level() instanceof ServerLevel sea)
                || boat.getDeltaMovement().horizontalDistance()>.055)return false;
        UUID owner=captain.hire().owner;
        var crew=boat.getPassengers().stream().filter(e->e instanceof NpcEntity).map(e->(NpcEntity)e)
            .filter(n->n.isAlive() && n.hire()!=null && owner.equals(n.hire().owner) && !n.hire().expired()
                    && !n.isFrozen() && !n.isNoAi()).toList();
        if(!crew.contains(captain))return false;
        var spots=new ArrayList<Spot>();
        BlockPos base=boat.blockPosition();
        int max=captain.hire().shoreRange;
        for(var npc:crew) {
            Spot chosen=null;
            for(BlockPos cursor:BlockPos.withinManhattan(base,max,3,max)) {
                if(boat.distanceToSqr(cursor.getX()+.5,cursor.getY(),cursor.getZ()+.5)>max*max || !sea.hasChunkAt(cursor)
                        || !sea.getWorldBorder().isWithinBounds(cursor))continue;
                var floor=cursor.below();
                var ground=sea.getBlockState(floor);
                if(!ground.isFaceSturdy(sea,floor,Direction.UP) || ground.is(Blocks.MAGMA_BLOCK)
                        || ground.is(Blocks.CAMPFIRE) || ground.is(Blocks.SOUL_CAMPFIRE)
                        || !ground.getFluidState().isEmpty() || !sea.getBlockState(cursor).isAir()
                        || !sea.getBlockState(cursor.above()).isAir())continue;
                var feet=Vec3.atBottomCenterOf(cursor);
                AABB box=npc.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(feet);
                if(!sea.noCollision(npc,box) || spots.stream().anyMatch(s->s.bounds.intersects(box)))continue;
                if(!sea.hasChunksAt(boat.blockPosition(),cursor) || !sea.getEntities((Entity)null,box,
                        e->e instanceof net.minecraft.world.entity.LivingEntity && e.isAlive() && !crew.contains(e)).isEmpty())continue;
                var from=boat.position().add(0,1.8,0);
                if(sea.clip(new ClipContext(from,feet.add(0,1.1,0),ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,npc)).getType()!=HitResult.Type.MISS)continue;
                chosen=new Spot(npc,cursor.immutable(),box);
                break;
            }
            if(chosen==null)return false;
            spots.add(chosen);
        }
        for(var spot:spots) {
            NpcEntity n=spot.rider;
            FleetOrders.remove(n);
            ShipOrders.clear(n.hire());
            n.hire().post=spot.pos;
            n.hire().order=HireState.Order.STAY;
            n.stopRiding();
            n.moveTo(spot.pos.getX()+.5,spot.pos.getY(),spot.pos.getZ()+.5,n.getYRot(),0);
            n.setDeltaMovement(Vec3.ZERO);
            n.getNavigation().stop();
        }
        for(var spot:spots)ShipOrders.event(spot.rider,com.ksorgh.yblknpc.script.ScriptEventType.SHIP_LANDED,"land",spot.pos);
        return true;
    }
}

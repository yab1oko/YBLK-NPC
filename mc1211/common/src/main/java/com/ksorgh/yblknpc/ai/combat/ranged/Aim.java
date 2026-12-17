package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import com.ksorgh.yblknpc.ai.combat.NpcCombat;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Aiming shared by projectile weapons: lead the target's body with an arc that grows with distance. */
final class Aim {
    private Aim() {
    }

    static void shootAt(NpcEntity npc, Projectile projectile, LivingEntity target, float velocity, double arcFactor) {
        double dx = target.getX() - npc.getX();
        double dy = target.getY(0.3333) - projectile.getY();
        double dz = target.getZ() - npc.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow
                && com.ksorgh.yblknpc.role.ShipOrders.aboard(npc) && velocity>0) {
            // Passengers have zero personal motion. Follow the vehicle, including its network-independent server step.
            var boat = target.getVehicle();
            var step = boat == null ? target.getDeltaMovement() :
                    boat.position().subtract(boat.xo,boat.yo,boat.zo);
            if(step.horizontalDistanceSqr()>.36)step=net.minecraft.world.phys.Vec3.ZERO;
            double ticks=horizontal/velocity;
            dy=target.getY(.57)-projectile.getY();
            for(int i=0;i<4;i++) {
                double x=dx+step.x*ticks, z=dz+step.z*ticks;
                double travel=(1-Math.pow(.99,ticks))/.01;
                double y=dy+5*(ticks-travel);
                double length=Math.sqrt(x*x+y*y+z*z);
                if(i==3) {
                    projectile.shoot(x,y,z,velocity,NpcCombat.inaccuracy(npc)*.55F);
                    return;
                }
                ticks=Math.min(60,Math.log(Math.max(.01,1-.01*length/velocity))/Math.log(.99));
            }
        }
        projectile.shoot(dx, dy + horizontal * arcFactor, dz, velocity, NpcCombat.inaccuracy(npc));
    }
}

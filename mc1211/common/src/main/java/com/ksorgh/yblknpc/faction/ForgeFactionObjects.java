package com.ksorgh.yblknpc.faction;


import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

@net.neoforged.fml.common.EventBusSubscriber(modid = "yblk_npc")
public final class ForgeFactionObjects {
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) { MobTargeting.onJoin(event.getEntity()); }
    @SubscribeEvent public static void attack(AttackEntityEvent event) { AssignedObjects.hit(event.getTarget(), event.getEntity()); }
    @SubscribeEvent public static void projectile(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult result && event.getProjectile().getOwner() instanceof LivingEntity owner)
            AssignedObjects.hit(result.getEntity(), owner);
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        AssignedObjects.tick();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { AssignedObjects.clear(); }
}

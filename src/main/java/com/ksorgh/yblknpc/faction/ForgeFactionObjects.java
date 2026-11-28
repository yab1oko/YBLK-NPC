package com.ksorgh.yblknpc.faction;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

@Mod.EventBusSubscriber(modid = "yblk_npc")
public final class ForgeFactionObjects {
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) { MobTargeting.onJoin(event.getEntity()); }
    @SubscribeEvent public static void attack(AttackEntityEvent event) { AssignedObjects.hit(event.getTarget(), event.getEntity()); }
    @SubscribeEvent public static void projectile(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult result && event.getProjectile().getOwner() instanceof LivingEntity owner)
            AssignedObjects.hit(result.getEntity(), owner);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) AssignedObjects.tick();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { AssignedObjects.clear(); }
}

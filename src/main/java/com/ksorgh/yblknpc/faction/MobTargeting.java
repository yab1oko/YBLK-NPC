package com.ksorgh.yblknpc.faction;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * Lets ordinary mobs go for NPCs by faction: monsters attack NPCs that are not allied with their faction (as they
 * attack players), and any mob attacks NPCs of a faction its own faction is at war with. Switched off together with
 * "hostile mobs attack NPCs" in the faction manager.
 */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class MobTargeting {
    /** After the usual player targeting of most monsters (priority 2). */
    private static final int PRIORITY = 3;

    private MobTargeting() {
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob) || mob instanceof NpcEntity) {
            return;
        }
        // Only monsters and mobs given a faction of their own look for NPCs; others keep their usual targets.
        MinecraftServer server = mob.getServer();
        if (server == null || !(mob instanceof Enemy) && !FactionManager.get(server).mobs().isMapped(mob.getType())) {
            return;
        }
        for (WrappedGoal goal : mob.targetSelector.getAvailableGoals()) {
            if (goal.getGoal() instanceof TargetNpcsGoal) {
                return;
            }
        }
        mob.targetSelector.addGoal(PRIORITY, new TargetNpcsGoal(mob));
    }

    /** Whether the mob should go for this NPC. */
    public static boolean shouldAttack(Mob mob, NpcEntity npc) {
        MinecraftServer server = mob.getServer();
        if (server == null || !npc.isAlive() || npc.isInvulnerable()) {
            return false;
        }
        FactionManager factions = FactionManager.get(server);
        if (!factions.mobs().mobsAttackNpcs) {
            return false;
        }
        Relation relation = factions.relation(factions.mobFaction(mob), npc.factionId());
        return relation == Relation.ENEMY || relation == Relation.NEUTRAL && mob instanceof Enemy;
    }

    private static final class TargetNpcsGoal extends NearestAttackableTargetGoal<NpcEntity> {
        TargetNpcsGoal(Mob mob) {
            super(mob, NpcEntity.class, 10, true, false, (LivingEntity entity) -> entity instanceof NpcEntity npc && shouldAttack(mob, npc));
        }
    }
}

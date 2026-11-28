package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.faction.Relation;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.role.HireState;

import java.util.List;

/** Decides who an NPC considers an enemy or an ally, based on factions (also of mobs) and reputation. */
public final class NpcTargeting {
    private NpcTargeting() {
    }

    public static boolean isEnemy(NpcEntity npc, LivingEntity other) {
        if (other == npc || !other.isAlive() || npc.getServer() == null || isAlly(npc, other)) {
            return false;
        }
        CombatData combat = npc.combat();
        if (other instanceof Player player) {
            if (player.isCreative() || player.isSpectator() || !combat.attackHostilePlayers || !(player instanceof ServerPlayer serverPlayer)) {
                return false;
            }
            Faction faction = FactionManager.get(npc.getServer()).getOrNeutral(npc.factionId());
            return faction.isHostileTo(Reputation.tier(serverPlayer, faction.id()));
        }
        FactionManager factions = FactionManager.get(npc.getServer());
        if(other instanceof ArmorStand&&!factions.mobs().isMapped(other.getType()))return false;
        if (other instanceof NpcEntity otherNpc) {
            return combat.attackEnemyNpcs && factions.relation(npc.factionId(), otherNpc.factionId()) == Relation.ENEMY;
        }
        // Mobs belong to factions too: enemies are attacked, allies never; with neutral relations only monsters, and
        // only if the NPC is set to attack them.
        return switch (factions.relation(npc.factionId(), factions.mobFaction(other))) {
            case ENEMY -> true;
            case ALLY -> false;
            case NEUTRAL -> combat.attackHostileMobs && other instanceof Enemy;
        };
    }

    /** NPCs of the same or an allied faction; for a hired NPC also its employer and the employer's other followers. */
    public static boolean isAlly(NpcEntity npc, LivingEntity other) {
        HireState hire = npc.hire();
        if (hire != null && (other.getUUID().equals(hire.owner)
                || other instanceof NpcEntity follower && follower.hire() != null && follower.hire().owner.equals(hire.owner))) {
            return true;
        }
        if (other == npc || other instanceof Player || npc.getServer() == null) {
            return false;
        }
        FactionManager factions = FactionManager.get(npc.getServer());
        String otherFaction = other instanceof NpcEntity otherNpc ? otherNpc.factionId() : factions.mobFaction(other);
        return factions.relation(npc.factionId(), otherFaction) == Relation.ALLY;
    }

    @Nullable
    public static LivingEntity nearestEnemy(NpcEntity npc, double radius) {
        AABB box = npc.getBoundingBox().inflate(radius, Math.min(radius, 12.0), radius);
        List<LivingEntity> candidates = npc.level().getEntitiesOfClass(LivingEntity.class, box,
                entity -> isEnemy(npc, entity) && npc.distanceToSqr(entity) <= radius * radius);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : candidates) {
            double distance = npc.distanceToSqr(candidate);
            if (distance < bestDistance && npc.getSensing().hasLineOfSight(candidate)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Asks allied NPCs nearby that are idle to join the fight against the attacker. */
    public static void alertAllies(NpcEntity npc, LivingEntity attacker) {
        if(!npc.behavior().personality.callForHelp)return;
        double radius = npc.behavior().personality.helpRadius>0?npc.behavior().personality.helpRadius:Math.max(8.0, npc.combat().aggroRadius);
        for (NpcEntity other : npc.level().getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(radius, 8.0, radius))) {
            if (other != npc && other.getTarget() == null && other.combat().enabled && other.combat().defendAllies
                    && isAlly(npc, other) && !isAlly(other, attacker) && other.canAttack(attacker)) {
                other.setTarget(attacker);
            }
        }
    }
}

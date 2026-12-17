package com.ksorgh.yblknpc.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * Teleports an NPC, also while it rides. Moving only the rider does nothing (the vehicle puts its passenger back on
 * the next tick) and a dimension change drops it from the saddle, so a riding NPC is moved with its whole vehicle and
 * seated again afterwards - or taken off the mount first, if asked to.
 */
public final class NpcTeleport {
    private NpcTeleport() {
    }

    /** Returns the NPC as it is after the teleport (a new entity after a dimension change), or null if that failed. */
    @Nullable
    public static NpcEntity teleport(NpcEntity npc, ServerLevel target, double x, double y, double z, float yaw, boolean withMount) {
        // A shared ship must never be treated like the NPC's personal mount.
        if (withMount && com.ksorgh.yblknpc.role.ShipOrders.aboard(npc)) return null;
        npc.getNavigation().stop();
        if (!npc.isPassenger() || !withMount) {
            if (npc.isPassenger()) {
                npc.stopRiding();
            }
            return move(npc, target, x, y, z, yaw) instanceof NpcEntity moved ? moved : null;
        }
        Entity root = npc.getRootVehicle();
        if (root instanceof Player) {
            // Carried by a player: only the NPC can go.
            npc.stopRiding();
            return move(npc, target, x, y, z, yaw) instanceof NpcEntity moved ? moved : null;
        }
        if (root.level() == target) {
            // Same world: moving the vehicle takes the passengers along.
            root.teleportTo(target, x, y, z, Set.of(), yaw, root.getXRot());
            return npc;
        }
        Entity[] result = new Entity[1];
        moveTree(root, target, x, y, z, yaw, npc, result);
        return result[0] instanceof NpcEntity moved ? moved : null;
    }

    /** Moves an entity with everyone riding it to another world and seats them again the way they sat. */
    @Nullable
    private static Entity moveTree(Entity entity, ServerLevel target, double x, double y, double z, float yaw, NpcEntity npc,
                                   Entity[] npcResult) {
        List<Entity> passengers = List.copyOf(entity.getPassengers());
        Entity copy = move(entity, target, x, y, z, yaw);
        if (entity == npc) {
            npcResult[0] = copy;
        }
        for (Entity passenger : passengers) {
            if (passenger instanceof Player) {
                continue;
            }
            Entity moved = moveTree(passenger, target, x, y, z, yaw, npc, npcResult);
            if (copy != null && moved != null) {
                moved.startRiding(copy, true);
            }
        }
        return copy;
    }

    /** Vanilla's teleport, returning the entity that exists afterwards. */
    @Nullable
    private static Entity move(Entity entity, ServerLevel target, double x, double y, double z, float yaw) {
        if (entity.level() == target) {
            entity.teleportTo(target, x, y, z, Set.of(), yaw, entity.getXRot());
            return entity;
        }
        entity.unRide();
        Entity copy = entity.getType().create(target);
        if (copy == null) {
            return null;
        }
        copy.restoreFrom(entity);
        copy.moveTo(x, y, z, yaw, entity.getXRot());
        copy.setYHeadRot(yaw);
        entity.setRemoved(Entity.RemovalReason.CHANGED_DIMENSION);
        target.addDuringTeleport(copy);
        return copy;
    }
}

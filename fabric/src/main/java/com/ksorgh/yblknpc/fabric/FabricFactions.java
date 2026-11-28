package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.command.FactionCommand;
import com.ksorgh.yblknpc.command.ReputationCommand;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.*;
import com.ksorgh.yblknpc.platform.EntityTags;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

public final class FabricFactions {
    public static void register() {
        EntityTags.register();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> MobTargeting.onJoin(entity));
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            AssignedObjects.hit(target, player);
            return net.minecraft.world.InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> AssignedObjects.tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> AssignedObjects.clear());
        FactionEditing.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
            FactionCommand.register(dispatcher);
            ReputationCommand.register(dispatcher);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> FactionManager.get(server).sendTo(handler.player));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) FactionManager.get(server).mobs().clearCache();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (player.tickCount % 20 == 0) ReputationBonuses.updateEffects(player);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (!(source.getEntity() instanceof ServerPlayer killer)) return;
            if (victim instanceof NpcEntity npc) Reputation.onNpcKilled(killer, npc);
            else {
                var manager = FactionManager.get(killer.server);
                if (!manager.mobs().isMapped(victim.getType())) return;
                var faction = manager.getOrNeutral(manager.mobFaction(victim));
                Reputation.applyKill(killer, manager, faction, faction.kills(manager.rules()));
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (victim instanceof NpcEntity npc && source.getEntity() instanceof Mob mob && protect(mob, npc)) {
                if (mob.getTarget() == npc) mob.setTarget(null);
                return false;
            }
            return true;
        });
    }

    public static boolean protect(Mob mob, NpcEntity npc) {
        if (mob instanceof NpcEntity || mob.getServer() == null) return false;
        var factions = FactionManager.get(mob.getServer());
        return factions.mobs().protectAlliedNpcs && factions.relation(factions.mobFaction(mob), npc.factionId()) == Relation.ALLY;
    }
}

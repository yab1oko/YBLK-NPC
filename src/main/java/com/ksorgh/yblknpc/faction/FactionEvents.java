package com.ksorgh.yblknpc.faction;

import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

/** Kill reputation, the faction manager screen's requests and mob factions. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class FactionEvents {
    public static final String CHANNEL_RULES = "faction_reputation_rules";
    public static final String CHANNEL_CREATE = "faction_create";
    public static final String CHANNEL_UPDATE = "faction_update";
    public static final String CHANNEL_DELETE = "faction_delete";
    public static final String CHANNEL_MOBS = "faction_mobs";

    private FactionEvents() {
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_RULES, (player, tag) -> {
            if (!allowed(player)) return;
            FactionManager manager = FactionManager.get(player.server);
            manager.rules().load(tag);
            manager.changed();
        });
        NbtTransfer.registerServer(CHANNEL_CREATE, (player, tag) -> {
            if (allowed(player)) {
                Faction created = FactionManager.get(player.server).create(tag.getString("Name"), tag.getInt("Color") & 0xFFFFFF);
                if (created == null) {
                    player.displayClientMessage(Lang.msg("faction.exists").withStyle(ChatFormatting.RED), true);
                }
            }
        });
        NbtTransfer.registerServer(CHANNEL_UPDATE, (player, tag) -> {
            if (allowed(player)) {
                FactionManager.get(player.server).update(tag.getString("Id"), tag);
            }
        });
        NbtTransfer.registerServer(CHANNEL_DELETE, (player, tag) -> {
            if (allowed(player)) {
                FactionManager.get(player.server).delete(tag.getString("Id"));
            }
        });
        NbtTransfer.registerServer(CHANNEL_MOBS, (player, tag) -> {
            if (allowed(player)) {
                FactionManager.get(player.server).updateMobs(tag);
            }
        });
    }

    /** Entity type tags changed with a datapack reload: mob factions given by tag are looked up again. */
    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && server != null) {
            FactionManager.get(server).mobs().clearCache();
        }
    }

    private static boolean allowed(ServerPlayer player) {
        if (!NpcPermissions.canEdit(player)) {
            NpcEditing.denyPermission(player);
            return false;
        }
        return true;
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof NpcEntity npc && event.getSource().getEntity() instanceof ServerPlayer killer) {
            Reputation.onNpcKilled(killer, npc);
        } else if(event.getSource().getEntity() instanceof ServerPlayer killer) {
            assignedKill(killer,event.getEntity());
        }
    }

    public static void assignedKill(ServerPlayer killer,net.minecraft.world.entity.Entity entity){
        var manager = FactionManager.get(killer.server);
        if (manager.mobs().isMapped(entity.getType())) {
            var faction = manager.getOrNeutral(manager.mobFaction(entity));
            Reputation.applyKill(killer, manager, faction, faction.kills(manager.rules()));
        }
    }

    @SubscribeEvent public static void alliedTarget(net.minecraftforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.getEntity().level().isClientSide||!(event.getEntity() instanceof net.minecraft.world.entity.Mob mob)||mob instanceof NpcEntity||!(event.getNewTarget() instanceof NpcEntity npc)||mob.getServer()==null)return;
        var factions=FactionManager.get(mob.getServer());
        if(factions.mobs().protectAlliedNpcs&&factions.relation(factions.mobFaction(mob),npc.factionId())==Relation.ALLY)event.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST) public static void alliedHit(net.minecraftforge.event.entity.living.LivingHurtEvent event){
        if(!(event.getEntity() instanceof NpcEntity npc)||npc.getServer()==null||!(event.getSource().getEntity() instanceof net.minecraft.world.entity.Mob mob)||mob instanceof NpcEntity)return;
        var factions=FactionManager.get(npc.getServer());if(factions.mobs().protectAlliedNpcs&&factions.relation(factions.mobFaction(mob),npc.factionId())==Relation.ALLY){event.setCanceled(true);if(mob.getTarget()==npc)mob.setTarget(null);}
    }

    @SubscribeEvent public static void defendAssigned(net.minecraftforge.event.entity.living.LivingHurtEvent event){
        var victim=event.getEntity();
        if(victim.level().isClientSide||victim instanceof NpcEntity||victim instanceof net.minecraft.world.entity.player.Player||victim.getServer()==null||!(event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker))return;
        var factions=FactionManager.get(victim.getServer());if(!factions.mobs().isMapped(victim.getType()))return;
        for(var npc:victim.level().getEntitiesOfClass(NpcEntity.class,victim.getBoundingBox().inflate(64,16,64)))
            if(npc.combat().enabled&&npc.combat().defendAllies&&npc.getTarget()==null&&npc.distanceToSqr(victim)<=npc.combat().aggroRadius*npc.combat().aggroRadius
                    &&com.ksorgh.yblknpc.ai.combat.NpcTargeting.isAlly(npc,victim)&&!com.ksorgh.yblknpc.ai.combat.NpcTargeting.isAlly(npc,attacker)&&npc.canAttack(attacker))npc.setTarget(attacker);
    }
}

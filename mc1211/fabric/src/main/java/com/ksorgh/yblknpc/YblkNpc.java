package com.ksorgh.yblknpc;

import com.ksorgh.yblknpc.fabric.FabricConfig;
import com.ksorgh.yblknpc.fabric.FabricPlayerData;
import com.ksorgh.yblknpc.network.NbtTransport;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;

public final class YblkNpc implements ModInitializer {
    public static final String MODID = "yblk_npc";

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    @Override
    public void onInitialize() {
        com.ksorgh.yblknpc.platform.RegistryLookup.register();
        FabricConfig.register();
        com.ksorgh.yblknpc.data.NpcTransfer.init();
        com.ksorgh.yblknpc.entity.NpcAdmin.init();
        com.ksorgh.yblknpc.mail.MailManager.init();
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler,sender,server) ->
                com.ksorgh.yblknpc.mail.MailManager.onLogin(handler.player));
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
            com.ksorgh.yblknpc.command.NpcCommand.register(dispatcher);
            com.ksorgh.yblknpc.command.QuestCommand.register(dispatcher);
            dispatcher.register(net.minecraft.commands.Commands.literal("npcmail").executes(ctx -> {
                com.ksorgh.yblknpc.mail.MailManager.sendBox(ctx.getSource().getPlayerOrException());
                return 1;
            }));
        });
        com.ksorgh.yblknpc.debug.NpcDebug.init();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(com.ksorgh.yblknpc.debug.NpcDebug::onServerTick);
        com.ksorgh.yblknpc.registry.ModBlockEntities.init();
        com.ksorgh.yblknpc.registry.ModItems.initialize();
        com.ksorgh.yblknpc.spawn.NpcSpawnerBlock.init();
        com.ksorgh.yblknpc.spawn.SpawnRules.init();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(com.ksorgh.yblknpc.spawn.NpcRespawns::onServerTick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(com.ksorgh.yblknpc.spawn.NaturalSpawner::onServerTick);
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim,source,amount) ->
                !(source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker && com.ksorgh.yblknpc.entity.NpcBoss.encounterAlly(attacker,victim)));
        com.ksorgh.yblknpc.entity.NpcPersonality.init();
        com.ksorgh.yblknpc.role.RoleService.init();
        com.ksorgh.yblknpc.dialog.DialogManager.init();
        com.ksorgh.yblknpc.dialog.DialogService.init();
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> com.ksorgh.yblknpc.dialog.DialogService.forget(handler.player.getUUID()));
        com.ksorgh.yblknpc.script.ScriptLibrary.init();
        com.ksorgh.yblknpc.quest.QuestManager.init();
        com.ksorgh.yblknpc.quest.QuestService.init();
        com.ksorgh.yblknpc.trade.TradeService.onPurchase(com.ksorgh.yblknpc.script.ScriptEvents::onTrade);
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim,source,amount) -> !com.ksorgh.yblknpc.script.ScriptEvents.cancelDamage(victim,source,amount));
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register((victim,source,amount) -> !com.ksorgh.yblknpc.script.ScriptEvents.cancelDeath(victim,source));
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register(com.ksorgh.yblknpc.quest.QuestService::onDeath);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(com.ksorgh.yblknpc.quest.QuestService::onPlayerTick));
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler,sender,server) -> {
            com.ksorgh.yblknpc.quest.QuestService.sendLog(handler.player);
            com.ksorgh.yblknpc.quest.ExternalJournal.refresh(handler.player);
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> com.ksorgh.yblknpc.quest.QuestRewardChoices.logout(handler.player.getUUID()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> com.ksorgh.yblknpc.quest.QuestRewardChoices.stopped());
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register(com.ksorgh.yblknpc.entity.NpcPersonality::death);
        com.ksorgh.yblknpc.entity.NpcEditing.init();
        com.ksorgh.yblknpc.entity.PathEditing.init();
        com.ksorgh.yblknpc.entity.NpcActions.init();
        com.ksorgh.yblknpc.entity.NpcEditing.addContextProvider((player, ctx) -> ctx.put("Templates", com.ksorgh.yblknpc.spawn.NpcTemplates.indexList(player.server)));
        net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(com.ksorgh.yblknpc.registry.ModItems.NPC_WAND.get()));
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player,level,hand,target,hit) -> {
            var stack = player.getItemInHand(hand);
            return stack.getItem() instanceof com.ksorgh.yblknpc.item.NpcWandItem wand && wand.onLeftClickEntity(stack, player, target)
                    ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.PASS;
        });
        com.ksorgh.yblknpc.data.SharedFiles.init();
        com.ksorgh.yblknpc.registry.ModMenus.register();
        com.ksorgh.yblknpc.faction.ReputationBonuses.onRefresh(com.ksorgh.yblknpc.trade.TradeService::refreshReputation);
        com.ksorgh.yblknpc.spawn.NpcTemplates.init();
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof com.ksorgh.yblknpc.entity.NpcEntity && entity.level() instanceof net.minecraft.server.level.ServerLevel level)
                com.ksorgh.yblknpc.role.Recruiter.release(level, entity.getUUID());
        });
        com.ksorgh.yblknpc.fabric.FabricFactions.register();
        com.ksorgh.yblknpc.fabric.FabricEconomy.register();
        com.ksorgh.yblknpc.model.ModelSharing.init();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> com.ksorgh.yblknpc.model.ModelSharing.started());
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> com.ksorgh.yblknpc.model.ModelSharing.sendCatalog(handler.player));
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> com.ksorgh.yblknpc.model.ModelSharing.logout(handler.player.getUUID()));
        com.ksorgh.yblknpc.fabric.FabricNpcRegistry.register();
        NbtTransport.register();
        FabricPlayerData.register();
    }
}

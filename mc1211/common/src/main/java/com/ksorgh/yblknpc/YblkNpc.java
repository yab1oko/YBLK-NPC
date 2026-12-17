package com.ksorgh.yblknpc;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLEnvironment;
import com.ksorgh.yblknpc.client.ClientSetup;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.migration.LegacyMigration;
import com.ksorgh.yblknpc.data.PlayerDataEvents;
import com.ksorgh.yblknpc.data.SharedFiles;
import com.ksorgh.yblknpc.debug.NpcDebug;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.PathEditing;
import com.ksorgh.yblknpc.faction.FactionEvents;
import com.ksorgh.yblknpc.network.ModNetwork;
import com.ksorgh.yblknpc.registry.ModAttributes;
import com.ksorgh.yblknpc.registry.ModBlockEntities;
import com.ksorgh.yblknpc.registry.ModBlocks;
import com.ksorgh.yblknpc.registry.ModCreativeTabs;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.registry.ModItems;
import com.ksorgh.yblknpc.registry.ModMenus;
import com.ksorgh.yblknpc.loot.NpcLoot;
import com.ksorgh.yblknpc.dialog.DialogManager;
import com.ksorgh.yblknpc.dialog.DialogService;
import com.ksorgh.yblknpc.script.ScriptLibrary;
import com.ksorgh.yblknpc.quest.QuestManager;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.role.RoleService;
import com.ksorgh.yblknpc.spawn.NpcSpawnerBlock;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.spawn.SpawnRules;
import com.ksorgh.yblknpc.mail.MailManager;
import com.ksorgh.yblknpc.economy.CurrencySync;
import com.ksorgh.yblknpc.entity.NpcAdmin;

@Mod(YblkNpc.MODID)
public final class YblkNpc {
    public static final String MODID = "yblk_npc";

    public YblkNpc(IEventBus modBus,ModContainer context) {

        ModAttributes.ATTRIBUTES.register(modBus);
        ModEntities.ENTITY_TYPES.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModMenus.MENUS.register(modBus);

        modBus.addListener(ModEntities::onAttributeCreation);
        modBus.addListener(com.ksorgh.yblknpc.entity.NpcHealth::setup);
        modBus.addListener(com.ksorgh.yblknpc.entity.NpcHealth::config);
        // Settings of the version published under the earlier mod id are taken over when the configs load.
        modBus.addListener(LegacyMigration::onConfigLoading);
        modBus.addListener(EventPriority.LOWEST, LegacyMigration::onRegister);
        com.ksorgh.yblknpc.data.PlayerDataAccess.TYPES.register(modBus);
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) ->
            event.registerEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ENTITY, ModEntities.NPC.get(),
                (npc,side)->side==null && npc.isAlive()?npc.inventoryHandler():null));
        modBus.addListener(com.ksorgh.yblknpc.economy.ForgeCurrencyEvents::onConfigReloading);

        modBus.addListener(ModNetwork::register);
        CompatHooks.init(modBus);
        NpcEditing.init();
        com.ksorgh.yblknpc.data.NpcTransfer.init();
        SharedFiles.init();
        com.ksorgh.yblknpc.trade.TradeService.onPurchase(com.ksorgh.yblknpc.script.ScriptEvents::onTrade);
        com.ksorgh.yblknpc.faction.ReputationBonuses.onRefresh(com.ksorgh.yblknpc.trade.TradeService::refreshReputation);
        com.ksorgh.yblknpc.model.ModelSharing.init();
        NpcDebug.init();
        PathEditing.init();
        FactionEvents.init();
        NpcLoot.init();
        DialogManager.init();
        DialogService.init();
        ScriptLibrary.init();
        QuestManager.init();
        QuestService.init();
        RoleService.init();
        com.ksorgh.yblknpc.entity.NpcPersonality.init();
        NpcTemplates.init();
        NpcEditing.addContextProvider((player, editorContext) -> editorContext.put("Templates", NpcTemplates.indexList(player.server)));
        NpcSpawnerBlock.init();
        SpawnRules.init();
        MailManager.init();
        CurrencySync.init();
        NpcAdmin.init();

        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientSetup.init(context);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}

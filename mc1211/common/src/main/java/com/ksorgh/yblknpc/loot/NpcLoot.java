package com.ksorgh.yblknpc.loot;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.DropsData;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Custom NPC drops with conditions, plus delivering all drops straight to the killer if configured. */
@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class NpcLoot {
    private NpcLoot() {
    }

    public static void init() {
        NpcEditing.addContextProvider((player, context) -> context.put("LootTables", lootTableIds(player.server)));
    }

    /** Every loot table the server knows: vanilla, mods and datapacks. */
    private static ListTag lootTableIds(MinecraftServer server) {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : server.reloadableRegistries().getKeys(net.minecraft.core.registries.Registries.LOOT_TABLE)) {
            ids.add(id.toString());
        }
        ids.sort(null);
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(StringTag.valueOf(id)));
        return list;
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof NpcEntity npc) || !npc.drops().giveToKiller
                || !(event.getSource().getEntity() instanceof ServerPlayer killer)) {
            return;
        }
        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemEntity drop = it.next();
            ItemStack stack = drop.getItem();
            killer.getInventory().add(stack);
            if (stack.isEmpty()) {
                it.remove();
            }
        }
    }
}

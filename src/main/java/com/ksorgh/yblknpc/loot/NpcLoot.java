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
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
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
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class NpcLoot {
    private NpcLoot() {
    }

    public static void init() {
        NpcEditing.addContextProvider((player, context) -> context.put("LootTables", lootTableIds(player.server)));
    }

    /** Every loot table the server knows: vanilla, mods and datapacks. */
    private static ListTag lootTableIds(MinecraftServer server) {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : server.getLootData().getKeys(LootDataType.TABLE)) {
            ids.add(id.toString());
        }
        ids.sort(null);
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(StringTag.valueOf(id)));
        return list;
    }

    /** Rolls the NPC's own drop list. */
    public static void dropEntries(NpcEntity npc, DamageSource source, int looting) {
        DropsData drops = npc.drops();
        ServerPlayer killer = source.getEntity() instanceof ServerPlayer player ? player : null;
        for (DropsData.Entry entry : drops.entries) {
            if (entry.item.isEmpty() || !conditionsMet(npc, entry, source, killer, looting)) {
                continue;
            }
            if (npc.getRandom().nextFloat() >= entry.chance) {
                continue;
            }
            int count = Mth.randomBetweenInclusive(npc.getRandom(), entry.min, Math.max(entry.min, entry.max));
            if (entry.lootingBonus > 0 && looting > 0) {
                count += npc.getRandom().nextInt(looting * entry.lootingBonus + 1);
            }
            while (count > 0) {
                ItemStack stack = entry.item.copy();
                int portion = Math.min(count, stack.getMaxStackSize());
                stack.setCount(portion);
                npc.spawnAtLocation(stack);
                count -= portion;
            }
        }
    }

    private static boolean conditionsMet(NpcEntity npc, DropsData.Entry entry, DamageSource source, ServerPlayer killer, int looting) {
        if (entry.playerKillOnly && !(source.getEntity() instanceof Player)) {
            return false;
        }
        if (looting < entry.minLooting) {
            return false;
        }
        if (entry.minTier != null || entry.maxTier != null) {
            if (killer == null) {
                return false;
            }
            ReputationTier tier = Reputation.tier(killer, npc.factionId());
            if (entry.minTier != null && tier.ordinal() < entry.minTier.ordinal()) {
                return false;
            }
            if (entry.maxTier != null && tier.ordinal() > entry.maxTier.ordinal()) {
                return false;
            }
        }
        return true;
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

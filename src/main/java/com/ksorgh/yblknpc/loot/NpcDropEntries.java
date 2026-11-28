package com.ksorgh.yblknpc.loot;

import com.ksorgh.yblknpc.data.DropsData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class NpcDropEntries {
    private NpcDropEntries() {}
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

}

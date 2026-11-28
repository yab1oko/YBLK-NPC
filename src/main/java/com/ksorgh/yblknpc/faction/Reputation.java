package com.ksorgh.yblknpc.faction;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.FactionData;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.util.Lang;

/** Reading and changing player reputation; every change from kills, trades, dialogs, quests and scripts goes here. */
public final class Reputation {
    public static final int MIN = ReputationRules.MIN;
    public static final int MAX = ReputationRules.MAX;

    private Reputation() {
    }

    public static int get(ServerPlayer player, String factionId) {
        Faction faction = FactionManager.get(player.server).getOrNeutral(factionId);
        return PlayerNpcData.get(player).reputation(faction.id(), faction.defaultReputation);
    }

    public static ReputationTier tier(ServerPlayer player, String factionId) {
        var manager = FactionManager.get(player.server);
        return ReputationTier.of(get(player, factionId), manager.getOrNeutral(factionId).thresholds(manager.rules()));
    }

    public static void set(ServerPlayer player, String factionId, int value) {
        Faction faction = FactionManager.get(player.server).get(factionId);
        if (faction == null) {
            return;
        }
        int before = get(player, faction.id());
        int after = Mth.clamp(value, MIN, MAX);
        PlayerNpcData.get(player).setReputation(faction.id(), after);
        var limits = faction.thresholds(FactionManager.get(player.server).rules());
        if (ReputationTier.of(before, limits) != ReputationTier.of(after, limits)) ReputationBonuses.refresh(player);
        notifyChange(player, faction, before, after);
    }

    public static void add(ServerPlayer player, String factionId, int amount) {
        if (amount != 0) {
            set(player, factionId, (int)Mth.clamp((long)get(player, factionId) + amount, MIN, MAX));
        }
    }

    public static void onNpcKilled(ServerPlayer killer, NpcEntity npc) {
        FactionData data = npc.factionData();
        var manager = FactionManager.get(killer.server);
        Faction victim = manager.getOrNeutral(data.faction);
        applyKill(killer, manager, victim, data.customKill()
                ? ReputationRules.Kills.legacy(data.killReputation, data.affectRelated) : victim.kills(manager.rules()));
    }

    public static void applyKill(ServerPlayer killer, FactionManager manager, Faction victim, ReputationRules.Kills kills) {
        add(killer, victim.id(), kills.own());
        for (var relation : victim.relations().entrySet()) {
            if (relation.getKey().equals(victim.id()) || manager.get(relation.getKey()) == null) continue;
            if (relation.getValue() == Relation.ALLY) add(killer, relation.getKey(), kills.allies());
            if (relation.getValue() == Relation.ENEMY) add(killer, relation.getKey(), kills.enemies());
        }
    }

    private static void notifyChange(ServerPlayer player, Faction faction, int before, int after) {
        if (before == after || !ServerConfig.NOTIFY_REPUTATION.get()) {
            return;
        }
        int delta = after - before;
        int[] limits = faction.thresholds(FactionManager.get(player.server).rules());
        ReputationTier tier = ReputationTier.of(after, limits);
        Component amount = Component.literal((delta > 0 ? "+" : "") + delta)
                .withStyle(delta > 0 ? ChatFormatting.GREEN : ChatFormatting.RED);
        Component name = faction.displayName().copy().withStyle(style -> style.withColor(faction.color));
        Component tierName = tier.displayName().copy().withStyle(style -> style.withColor(tier.color()));
        player.displayClientMessage(Lang.msg("reputation.changed", name, amount, tierName), true);
        if (ReputationTier.of(before, limits) != tier) {
            player.sendSystemMessage(Lang.msg("reputation.tier_changed", name, tierName));
        }
    }
    public static boolean hostile(NpcEntity npc, ServerPlayer player) {
        Faction faction = FactionManager.get(player.server).getOrNeutral(npc.factionId());
        return faction.isHostileTo(Reputation.tier(player, faction.id()));
    }
}

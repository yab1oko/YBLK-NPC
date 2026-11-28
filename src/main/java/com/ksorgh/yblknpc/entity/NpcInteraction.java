package com.ksorgh.yblknpc.entity;

import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.dialog.DialogService;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.role.RoleService;
import com.ksorgh.yblknpc.script.ScriptEvents;
import com.ksorgh.yblknpc.trade.TradeService;

/**
 * What happens when a player right-clicks an NPC: talk objectives count, scripts may take over, then quests the
 * NPC's dialog does not deal with itself are turned in or offered, otherwise the first dialog whose conditions match
 * opens (at the line its entry points pick for the player), otherwise the role acts (bank, follower, transporter,
 * resource giver), and an NPC with offers trades.
 */
public final class NpcInteraction {
    private NpcInteraction() {
    }

    public static void interact(ServerPlayer player, NpcEntity npc) {
        NpcPersonality.greet(npc,player);
        QuestService.onTalk(player, npc);
        if (!Faction.NEUTRAL.equals(npc.factionId())) {
            PlayerNpcData.get(player).meetFaction(npc.factionId());
        }
        if (ScriptEvents.onInteract(npc, player)) {
            return;
        }
        DialogService.Pick dialog = DialogService.pick(player, npc);
        if (QuestService.interact(player, npc, quest -> dialog != null && dialog.tree().mentionsQuest(quest))) {
            return;
        }
        if (dialog != null && DialogService.open(player, npc, dialog.tree().id, dialog.node())) {
            return;
        }
        if (RoleService.interact(player, npc)) {
            return;
        }
        if (!npc.trades().offers.isEmpty()) {
            TradeService.open(player, npc);
        }
    }
}

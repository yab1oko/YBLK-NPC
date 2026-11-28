package com.ksorgh.yblknpc.client.render;

import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.Faction;

/** Decides the color of an NPC's name tag: an explicit color wins over the faction color. */
public final class NpcNameColors {
    private NpcNameColors() {
    }

    /** RGB color, or -1 to keep the name's own formatting. */
    public static int colorFor(NpcEntity npc) {
        AppearanceData appearance = npc.appearance();
        if (appearance.customNameColor) {
            return appearance.nameColor;
        }
        if (appearance.factionNameColor && !Faction.NEUTRAL.equals(npc.factionId())) {
            Faction faction = ClientFactions.get(npc.factionId());
            if (faction != null) {
                return faction.color;
            }
        }
        return -1;
    }
}

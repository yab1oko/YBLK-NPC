package com.ksorgh.yblknpc.script;

import java.util.Locale;

/** Moments an NPC script can react to. Event values are readable in texts as {event:name}. */
public enum ScriptEventType {
    /** A player right-clicks the NPC. The "cancel" action skips the dialog/role/trade. */
    INTERACT,
    /** The NPC took damage. Values: damage, source. */
    DAMAGED,
    /** The NPC died. Values: source. */
    DEATH,
    /** The NPC killed something. Values: victim, victim_type. */
    KILL,
    /** Repeats every few seconds while the NPC is loaded; the player is the nearest one, if any. */
    TIMER,
    /** A player chose a dialog response. Values: dialog, node, option. */
    DIALOG_OPTION,
    /** A player bought something. Values: offer. */
    TRADE,
    /** A player completed a quest given by this NPC. Values: quest. */
    QUEST_COMPLETE,
    SPAWN_POINT,
    SHIP_ORDER,
    SHIP_ARRIVE,
    SHIP_BLOCKED,
    SHIP_LANDED,
    FLEET_CHANGE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}

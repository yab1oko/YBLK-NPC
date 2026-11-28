package com.ksorgh.yblknpc.script.api;

import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.ScriptData;
import com.ksorgh.yblknpc.script.ScriptEventType;
import com.ksorgh.yblknpc.script.ScriptRuntime;

import java.util.List;
import java.util.UUID;

/**
 * The scripting API: what a script may see and do, independent of how scripts are written. The built-in rule
 * engine is one {@link Backend}; a JavaScript (or other) engine can be added later by implementing {@link Backend}
 * and exposing these objects to its scripts, without touching the rest of the mod.
 */
public final class ScriptApi {
    private ScriptApi() {
    }

    /** The NPC running the script. */
    public interface Npc {
        String getName();

        UUID getUuid();

        double getX();

        double getY();

        double getZ();

        float getHealth();

        float getMaxHealth();

        void setHealth(float health);

        boolean isAlive();

        String getFaction();

        void setFaction(String faction);

        void say(String text);

        void walkTo(double x, double y, double z);

        void startPath();

        void attack(@Nullable Player player);
    }

    /** A player taking part in the event. */
    public interface Player {
        String getName();

        UUID getUuid();

        double getX();

        double getY();

        double getZ();

        /** Counts items by id ({@code minecraft:stone}) in the inventory. */
        int countItem(String itemId);

        /** Gives an item given as SNBT ({@code {id:"minecraft:apple",Count:3b}}) or a plain id. */
        void giveItem(String item);

        /** Removes up to {@code count} items with this id; returns how many were removed. */
        int takeItem(String itemId, int count);

        int getReputation(String faction);

        void addReputation(String faction, int amount);

        boolean hasFlag(String flag);

        void setFlag(String flag, boolean value);

        double getVariable(String name);

        void setVariable(String name, double value);

        long getMoney();

        void setMoney(long money);

        void message(String text);

        void teleport(double x, double y, double z);

        /** One of not_started, active, ready, completed. */
        String getQuestState(String quest);
    }

    /** The world the event happens in. */
    public interface World {
        long getTime();

        boolean isDay();

        double getGlobal(String name);

        void setGlobal(String name, double value);

        void runCommand(String command);

        List<Player> getPlayersNear(double x, double y, double z, double radius);
    }

    /** The event itself: its type, its values and whether the default reaction is cancelled. */
    public interface Event {
        ScriptEventType getType();

        @Nullable
        String getValue(String key);

        void cancel();

        boolean isCancelled();
    }

    /** Everything a script call gets. */
    public record Environment(@Nullable Npc npc, @Nullable Player player, World world, Event event) {
    }

    /** A script engine. Registered in {@link com.ksorgh.yblknpc.script.ScriptBackends}. */
    public interface Backend {
        String id();

        /**
         * Runs whatever the NPC's script does for the event.
         *
         * @param script the NPC's script data (rules for the rule engine, {@code source} for text-based engines)
         */
        void handle(Environment environment, ScriptData script, ScriptRuntime runtime);
    }
}

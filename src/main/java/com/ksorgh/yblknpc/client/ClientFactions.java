package com.ksorgh.yblknpc.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.MobFactions;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client mirror of the world's factions and of the local player's own NPC data (reputation, quests, money). */
public final class ClientFactions {
    private static final Map<String, Faction> FACTIONS = new LinkedHashMap<>();
    private static final com.ksorgh.yblknpc.faction.ReputationRules RULES = new com.ksorgh.yblknpc.faction.ReputationRules();
    public static com.ksorgh.yblknpc.faction.ReputationRules rules() { return RULES; }

    private static final MobFactions MOBS = new MobFactions();
    private static final PlayerNpcData PLAYER = new PlayerNpcData();
    private static int version;

    private ClientFactions() {
    }

    public static void onFactions(CompoundTag tag) {
        RULES.load(tag.getCompound("ReputationRules"));
        FACTIONS.clear();
        ListTag list = tag.getList("Factions", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Faction faction = Faction.load(list.getCompound(i));
            if (faction != null) {
                FACTIONS.put(faction.id(), faction);
            }
        }
        MOBS.load(tag.getCompound("Mobs"));
        version++;
    }

    /** The world's mob faction settings. */
    public static MobFactions mobs() {
        return MOBS;
    }

    public static void onPlayerData(CompoundTag tag) {
        PLAYER.load(tag);
        PLAYER.consumeDirty();
        version++;
    }

    /** Changes whenever new data arrives, so open screens can refresh. */
    public static int version() {
        return version;
    }

    public static List<Faction> all() {
        return new ArrayList<>(FACTIONS.values());
    }

    @Nullable
    public static Faction get(String id) {
        return FACTIONS.get(id);
    }

    public static PlayerNpcData player() {
        return PLAYER;
    }

    /** What the local player can pay with: carried currency items and the wallet. */
    public static long balance() {
        LocalPlayer player = Minecraft.getInstance().player;
        return PLAYER.money() + (player != null ? Currency.carried(player) : 0L);
    }

    /** The local player's reputation with a faction, including the faction default. */
    public static int reputation(String id) {
        Faction faction = FACTIONS.get(id);
        return PLAYER.reputation(id, faction != null ? faction.defaultReputation : 0);
    }
}

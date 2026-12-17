package com.ksorgh.yblknpc.compat;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.compat.bettercombat.BetterCombatBridge;
import net.minecraft.world.entity.LivingEntity;
import net.fabricmc.loader.api.FabricLoader;

public final class CompatHooks {
    public static java.util.List<String> missingSpells(net.minecraft.nbt.CompoundTag magic) { return java.util.List.of(); }
    public static final String EPIC_FIGHT = "epicfight";
    public static final String TACZ = "tacz";
    public static final String CGM = "cgm";
    public static final String GECKOLIB = "geckolib";
    public static final String BETTER_COMBAT = "bettercombat";
    public static boolean curioMayPlace(net.minecraft.world.entity.LivingEntity wearer, String id, int index, net.minecraft.world.item.ItemStack item) {
        return false; // Fabric has no Curios slot groups.
    }
    public static boolean isLoaded(String id) { return FabricLoader.getInstance().isModLoaded(id); }
    public static boolean betterCombat(NpcEntity npc) {
        // Disguises always use their own mob animations. Player animation libraries cannot animate Geo bones
        // or vanilla mob models, even when the held weapon happens to have Better Combat attacks.
        return npc.appearance().model != AppearanceData.Model.ENTITY && npc.appearance().model != AppearanceData.Model.IMPORTED && npc.combat().useBetterCombat
                && isLoaded(BETTER_COMBAT) && BetterCombatBridge.handles(npc);
    }

    public static double betterCombatRange(NpcEntity npc) {
        return BetterCombatBridge.attackRange(npc);
    }

    /** Starts the next Better Combat attack; the result is passed back to the methods below (null if none). */
    @org.jetbrains.annotations.Nullable
    public static Object startBetterCombatSwing(NpcEntity npc, int combo) {
        return BetterCombatBridge.start(npc, combo);
    }

    /** Whole ticks the attack takes before the next one may start. */
    public static int swingLength(Object swing) {
        return (int) Math.ceil(((BetterCombatBridge.Swing) swing).length());
    }

    public static int swingUpswing(Object swing) {
        return ((BetterCombatBridge.Swing) swing).upswingTicks();
    }

    public static int swingComboReset(Object swing) {
        return BetterCombatBridge.comboReset(((BetterCombatBridge.Swing) swing).length());
    }

    public static void hitBetterCombatSwing(NpcEntity npc, Object swing, LivingEntity target) {
        BetterCombatBridge.hit(npc, (BetterCombatBridge.Swing) swing, target);
    }

    // The Forge-only spellcasting integration has no Fabric entrypoint.
    public static void addSpellGoal(NpcEntity npc) {}

    public static void onMeleeSwing(NpcEntity npc, int combo) {}
    public static boolean epicFightHandlesDamage(NpcEntity npc) { return false; }
}

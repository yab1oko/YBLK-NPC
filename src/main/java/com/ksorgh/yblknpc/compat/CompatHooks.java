package com.ksorgh.yblknpc.compat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.compat.bettercombat.BetterCombatBridge;
import com.ksorgh.yblknpc.compat.epicfight.EpicFightBridge;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.CurioSlots;

import java.util.List;

/**
 * The only entry point from mod code to optional integrations. Each check reads {@link ModList} first, so the
 * bridge classes (which reference the other mods' classes) are loaded only when those mods are installed.
 */
public final class CompatHooks {
    public static void addSpellGoal(NpcEntity npc) {
        if (isLoaded("irons_spellbooks")) com.ksorgh.yblknpc.compat.irons.IronsBridge.addGoal(npc);
    }

    public static java.util.List<String> missingSpells(net.minecraft.nbt.CompoundTag magic) { return com.ksorgh.yblknpc.compat.irons.IronsBridge.missingSpells(magic); }
    public static final String BETTER_COMBAT = "bettercombat";
    public static final String EPIC_FIGHT = "epicfight";
    public static final String TACZ = "tacz";
    public static final String CGM = "cgm";
    public static final String CURIOS = "curios";
    public static final String GECKOLIB = "geckolib";

    private CompatHooks() {
    }

    public static boolean isLoaded(String modId) {
        return ModList.get() != null && ModList.get().isLoaded(modId);
    }

    /** Called from the mod constructor. */
    public static void init(IEventBus modBus) {
        if(isLoaded("irons_spellbooks")){com.ksorgh.yblknpc.compat.irons.IronsBridge.init();if(FMLEnvironment.dist.isClient())NpcEntity.addClientTicker(com.ksorgh.yblknpc.compat.irons.client.NpcSpellAnimations::tick);}
        if (isLoaded(EPIC_FIGHT)) {
            EpicFightBridge.init(modBus);
            if (FMLEnvironment.dist.isClient()) {
                com.ksorgh.yblknpc.compat.epicfight.EpicFightClientBridge.init(modBus);
            }
        }
        if (isLoaded(BETTER_COMBAT) && FMLEnvironment.dist.isClient()) {
            com.ksorgh.yblknpc.compat.bettercombat.client.BetterCombatClientBridge.init();
        }
        if (isLoaded(TACZ)) {
            com.ksorgh.yblknpc.compat.tacz.TaczBridge.init();
        }
        if (isLoaded(CGM)) {
            com.ksorgh.yblknpc.compat.cgm.CgmBridge.init();
        }
        if (isLoaded(CURIOS)) {
            com.ksorgh.yblknpc.compat.curios.CuriosBridge.init();
            if (FMLEnvironment.dist.isClient()) {
                com.ksorgh.yblknpc.compat.curios.CuriosClientBridge.init(modBus);
            }
        }
    }

    // ---- Curios ------------------------------------------------------------------------------------------------

    /** The curio slot types players have in this modpack, which NPCs use too; empty without Curios. */
    public static List<CurioSlots.Group> curioLayout(LivingEntity entity) {
        return isLoaded(CURIOS) ? com.ksorgh.yblknpc.compat.curios.CuriosBridge.layout(entity.level()) : List.of();
    }

    public static boolean curioMayPlace(LivingEntity entity, String id, int index, ItemStack stack) {
        return isLoaded(CURIOS) && com.ksorgh.yblknpc.compat.curios.CuriosBridge.mayPlace(entity, id, index, stack);
    }

    /** Every server tick: effects of the NPC's worn curios. */
    public static void tickCurios(NpcEntity npc) {
        if (isLoaded(CURIOS)) {
            com.ksorgh.yblknpc.compat.curios.CuriosBridge.tick(npc);
        }
    }

    /** The NPC died set to drop its equipment: curios follow their drop rules (all drop if Curios was removed). */
    public static void dropCurios(NpcEntity npc, DamageSource source, int looting, boolean recentlyHit) {
        if (isLoaded(CURIOS)) {
            com.ksorgh.yblknpc.compat.curios.CuriosBridge.dropCurios(npc, source, looting, recentlyHit);
            return;
        }
        npc.curios().all().values().forEach(stacks -> {
            for (int i = 0; i < stacks.size(); i++) {
                if (!stacks.get(i).isEmpty()) {
                    npc.spawnAtLocation(stacks.get(i).copy());
                    stacks.set(i, ItemStack.EMPTY);
                }
            }
        });
    }

    /**
     * Whether this NPC attacks the Better Combat way: switched on for it, Better Combat installed, its weapon has
     * Better Combat attacks, and Epic Fight is not animating it instead.
     */
    public static boolean betterCombat(NpcEntity npc) {
        // Disguises always use their own mob animations. Player animation libraries cannot animate Geo bones
        // or vanilla mob models, even when the held weapon happens to have Better Combat attacks.
        return npc.appearance().model != AppearanceData.Model.ENTITY && npc.appearance().model != AppearanceData.Model.IMPORTED && npc.combat().useBetterCombat
                && isLoaded(BETTER_COMBAT) && !epicFightActive(npc) && BetterCombatBridge.handles(npc);
    }

    public static double betterCombatRange(NpcEntity npc) {
        return BetterCombatBridge.attackRange(npc);
    }

    /** Starts the next Better Combat attack; the result is passed back to the methods below (null if none). */
    @Nullable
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

    /** A plain swing started: Epic Fight plays its attack animation for it when it animates this NPC. */
    public static void onMeleeSwing(NpcEntity npc, int combo) {
        if (epicFightActive(npc)) {
            boolean twoHanded = isLoaded(BETTER_COMBAT) && BetterCombatBridge.isTwoHanded(npc.getMainHandItem());
            EpicFightBridge.playAttack(npc, combo, twoHanded);
        }
    }

    /** Strips NPC-only state (such as TaCZ dummy ammunition) from an item the NPC drops. */
    public static ItemStack cleanDroppedItem(ItemStack stack) {
        if (isLoaded(TACZ)) {
            com.ksorgh.yblknpc.compat.tacz.TaczBridge.cleanDroppedGun(stack);
        }
        return stack;
    }

    /** Epic Fight animates (and renders) this NPC: enabled for it, installed, and not disguised. */
    public static boolean epicFightActive(NpcEntity npc) {
        return npc.combat().useEpicFight && npc.appearance().model != AppearanceData.Model.ENTITY && npc.appearance().model != AppearanceData.Model.IMPORTED && isLoaded(EPIC_FIGHT)
                && EpicFightBridge.hasPatch(npc);
    }

    /** Epic Fight attack animations hit on their own, so the melee goal must not deal the damage a second time. */
    public static boolean epicFightHandlesDamage(NpcEntity npc) {
        return epicFightActive(npc) && EpicFightBridge.lastAttackPlayed(npc);
    }
}

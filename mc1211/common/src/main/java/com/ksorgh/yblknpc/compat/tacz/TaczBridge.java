package com.ksorgh.yblknpc.compat.tacz;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.ai.combat.ranged.GunAim;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * NPCs shooting Timeless and Classics Zero guns through TaCZ's public {@link IGunOperator} API, which TaCZ adds to
 * every living entity. Shooting, fire rate, recoil spread, reloading (from the NPC's inventory, which is exposed as
 * an item handler), sounds and animations are all TaCZ's own. Only loaded when TaCZ is installed.
 */
public final class TaczBridge {
    /** Dummy ammo given to guns of NPCs with infinite ammo; removed again when the gun is dropped. */
    private static final int INFINITE_RESERVE = 999;

    private TaczBridge() {
    }

    public static void init() {
        RangedWeapons.registerFirst(new TaczGun());
    }

    /** Removes the NPC-only dummy ammunition from a gun that leaves the NPC. */
    public static void cleanDroppedGun(ItemStack stack) {
        if (IGun.getIGunOrNull(stack) != null && com.ksorgh.yblknpc.platform.StackData.data(stack) != null) {
            CompoundTag tag = com.ksorgh.yblknpc.platform.StackData.data(stack);
            tag.remove("DummyAmmo");
            tag.remove("MaxDummyAmmo");
        }
    }

    private static final class TaczGun implements RangedWeapon {
        @Override
        public boolean matches(ItemStack stack) {
            return IGun.getIGunOrNull(stack) != null;
        }

        @Override
        public float range(NpcEntity npc, ItemStack stack) {
            return npc.combat().gunRange;
        }

        @Override
        public float preferredRange(NpcEntity npc, ItemStack stack) {
            return npc.combat().gunPreferredRange;
        }

        @Override
        public boolean isUsable(NpcEntity npc, ItemStack stack) {
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null) {
                return false;
            }
            if (gun.getCurrentAmmoCount(stack) > 0 || gun.hasBulletInBarrel(stack) || npc.inventorySettings().infiniteAmmo) {
                return true;
            }
            if (gun.useInventoryAmmo(stack)) {
                // Fed straight from the inventory: there is no magazine to reload.
                return gun.hasInventoryAmmo(npc, stack, false);
            }
            return stack.getItem() instanceof AbstractGunItem gunItem && gunItem.canReload(npc, stack);
        }

        @Override
        public String key(ItemStack stack) {
            IGun gun = IGun.getIGunOrNull(stack);
            return gun != null ? "tacz:" + gun.getGunId(stack) : RangedWeapon.super.key(stack);
        }

        /** Drawing the gun takes its draw time before TaCZ lets it fire. */
        @Override
        public void equip(NpcEntity npc, ItemStack stack, RangedState state) {
            IGunOperator.fromLivingEntity(npc).draw(npc::getMainHandItem);
        }

        @Override
        public boolean isReloading(NpcEntity npc, ItemStack stack, RangedState state) {
            return IGunOperator.fromLivingEntity(npc).getSynReloadState().getStateType().isReloading();
        }

        @Override
        public void stop(NpcEntity npc, ItemStack stack, RangedState state) {
            IGunOperator.fromLivingEntity(npc).aim(false);
        }

        @Override
        public void tick(NpcEntity npc, ItemStack stack, LivingEntity target, RangedState state, boolean canSee) {
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null) {
                return;
            }
            IGunOperator operator = IGunOperator.fromLivingEntity(npc);
            // TaCZ sets up players only. Once per entity (after spawning, loading or a dimension change) is enough:
            // initializing again would wipe TaCZ's own fire rate, reload and bolt timers.
            if (operator.getDataHolder().currentGunItem == null) {
                operator.initialData();
            }
            long now = npc.level().getGameTime();
            // TaCZ's reload, bolt and draw timers run on their own meanwhile, overlapping the NPC's shot delay.
            if (operator.getSynReloadState().getStateType().isReloading()) {
                return;
            }
            boolean inventoryFed = gun.useInventoryAmmo(stack);
            if (!inventoryFed && gun.getCurrentAmmoCount(stack) <= 0 && !gun.hasBulletInBarrel(stack)) {
                if (npc.inventorySettings().infiniteAmmo && gun.getDummyAmmoAmount(stack) < INFINITE_RESERVE) {
                    gun.setDummyAmmoAmount(stack, INFINITE_RESERVE);
                }
                operator.reload();
                state.burst = 0;
                return;
            }
            operator.aim(true);
            if (!canSee || !state.ready(now)) {
                return;
            }
            FireMode mode = gun.getFireMode(stack);
            float[] angles = GunAim.aimAt(npc, target);
            ShootResult result = operator.shoot(() -> angles[0], () -> angles[1]);
            switch (result) {
                case SUCCESS -> GunAim.afterShot(npc, state, now, naturalInterval(npc, stack, gun, mode), mode == FireMode.AUTO);
                case NEED_BOLT -> operator.bolt();
                case NO_AMMO -> {
                    if (!inventoryFed) {
                        operator.reload();
                    }
                }
                default -> {
                    // Still cooling down, drawing, bolting or overheated: TaCZ decides, the NPC tries again next tick.
                }
            }
        }

        /** Ticks the gun itself needs between shots (between bursts in burst mode), with attachments and heat. */
        private static int naturalInterval(NpcEntity npc, ItemStack stack, IGun gun, FireMode mode) {
            return TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                    .map(CommonGunIndex::getGunData)
                    .map(data -> GunAim.ticks(mode == FireMode.BURST ? (long) (data.getBurstData().getMinInterval() * 1000.0)
                            : data.getShootInterval(npc, mode, stack)))
                    .orElse(10);
        }
    }
}

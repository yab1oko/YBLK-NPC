package com.ksorgh.yblknpc.compat.cgm;

import com.mrcrayfish.framework.api.network.LevelLocation;
import com.mrcrayfish.guns.common.Gun;
import com.mrcrayfish.guns.common.ProjectileManager;
import com.mrcrayfish.guns.entity.ProjectileEntity;
import com.mrcrayfish.guns.interfaces.IProjectileFactory;
import com.mrcrayfish.guns.item.GunItem;
import com.mrcrayfish.guns.network.PacketHandler;
import com.mrcrayfish.guns.network.message.S2CMessageBulletTrail;
import com.mrcrayfish.guns.network.message.S2CMessageGunSound;
import com.mrcrayfish.guns.util.GunEnchantmentHelper;
import com.mrcrayfish.guns.util.GunModifierHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.ksorgh.yblknpc.ai.combat.ranged.GunAim;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedState;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapon;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.NpcInventory;

/**
 * NPCs shooting MrCrayfish's Gun Mod guns (the 1.20.1 "Unofficial" port; there is no official 1.20.1 build).
 * The mod has no API for non-player shooters: its shoot handler and reload tracker are player-only. This class
 * therefore uses only the mod's public building blocks: the gun data, the projectile factory and its own sound and
 * bullet trail messages, replicating what the player shoot handler does. Reloading is done here, by filling the
 * gun's ammo count from matching ammo items in the NPC's inventory. Only loaded when the mod is installed.
 */
public final class CgmBridge {
    private static final String AMMO_COUNT = "AmmoCount";

    private CgmBridge() {
    }

    public static void init() {
        RangedWeapons.registerFirst(new CgmGun());
    }

    private static final class CgmGun implements RangedWeapon {
        @Override
        public boolean matches(ItemStack stack) {
            return stack.getItem() instanceof GunItem;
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
            if (!(stack.getItem() instanceof GunItem item)) {
                return false;
            }
            return Gun.hasAmmo(stack) || npc.inventorySettings().infiniteAmmo || findAmmo(npc, item.getModifiedGun(stack)) >= 0;
        }

        @Override
        public boolean isReloading(NpcEntity npc, ItemStack stack, RangedState state) {
            return state.reloading;
        }

        @Override
        public void tick(NpcEntity npc, ItemStack stack, LivingEntity target, RangedState state, boolean canSee) {
            if (!(stack.getItem() instanceof GunItem item)) {
                return;
            }
            Gun gun = item.getModifiedGun(stack);
            long now = npc.level().getGameTime();
            if (state.reloading) {
                tickReload(npc, stack, gun, state, now);
                return;
            }
            if (!Gun.hasAmmo(stack)) {
                if (npc.inventorySettings().infiniteAmmo || findAmmo(npc, gun) >= 0) {
                    state.reloading = true;
                    state.nextLoad = now + GunEnchantmentHelper.getReloadInterval(stack);
                    state.burst = 0;
                }
                return;
            }
            if (!canSee || !state.ready(now)) {
                return;
            }
            float walkingYaw = npc.getYRot();
            boolean walking = npc.getNavigation().isInProgress();
            float[] aim = GunAim.aimAt(npc, target);
            int rate;
            try {
                // CGM projectile factories sample the shooter's yaw synchronously.
                npc.setYRot(aim[1]);
                rate = fire(npc, stack, item, gun);
            } finally {
                if (walking) npc.setYRot(walkingYaw);
            }
            GunAim.afterShot(npc, state, now, Math.max(1, rate), gun.getGeneral().isAuto());
        }

        /** Mirrors the player shoot handler for a non-player shooter; returns the cooldown in ticks. */
        private static int fire(NpcEntity npc, ItemStack stack, GunItem item, Gun gun) {
            Level level = npc.level();
            Gun.Projectile projectile = gun.getProjectile();
            int count = Math.max(1, gun.getGeneral().getProjectileAmount());
            ProjectileEntity[] spawned = new ProjectileEntity[count];
            IProjectileFactory factory = ProjectileManager.getInstance().getFactory(projectile.getItem());
            for (int i = 0; i < count; i++) {
                ProjectileEntity bullet = factory.create(level, npc, stack, item, gun);
                bullet.setWeapon(stack);
                bullet.setAdditionalDamage(Gun.getAdditionalDamage(stack));
                level.addFreshEntity(bullet);
                spawned[i] = bullet;
                bullet.tick();
            }
            double x = npc.getX();
            double y = npc.getEyeY();
            double z = npc.getZ();
            if (!projectile.isVisible()) {
                // The trail message encodes its particle, so it must never be null.
                S2CMessageBulletTrail trail = new S2CMessageBulletTrail(spawned, projectile, npc.getId(),
                        GunEnchantmentHelper.getParticle(stack));
                PacketHandler.getPlayChannel().sendToNearbyPlayers(() -> LevelLocation.create(level, x, y, z, 256.0), trail);
            }
            ResourceLocation sound = GunModifierHelper.isSilencedFire(stack) ? gun.getSounds().getSilencedFire() : gun.getSounds().getFire();
            if (sound != null) {
                S2CMessageGunSound message = new S2CMessageGunSound(sound, SoundSource.HOSTILE, (float) x, (float) y, (float) z,
                        GunModifierHelper.getFireSoundVolume(stack), 0.9F + npc.getRandom().nextFloat() * 0.2F, npc.getId(),
                        gun.getDisplay().getFlash() != null, false);
                PacketHandler.getPlayChannel().sendToNearbyPlayers(() -> LevelLocation.create(level, x, y, z, 64.0), message);
            }
            CompoundTag tag = stack.getOrCreateTag();
            if (!npc.inventorySettings().infiniteAmmo && !tag.getBoolean("IgnoreAmmo")) {
                tag.putInt(AMMO_COUNT, Math.max(0, tag.getInt(AMMO_COUNT) - 1));
            }
            return GunModifierHelper.getModifiedRate(stack, GunEnchantmentHelper.getRate(stack, gun));
        }

        /** Loads a few rounds every reload interval, like the player reload, until full or out of ammo. */
        private static void tickReload(NpcEntity npc, ItemStack stack, Gun gun, RangedState state, long now) {
            if (now < state.nextLoad) {
                return;
            }
            state.nextLoad = now + GunEnchantmentHelper.getReloadInterval(stack);
            CompoundTag tag = stack.getOrCreateTag();
            int capacity = GunEnchantmentHelper.getAmmoCapacity(stack, gun);
            int current = tag.getInt(AMMO_COUNT);
            int wanted = Math.min(gun.getGeneral().getReloadAmount(), capacity - current);
            int loaded = npc.inventorySettings().infiniteAmmo ? wanted : takeAmmo(npc, gun, wanted);
            if (loaded > 0) {
                tag.putInt(AMMO_COUNT, current + loaded);
                playSound(npc, gun.getSounds().getReload());
            }
            if (loaded <= 0 || current + loaded >= capacity) {
                state.reloading = false;
                playSound(npc, gun.getSounds().getCock());
            }
        }

        private static void playSound(NpcEntity npc, ResourceLocation sound) {
            if (sound == null) {
                return;
            }
            Level level = npc.level();
            double x = npc.getX();
            double y = npc.getEyeY();
            double z = npc.getZ();
            S2CMessageGunSound message = new S2CMessageGunSound(sound, SoundSource.HOSTILE, (float) x, (float) y, (float) z,
                    1.0F, 1.0F, npc.getId(), false, true);
            PacketHandler.getPlayChannel().sendToNearbyPlayers(() -> LevelLocation.create(level, x, y, z, 16.0), message);
        }

        private static int findAmmo(NpcEntity npc, Gun gun) {
            ResourceLocation ammo = gun.getProjectile().getItem();
            return npc.inventory().find(stack -> Gun.isAmmo(stack, ammo));
        }

        private static int takeAmmo(NpcEntity npc, Gun gun, int wanted) {
            NpcInventory inventory = npc.inventory();
            int taken = 0;
            while (taken < wanted) {
                int slot = findAmmo(npc, gun);
                if (slot < 0) {
                    break;
                }
                ItemStack ammo = inventory.getItem(slot);
                int amount = Math.min(wanted - taken, ammo.getCount());
                ammo.shrink(amount);
                taken += amount;
            }
            inventory.setChanged();
            return taken;
        }
    }
}

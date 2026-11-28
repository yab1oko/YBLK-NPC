package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;

/** The "Combat" tab: whom the NPC fights and how. */
public final class CombatData implements SectionData {
    public enum Style { AUTO, MELEE, RANGED }
    public final CombatRoleData role=new CombatRoleData();
    public final BossData boss=new BossData();

    public boolean enabled = true;
    public boolean retaliate = true;
    public boolean attackHostilePlayers = true;
    public boolean attackEnemyNpcs = true;
    public boolean attackHostileMobs;
    public boolean defendAllies = true;
    public float aggroRadius = 16.0F;
    public Style style = Style.AUTO;
    /** Multiplies the melee attack rate given by the weapon. */
    public float attackSpeed = 1.0F;
    public float chaseSpeed = 1.2F;
    public int rangedCooldown = 20;
    public float rangedRange = 16.0F;
    public float preferredRange = 8.0F;
    public boolean strafe = true;
    /** Below this fraction of max health the NPC flees; 0 disables retreating. */
    public float retreatHealth;
    public boolean returnToPost = true;
    public boolean useBetterCombat = true;
    public boolean useEpicFight = true;
    // Guns (TaCZ, MrCrayfish's Gun Mod)
    public float gunRange = 32.0F;
    public float gunPreferredRange = 14.0F;
    public boolean coverWhileReloading = true;
    public int burstLength = 4;
    public int burstPause = 20;

    public CombatData copy() {
        CombatData copy = new CombatData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.put("CombatRole",role.toTag());
        tag.put("Boss",boss.toTag());
        tag.putBoolean("Enabled", enabled);
        tag.putBoolean("Retaliate", retaliate);
        tag.putBoolean("AttackHostilePlayers", attackHostilePlayers);
        tag.putBoolean("AttackEnemyNpcs", attackEnemyNpcs);
        tag.putBoolean("AttackHostileMobs", attackHostileMobs);
        tag.putBoolean("DefendAllies", defendAllies);
        tag.putFloat("AggroRadius", aggroRadius);
        NbtUtil.putEnum(tag, "Style", style);
        tag.putFloat("AttackSpeed", attackSpeed);
        tag.putFloat("ChaseSpeed", chaseSpeed);
        tag.putInt("RangedCooldown", rangedCooldown);
        tag.putFloat("RangedRange", rangedRange);
        tag.putFloat("PreferredRange", preferredRange);
        tag.putBoolean("Strafe", strafe);
        tag.putFloat("RetreatHealth", retreatHealth);
        tag.putBoolean("ReturnToPost", returnToPost);
        tag.putBoolean("UseBetterCombat", useBetterCombat);
        tag.putBoolean("UseEpicFight", useEpicFight);
        tag.putFloat("GunRange", gunRange);
        tag.putFloat("GunPreferredRange", gunPreferredRange);
        tag.putBoolean("CoverWhileReloading", coverWhileReloading);
        tag.putInt("BurstLength", burstLength);
        tag.putInt("BurstPause", burstPause);
    }

    @Override
    public void load(CompoundTag tag) {
        role.load(tag.getCompound("CombatRole"));
        boss.load(tag.getCompound("Boss"));
        enabled = NbtUtil.getBool(tag, "Enabled", true);
        retaliate = NbtUtil.getBool(tag, "Retaliate", true);
        attackHostilePlayers = NbtUtil.getBool(tag, "AttackHostilePlayers", true);
        attackEnemyNpcs = NbtUtil.getBool(tag, "AttackEnemyNpcs", true);
        attackHostileMobs = tag.getBoolean("AttackHostileMobs");
        defendAllies = NbtUtil.getBool(tag, "DefendAllies", true);
        aggroRadius = NbtUtil.getFloat(tag, "AggroRadius", 16.0F, 2.0F, 64.0F);
        style = NbtUtil.getEnum(tag, "Style", Style.AUTO);
        attackSpeed = NbtUtil.getFloat(tag, "AttackSpeed", 1.0F, 0.2F, 5.0F);
        chaseSpeed = NbtUtil.getFloat(tag, "ChaseSpeed", 1.2F, 0.3F, 3.0F);
        rangedCooldown = NbtUtil.getInt(tag, "RangedCooldown", 20, 2, 200);
        rangedRange = NbtUtil.getFloat(tag, "RangedRange", 16.0F, 4.0F, 64.0F);
        preferredRange = NbtUtil.getFloat(tag, "PreferredRange", 8.0F, 2.0F, 32.0F);
        strafe = NbtUtil.getBool(tag, "Strafe", true);
        retreatHealth = NbtUtil.getFloat(tag, "RetreatHealth", 0.0F, 0.0F, 0.9F);
        returnToPost = NbtUtil.getBool(tag, "ReturnToPost", true);
        useBetterCombat = NbtUtil.getBool(tag, "UseBetterCombat", true);
        useEpicFight = NbtUtil.getBool(tag, "UseEpicFight", true);
        gunRange = NbtUtil.getFloat(tag, "GunRange", 32.0F, 4.0F, 128.0F);
        gunPreferredRange = NbtUtil.getFloat(tag, "GunPreferredRange", 14.0F, 2.0F, 64.0F);
        coverWhileReloading = NbtUtil.getBool(tag, "CoverWhileReloading", true);
        burstLength = NbtUtil.getInt(tag, "BurstLength", 4, 1, 64);
        burstPause = NbtUtil.getInt(tag, "BurstPause", 20, 0, 200);
    }
}

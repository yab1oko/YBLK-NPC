package com.ksorgh.yblknpc.data;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.ksorgh.yblknpc.entity.NameVisibility;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModAttributes;

import java.util.ArrayList;
import java.util.List;

/**
 * The "Stats" tab: name, flags, base attribute values and damage resistances. Attribute values are not stored
 * here but read from and written to the entity's real attributes, so {@code /attribute} and the editor agree.
 */
public final class StatsData implements SectionData {
    public static final String DEFAULT_NAME_KEY = "entity.yblk_npc.npc.default_name";
    public static final int MAX_RESISTANCES = 32;

    public String name = "";
    public NameVisibility nameVisibility = NameVisibility.ALWAYS;
    public boolean invulnerable;
    public boolean immovable;
    public double maxHealth = 20.0;
    /** An explicit edit of the HP field refills even when a legacy NPC already has that attribute base. */
    public boolean refillHealth;
    public double attackDamage = 2.0;
    public double movementSpeed = 0.25;
    public double armor;
    public double armorToughness;
    public double knockbackResistance;
    public double followRange = 32.0;
    public double attackKnockback;
    public double regeneration;
    public double accuracy = 0.8;
    public final List<Resistance> resistances = new ArrayList<>();

    /**
     * Damage multiplier for a damage type ({@code minecraft:arrow}) or a damage type tag
     * ({@code #minecraft:is_projectile}): 0 = immune, 0.5 = half damage, 2 = double damage.
     */
    public static final class Resistance {
        public String type;
        public float multiplier;

        public Resistance(String type, float multiplier) {
            this.type = type;
            this.multiplier = multiplier;
        }

        public boolean matches(DamageSource source) {
            if (type.startsWith("#")) {
                ResourceLocation id = ResourceLocation.tryParse(type.substring(1));
                return id != null && source.is(TagKey.create(Registries.DAMAGE_TYPE, id));
            }
            ResourceLocation id = ResourceLocation.tryParse(type);
            return id != null && source.typeHolder().is(id);
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Type", type);
            tag.putFloat("Multiplier", multiplier);
            return tag;
        }

        static Resistance fromTag(CompoundTag tag) {
            return new Resistance(NbtUtil.getString(tag, "Type", "minecraft:generic", 128),
                    NbtUtil.getFloat(tag, "Multiplier", 1.0F, 0.0F, 100.0F));
        }
    }

    public static StatsData capture(NpcEntity npc) {
        StatsData data = new StatsData();
        Component custom = npc.getCustomName();
        boolean isDefault = custom == null
                || custom.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(DEFAULT_NAME_KEY);
        data.name = isDefault ? "" : custom.getString();
        data.nameVisibility = npc.getNameVisibility();
        data.invulnerable = npc.isInvulnerable();
        data.immovable = npc.isImmovable();
        data.maxHealth = base(npc, Attributes.MAX_HEALTH);
        data.attackDamage = base(npc, Attributes.ATTACK_DAMAGE);
        data.movementSpeed = base(npc, Attributes.MOVEMENT_SPEED);
        data.armor = base(npc, Attributes.ARMOR);
        data.armorToughness = base(npc, Attributes.ARMOR_TOUGHNESS);
        data.knockbackResistance = base(npc, Attributes.KNOCKBACK_RESISTANCE);
        data.followRange = base(npc, Attributes.FOLLOW_RANGE);
        data.attackKnockback = base(npc, Attributes.ATTACK_KNOCKBACK);
        data.regeneration = base(npc, ModAttributes.REGENERATION);
        data.accuracy = base(npc, ModAttributes.ACCURACY);
        for (Resistance resistance : npc.resistances()) {
            data.resistances.add(new Resistance(resistance.type, resistance.multiplier));
        }
        return data;
    }

    public void apply(NpcEntity npc) {
        npc.setCustomName(name.isBlank() ? Component.translatable(DEFAULT_NAME_KEY) : Component.literal(name.strip()));
        npc.setNameVisibility(nameVisibility);
        npc.setInvulnerable(invulnerable);
        npc.setImmovable(immovable);
        double health = Double.isFinite(maxHealth) ? Math.max(1, Math.min(com.ksorgh.yblknpc.entity.NpcHealth.limit(), maxHealth)) : 20;
        com.ksorgh.yblknpc.entity.NpcHealth.ensureCapacity(health);
        boolean changedHealth = Double.compare(base(npc, Attributes.MAX_HEALTH), health) != 0;
        setBase(npc, Attributes.MAX_HEALTH, health);
        setBase(npc, Attributes.ATTACK_DAMAGE, attackDamage);
        setBase(npc, Attributes.MOVEMENT_SPEED, movementSpeed);
        setBase(npc, Attributes.ARMOR, armor);
        setBase(npc, Attributes.ARMOR_TOUGHNESS, armorToughness);
        setBase(npc, Attributes.KNOCKBACK_RESISTANCE, knockbackResistance);
        setBase(npc, Attributes.FOLLOW_RANGE, followRange);
        setBase(npc, Attributes.ATTACK_KNOCKBACK, attackKnockback);
        setBase(npc, ModAttributes.REGENERATION, regeneration);
        setBase(npc, ModAttributes.ACCURACY, accuracy);
        if (changedHealth || refillHealth || npc.getHealth() > npc.getMaxHealth()) {
            npc.setHealth(npc.getMaxHealth());
        }
        npc.setResistances(resistances);
    }

    private static double base(NpcEntity npc, net.minecraft.core.Holder<Attribute> attribute) {
        AttributeInstance instance = npc.getAttribute(attribute);
        return instance != null ? instance.getBaseValue() : attribute.value().getDefaultValue();
    }

    private static void setBase(NpcEntity npc, net.minecraft.core.Holder<Attribute> attribute, double value) {
        AttributeInstance instance = npc.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public static ListTag saveResistances(List<Resistance> resistances) {
        ListTag list = new ListTag();
        for (Resistance resistance : resistances) {
            list.add(resistance.toTag());
        }
        return list;
    }

    public static List<Resistance> loadResistances(CompoundTag tag, String key) {
        List<Resistance> result = new ArrayList<>();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, key, MAX_RESISTANCES)) {
            result.add(Resistance.fromTag(entry));
        }
        return result;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putString("Name", name);
        tag.putString("NameVisibility", nameVisibility.getSerializedName());
        tag.putBoolean("Invulnerable", invulnerable);
        tag.putBoolean("Immovable", immovable);
        tag.putDouble("MaxHealth", maxHealth);
        tag.putBoolean("RefillHealth", refillHealth);
        tag.putDouble("AttackDamage", attackDamage);
        tag.putDouble("MovementSpeed", movementSpeed);
        tag.putDouble("Armor", armor);
        tag.putDouble("ArmorToughness", armorToughness);
        tag.putDouble("KnockbackResistance", knockbackResistance);
        tag.putDouble("FollowRange", followRange);
        tag.putDouble("AttackKnockback", attackKnockback);
        tag.putDouble("Regeneration", regeneration);
        tag.putDouble("Accuracy", accuracy);
        tag.put("Resistances", saveResistances(resistances));
    }

    @Override
    public void load(CompoundTag tag) {
        name = NbtUtil.getString(tag, "Name", "", 64);
        nameVisibility = NameVisibility.byName(tag.getString("NameVisibility"));
        invulnerable = tag.getBoolean("Invulnerable");
        immovable = tag.getBoolean("Immovable");
        maxHealth = NbtUtil.getDouble(tag, "MaxHealth", 20.0, 1.0, com.ksorgh.yblknpc.entity.NpcHealth.limit());
        refillHealth = tag.getBoolean("RefillHealth");
        attackDamage = NbtUtil.getDouble(tag, "AttackDamage", 2.0, 0.0, 2048.0);
        movementSpeed = NbtUtil.getDouble(tag, "MovementSpeed", 0.25, 0.0, 2.0);
        armor = NbtUtil.getDouble(tag, "Armor", 0.0, 0.0, 30.0);
        armorToughness = NbtUtil.getDouble(tag, "ArmorToughness", 0.0, 0.0, 20.0);
        knockbackResistance = NbtUtil.getDouble(tag, "KnockbackResistance", 0.0, 0.0, 1.0);
        followRange = NbtUtil.getDouble(tag, "FollowRange", 32.0, 1.0, 128.0);
        attackKnockback = NbtUtil.getDouble(tag, "AttackKnockback", 0.0, 0.0, 5.0);
        regeneration = NbtUtil.getDouble(tag, "Regeneration", 0.0, 0.0, 1024.0);
        accuracy = NbtUtil.getDouble(tag, "Accuracy", 0.8, 0.0, 1.0);
        resistances.clear();
        resistances.addAll(loadResistances(tag, "Resistances"));
    }
}

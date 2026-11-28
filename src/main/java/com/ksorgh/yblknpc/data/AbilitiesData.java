package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.List;

/** Special abilities used in combat, edited on the Combat tab. */
public final class AbilitiesData implements SectionData {
    public static final int MAX_ABILITIES = 12;

    public enum Type { LEAP, CHARGE, SUMMON, AREA_ATTACK, TELEPORT, ACTIONS }

    public static final class Ability {
        public Type type = Type.LEAP;
        public int cooldown = 10;
        /** Percent chance each time the ability could be used (checked once a second). */
        public double chance = 50;
        public float minRange;
        public float maxRange = 12.0F;
        public float damage = 4.0F;
        public float radius = 4.0F;
        public int count = 2;
        /** SUMMON: a template id, or else an entity type. */
        public String template = "";
        public String entity = "minecraft:wolf";
        /** TELEPORT: next to the target, or away from it. */
        public boolean towards = true;
        public final List<CompoundTag> conditions = new ArrayList<>();
        public final List<CompoundTag> actions = new ArrayList<>();

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            NbtUtil.putEnum(tag, "Type", type);
            tag.putInt("Cooldown", cooldown);
            tag.putDouble("Chance", chance);
            tag.putFloat("MinRange", minRange);
            tag.putFloat("MaxRange", maxRange);
            tag.putFloat("Damage", damage);
            tag.putFloat("Radius", radius);
            tag.putInt("Count", count);
            tag.putString("Template", template);
            tag.putString("Entity", entity);
            tag.putBoolean("Towards", towards);
            ListTag conditionList = new ListTag();
            conditions.forEach(condition -> conditionList.add(condition.copy()));
            tag.put("Conditions", conditionList);
            ListTag actionList = new ListTag();
            actions.forEach(action -> actionList.add(action.copy()));
            tag.put("Actions", actionList);
            return tag;
        }

        static Ability load(CompoundTag tag) {
            Ability ability = new Ability();
            ability.type = NbtUtil.getEnum(tag, "Type", Type.LEAP);
            ability.cooldown = NbtUtil.getInt(tag, "Cooldown", 10, 1, 3600);
            ability.chance = NbtUtil.getDouble(tag, "Chance", 50, 0, 100);
            ability.minRange = NbtUtil.getFloat(tag, "MinRange", 0.0F, 0.0F, 64.0F);
            ability.maxRange = NbtUtil.getFloat(tag, "MaxRange", 12.0F, 1.0F, 64.0F);
            ability.damage = NbtUtil.getFloat(tag, "Damage", 4.0F, 0.0F, 1000.0F);
            ability.radius = NbtUtil.getFloat(tag, "Radius", 4.0F, 1.0F, 32.0F);
            ability.count = NbtUtil.getInt(tag, "Count", 2, 1, 8);
            ability.template = NbtUtil.getString(tag, "Template", "", 64);
            ability.entity = NbtUtil.getString(tag, "Entity", "minecraft:wolf", 128);
            ability.towards = NbtUtil.getBool(tag, "Towards", true);
            ability.conditions.addAll(NbtUtil.getCompounds(tag, "Conditions", 16));
            ability.actions.addAll(NbtUtil.getCompounds(tag, "Actions", 32));
            return ability;
        }
    }

    public final List<Ability> abilities = new ArrayList<>();

    public AbilitiesData copy() {
        AbilitiesData copy = new AbilitiesData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        abilities.forEach(ability -> list.add(ability.save()));
        tag.put("Abilities", list);
    }

    @Override
    public void load(CompoundTag tag) {
        abilities.clear();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Abilities", MAX_ABILITIES)) {
            abilities.add(Ability.load(entry));
        }
    }
}

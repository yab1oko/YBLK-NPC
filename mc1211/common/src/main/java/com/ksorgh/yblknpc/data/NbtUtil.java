package com.ksorgh.yblknpc.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Tolerant NBT readers: numbers of any numeric type are accepted and clamped, so JSON-converted data reads too. */
public final class NbtUtil {
    private NbtUtil() {
    }

    public static int getInt(CompoundTag tag, String key, int fallback, int min, int max) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? Mth.clamp(tag.getInt(key), min, max) : fallback;
    }

    public static double getDouble(CompoundTag tag, String key, double fallback, double min, double max) {
        if (!tag.contains(key, Tag.TAG_ANY_NUMERIC)) {
            return fallback;
        }
        double value = tag.getDouble(key);
        return Double.isFinite(value) ? Mth.clamp(value, min, max) : fallback;
    }

    public static float getFloat(CompoundTag tag, String key, float fallback, float min, float max) {
        return (float) getDouble(tag, key, fallback, min, max);
    }

    public static boolean getBool(CompoundTag tag, String key, boolean fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : fallback;
    }

    public static String getString(CompoundTag tag, String key, String fallback, int maxLength) {
        if (!tag.contains(key, Tag.TAG_STRING)) {
            return fallback;
        }
        String value = tag.getString(key);
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    public static <E extends Enum<E>> E getEnum(CompoundTag tag, String key, E fallback) {
        String name = tag.getString(key);
        for (E constant : fallback.getDeclaringClass().getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(name)) {
                return constant;
            }
        }
        return fallback;
    }

    public static void putEnum(CompoundTag tag, String key, Enum<?> value) {
        tag.putString(key, value.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Nullable
    public static ResourceLocation getId(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_STRING) ? ResourceLocation.tryParse(tag.getString(key)) : null;
    }

    public static void putPos(CompoundTag tag, String key, @Nullable BlockPos pos) {
        if (pos != null) {
            CompoundTag p = new CompoundTag();
            p.putInt("X", pos.getX());
            p.putInt("Y", pos.getY());
            p.putInt("Z", pos.getZ());
            tag.put(key, p);
        }
    }

    @Nullable
    public static BlockPos getPos(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag p = tag.getCompound(key);
        return new BlockPos(p.getInt("X"), p.getInt("Y"), p.getInt("Z"));
    }

    /**
     * Item stacks are stored as SNBT text, which survives conversion to JSON and back without losing tag types
     * (enchantment levels, mod data with int arrays and so on).
     */
    public static void putItem(CompoundTag tag, String key, ItemStack stack) {
        if (!stack.isEmpty()) {
            tag.putString(key, com.ksorgh.yblknpc.platform.StackData.save(stack).toString());
        }
    }

    public static ItemStack getItem(CompoundTag tag, String key) {
        if (tag.contains(key, Tag.TAG_STRING)) {
            try {
                return com.ksorgh.yblknpc.platform.StackData.load(TagParser.parseTag(tag.getString(key)));
            } catch (Exception e) {
                return ItemStack.EMPTY;
            }
        }
        if (tag.contains(key, Tag.TAG_COMPOUND)) {
            return com.ksorgh.yblknpc.platform.StackData.load(tag.getCompound(key));
        }
        return ItemStack.EMPTY;
    }

    public static ListTag floats(float[] values) {
        ListTag list = new ListTag();
        for (float value : values) {
            list.add(FloatTag.valueOf(value));
        }
        return list;
    }

    /** Exactly {@code size} floats; missing entries are 0. */
    public static float[] getFloats(CompoundTag tag, String key, int size) {
        ListTag list = tag.getList(key, Tag.TAG_FLOAT);
        float[] values = new float[size];
        for (int i = 0; i < size && i < list.size(); i++) {
            float value = list.getFloat(i);
            values[i] = Float.isFinite(value) ? value : 0.0F;
        }
        return values;
    }

    public static ListTag strings(Collection<String> values) {
        ListTag list = new ListTag();
        for (String value : values) {
            list.add(StringTag.valueOf(value));
        }
        return list;
    }

    public static List<String> getStrings(CompoundTag tag, String key, int maxCount, int maxLength) {
        List<String> result = new ArrayList<>();
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size() && result.size() < maxCount; i++) {
            String value = list.getString(i);
            result.add(value.length() > maxLength ? value.substring(0, maxLength) : value);
        }
        return result;
    }

    public static List<CompoundTag> getCompounds(CompoundTag tag, String key, int maxCount) {
        List<CompoundTag> result = new ArrayList<>();
        ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && result.size() < maxCount; i++) {
            result.add(list.getCompound(i));
        }
        return result;
    }
}

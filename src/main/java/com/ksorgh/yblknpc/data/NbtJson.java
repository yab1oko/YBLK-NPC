package com.ksorgh.yblknpc.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.Map;

/**
 * Converts the mod's data between NBT and readable JSON files (dialogs, quests, templates). Item stacks are kept
 * as SNBT strings by the data classes, so plain numbers, strings and nested objects or arrays are all that is needed.
 */
public final class NbtJson {
    private NbtJson() {
    }

    public static JsonElement toJson(Tag tag) {
        if(tag instanceof net.minecraft.nbt.ByteArrayTag||tag instanceof net.minecraft.nbt.IntArrayTag||tag instanceof net.minecraft.nbt.LongArrayTag){var array=new JsonObject();array.addProperty("$nbt_array",tag.toString());return array;}
        if (tag instanceof CompoundTag compound) {
            JsonObject object = new JsonObject();
            for (String key : compound.getAllKeys()) {
                object.add(key, toJson(compound.get(key)));
            }
            return object;
        }
        if (tag instanceof ListTag list) {
            JsonArray array = new JsonArray();
            for (Tag element : list) {
                array.add(toJson(element));
            }
            return array;
        }
        if (tag instanceof ByteTag b) {
            // Bytes are almost always booleans in this mod's data.
            return b.getAsByte() == 0 || b.getAsByte() == 1 ? new JsonPrimitive(b.getAsByte() == 1) : new JsonPrimitive(b.getAsByte());
        }
        if (tag instanceof NumericTag number) {
            return new JsonPrimitive(number.getAsNumber());
        }
        if (tag instanceof StringTag string) {
            return new JsonPrimitive(string.getAsString());
        }
        return JsonNull.INSTANCE;
    }

    public static CompoundTag toNbt(JsonObject object) {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            Tag value = element(entry.getValue());
            if (value != null) {
                tag.put(entry.getKey(), value);
            }
        }
        return tag;
    }

    private static Tag element(JsonElement element) {
        if (element.isJsonObject()) {
            var object=element.getAsJsonObject();
            if(object.size()==1&&object.has("$nbt_array"))try{var array=net.minecraft.nbt.TagParser.parseTag("{v:"+object.get("$nbt_array").getAsString()+"}").get("v");if(array instanceof net.minecraft.nbt.ByteArrayTag||array instanceof net.minecraft.nbt.IntArrayTag||array instanceof net.minecraft.nbt.LongArrayTag)return array;throw new IllegalArgumentException("Invalid NBT array");}catch(com.mojang.brigadier.exceptions.CommandSyntaxException e){throw new IllegalArgumentException("Invalid NBT array",e);}
            return toNbt(element.getAsJsonObject());
        }
        if (element.isJsonArray()) {
            ListTag list = new ListTag();
            for (JsonElement child : element.getAsJsonArray()) {
                Tag value = element(child);
                // A list tag holds one type only; mismatching entries are skipped.
                if (value != null && (list.isEmpty() || list.getElementType() == value.getId())) {
                    list.add(value);
                }
            }
            return list;
        }
        if (element.isJsonPrimitive()) {
            JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isBoolean()) {
                return ByteTag.valueOf(primitive.getAsBoolean());
            }
            if (primitive.isNumber()) {
                double value = primitive.getAsDouble();
                if (value == Math.rint(value) && Math.abs(value) <= Integer.MAX_VALUE) {
                    return IntTag.valueOf((int) value);
                }
                if (value == Math.rint(value) && Math.abs(value) < 9e15) {
                    return LongTag.valueOf((long) value);
                }
                return DoubleTag.valueOf(value);
            }
            return StringTag.valueOf(primitive.getAsString());
        }
        return null;
    }
}

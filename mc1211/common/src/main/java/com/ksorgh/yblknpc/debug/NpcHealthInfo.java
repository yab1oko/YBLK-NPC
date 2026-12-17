package com.ksorgh.yblknpc.debug;

import com.ksorgh.yblknpc.data.StatsData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Server measurements, serialized as numbers so both wand views use the receiving client's language. */
public final class NpcHealthInfo {
    private NpcHealthInfo() { }
    public static CompoundTag capture(NpcEntity npc) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Health", npc.getHealth()); tag.putFloat("Max", npc.getMaxHealth());
        tag.putDouble("Base", npc.getAttribute(Attributes.MAX_HEALTH).getBaseValue());
        tag.putDouble("Armor", npc.getAttributeValue(Attributes.ARMOR)); tag.putDouble("Toughness", npc.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        var resistance = npc.getEffect(MobEffects.DAMAGE_RESISTANCE);
        tag.putInt("Resistance", resistance == null ? 0 : resistance.getAmplifier() + 1);
        tag.put("Rules", StatsData.saveResistances(npc.resistances())); tag.put("Last", npc.lastDamageReport());
        return tag;
    }
    public static List<Component> lines(CompoundTag tag) {
        List<Component> lines = new ArrayList<>();
        lines.add(text("health", number(tag.getFloat("Health")), number(tag.getFloat("Max")), number(tag.getDouble("Base"))));
        lines.add(text("defense", number(tag.getDouble("Armor")), number(tag.getDouble("Toughness")), tag.getInt("Resistance")));
        var rules = StatsData.loadResistances(tag, "Rules");
        String values = rules.stream().map(rule -> rule.type + " ×" + number(rule.multiplier)).collect(java.util.stream.Collectors.joining(", "));
        lines.add(text("rules", values.isEmpty() ? Component.translatable("gui.yblk_npc.common.none") : values));
        var last = tag.getCompound("Last");
        lines.add(last.getBoolean("Seen") ? text("damage", last.getString("Source"), number(last.getFloat("Incoming")),
                number(last.getFloat("Lost")), number(last.getFloat("Absorbed"))) : text("no_damage"));
        return lines;
    }
    private static Component text(String key, Object... args) { return Component.translatable("message.yblk_npc.info.server_" + key, args); }
    private static String number(double value) { return String.format(Locale.ROOT, "%.2f", value); }
}

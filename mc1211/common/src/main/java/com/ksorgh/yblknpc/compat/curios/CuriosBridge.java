package com.ksorgh.yblknpc.compat.curios;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotAttribute;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.event.CurioCanEquipEvent;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.capability.ICurio;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.CurioSlots;
import com.ksorgh.yblknpc.inventory.NpcInventoryMenu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Curios integration (only loaded when Curios is installed). NPCs get exactly the curio slot types players have in
 * the current modpack, with their sizes and icons, read through Curios' public API every time they are needed (so a
 * datapack reload changes them too). The items are kept by the NPC itself ({@code NpcCurios}); this class checks what
 * fits a slot the way Curios does, runs the curios' effects (ticking, equip and unequip, attribute modifiers) and
 * applies their drop rules when the NPC dies.
 */
public final class CuriosBridge {
    /** What each NPC wore last tick, to notice equips and unequips (not saved: effects are applied again on load). */
    private static final Map<NpcEntity, Map<String, ItemStack>> WORN = new WeakHashMap<>();

    private CuriosBridge() {
    }

    public static void init() {
        // After Curios has sent its new slot data: open NPC inventories close, so they reopen with the new slots.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CuriosBridge::onDatapackSync);
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            return;
        }
        for (ServerPlayer player : event.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof NpcInventoryMenu) {
                player.closeContainer();
            }
        }
    }

    /** The slot types players have, in Curios' order (order, then id), as shown in Curios' own screen. */
    public static List<CurioSlots.Group> layout(Level level) {
        List<CurioSlots.Group> groups = new ArrayList<>();
        CuriosApi.getPlayerSlots(level).values().stream()
                .filter(type -> type.getSize() > 0 && type.useNativeGui())
                .sorted(Comparator.comparingInt(ISlotType::getOrder).thenComparing(ISlotType::getIdentifier))
                .forEach(type -> groups.add(new CurioSlots.Group(type.getIdentifier(), type.getSize(), type.getIcon())));
        return CurioSlots.limit(groups);
    }

    /**
     * Whether a stack may go into a slot, decided like Curios decides it for a player's slot: the equip event, the
     * slot validators of the player's slot types, then the curio's own check.
     */
    public static boolean mayPlace(LivingEntity entity, String id, int index, ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        SlotContext context = new SlotContext(id, entity, index, false, true);
        CurioCanEquipEvent event = new CurioCanEquipEvent(stack, context);
        NeoForge.EVENT_BUS.post(event);
        if (event.getEquipResult() == net.neoforged.neoforge.common.util.TriState.FALSE) {
            return false;
        }
        if (event.getEquipResult() == net.neoforged.neoforge.common.util.TriState.TRUE) {
            return true;
        }
        Set<String> fitting = new HashSet<>();
        for (ISlotType type : CuriosApi.getPlayerSlots(entity.level()).values()) {
            SlotResult result = new SlotResult(new SlotContext(type.getIdentifier(), entity, 0, false, true), stack);
            if (CuriosApi.testCurioPredicates(type.getValidators(), result)) {
                fitting.add(type.getIdentifier());
            }
        }
        boolean valid;
        if (!fitting.isEmpty()) {
            valid = id.equals("curio") || fitting.contains(id) || fitting.contains("curio");
        } else {
            valid = id.equals("curio") && (stack.getTags().anyMatch(tag -> tag.location().getNamespace().equals("curios"))
                    || CuriosApi.getCurio(stack).isPresent());
        }
        return valid && CuriosApi.getCurio(stack).map(curio -> curio.canEquip(context)).orElse(true);
    }

    /** Every server tick: effects of worn curios, and equip / unequip (with attribute modifiers) of changed ones. */
    public static void tick(NpcEntity npc) {
        Map<String, ItemStack> previous = WORN.computeIfAbsent(npc, key -> new HashMap<>());
        Set<String> seen = new HashSet<>();
        for (Map.Entry<String, NonNullList<ItemStack>> entry : npc.curios().all().entrySet()) {
            NonNullList<ItemStack> stacks = entry.getValue();
            for (int i = 0; i < stacks.size(); i++) {
                String key = entry.getKey() + "#" + i;
                seen.add(key);
                ItemStack stack = stacks.get(i);
                SlotContext context = new SlotContext(entry.getKey(), npc, i, false, true);
                ItemStack before = previous.getOrDefault(key, ItemStack.EMPTY);
                if (!ItemStack.matches(stack, before)) {
                    unequip(npc, context, before, stack);
                    equip(npc, context, stack, before);
                    previous.put(key, stack.copy());
                }
                if (!stack.isEmpty()) {
                    stack.inventoryTick(npc.level(), npc, -1, false);
                    CuriosApi.getCurio(stack).ifPresent(curio -> curio.curioTick(context));
                }
            }
        }
        // Slots that are gone (their stored list shrank or was cleared).
        previous.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) {
                return false;
            }
            int split = entry.getKey().lastIndexOf('#');
            SlotContext context = new SlotContext(entry.getKey().substring(0, split), npc,
                    Integer.parseInt(entry.getKey().substring(split + 1)), false, true);
            unequip(npc, context, entry.getValue(), ItemStack.EMPTY);
            return true;
        });
    }

    private static void equip(NpcEntity npc, SlotContext context, ItemStack stack, ItemStack before) {
        if (stack.isEmpty()) {
            return;
        }
        npc.getAttributes().addTransientAttributeModifiers(modifiers(context, stack));
        CuriosApi.getCurio(stack).ifPresent(curio -> curio.onEquip(context, before));
    }

    private static void unequip(NpcEntity npc, SlotContext context, ItemStack stack, ItemStack after) {
        if (stack.isEmpty()) {
            return;
        }
        npc.getAttributes().removeAttributeModifiers(modifiers(context, stack));
        CuriosApi.getCurio(stack).ifPresent(curio -> curio.onUnequip(context, after));
    }

    /** The curio's attribute modifiers, without slot size changes (an NPC uses the players' slot sizes). */
    private static Multimap<net.minecraft.core.Holder<Attribute>, AttributeModifier> modifiers(SlotContext context, ItemStack stack) {
        Multimap<net.minecraft.core.Holder<Attribute>, AttributeModifier> modifiers = HashMultimap.create();
        CuriosApi.getAttributeModifiers(context, CuriosApi.getSlotId(context), stack).forEach((attribute, modifier) -> {
            if (!(attribute.value() instanceof SlotAttribute)) {
                modifiers.put(attribute, modifier);
            }
        });
        return modifiers;
    }

    /**
     * The NPC died: each curio follows its drop rule (its own, else its slot type's). Dropped ones go through the
     * normal drops, so a corpse or "give to killer" takes them; destroyed ones are gone.
     */
    public static void dropCurios(NpcEntity npc, DamageSource source, int looting, boolean recentlyHit) {
        for (Map.Entry<String, NonNullList<ItemStack>> entry : npc.curios().all().entrySet()) {
            NonNullList<ItemStack> stacks = entry.getValue();
            for (int i = 0; i < stacks.size(); i++) {
                ItemStack stack = stacks.get(i);
                if (stack.isEmpty()) {
                    continue;
                }
                SlotContext context = new SlotContext(entry.getKey(), npc, i, false, true);
                ICurio.DropRule rule = CuriosApi.getCurio(stack).map(curio -> curio.getDropRule(context, source, looting, recentlyHit))
                        .orElse(ICurio.DropRule.DEFAULT);
                if (rule == ICurio.DropRule.DEFAULT) {
                    rule = CuriosApi.getSlot(entry.getKey(), npc.level()).map(ISlotType::getDropRule).orElse(ICurio.DropRule.DEFAULT);
                }
                switch (rule) {
                    case ALWAYS_KEEP -> {
                        continue;
                    }
                    case DESTROY -> {
                    }
                    default -> {
                        if (rule == ICurio.DropRule.ALWAYS_DROP || !EnchantmentHelper.has(stack,net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                            npc.spawnAtLocation(stack.copy());
                        }
                    }
                }
                stacks.set(i, ItemStack.EMPTY);
            }
        }
    }
}

package com.ksorgh.yblknpc.platform;

import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import com.mojang.serialization.Dynamic;
import net.minecraft.nbt.NbtOps;

/** Preserve registry-backed components on network and disk. Upgrade pre-component 1.20.1 stack tags on read. */
public final class StackData {
    private StackData() {}

    public static CompoundTag save(ItemStack stack) {
        return stack.isEmpty()?new CompoundTag():(CompoundTag)stack.save(RegistryLookup.provider());
    }
    public static ItemStack load(CompoundTag tag) {
        if (tag.isEmpty()) return ItemStack.EMPTY;
        if(tag.contains("Count") && !tag.contains("count")) {
            var fixed=DataFixers.getDataFixer().update(References.ITEM_STACK,
                    new Dynamic<>(NbtOps.INSTANCE, tag.copy()),3465,3955);
            if(fixed.getValue() instanceof CompoundTag value) tag=value;
        }
        return ItemStack.parseOptional(RegistryLookup.provider(),tag);
    }
    public static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }
    public static void update(ItemStack stack, Consumer<CompoundTag> change) {
        CustomData.update(DataComponents.CUSTOM_DATA,stack,change);
    }
}

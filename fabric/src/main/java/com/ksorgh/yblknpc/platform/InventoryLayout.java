package com.ksorgh.yblknpc.platform;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.effect.MobEffectInstance;

public final class InventoryLayout {
    private InventoryLayout() {}
    public static int bars() { return 65; }
    public static boolean visible(MobEffectInstance effect) { return true; }
    public static int left(AbstractContainerScreen<?> screen) { return ((com.ksorgh.yblknpc.fabric.mixin.InventoryBounds)screen).left(); }
    public static int top(AbstractContainerScreen<?> screen) { return ((com.ksorgh.yblknpc.fabric.mixin.InventoryBounds)screen).top(); }
    public static int width(AbstractContainerScreen<?> screen) { return ((com.ksorgh.yblknpc.fabric.mixin.InventoryBounds)screen).width(); }
    public static int height(AbstractContainerScreen<?> screen) { return ((com.ksorgh.yblknpc.fabric.mixin.InventoryBounds)screen).height(); }
}

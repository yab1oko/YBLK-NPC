package com.ksorgh.yblknpc.platform;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.effect.MobEffectInstance;

public final class InventoryLayout {
    private InventoryLayout() {}
    public static int bars() { return net.minecraft.client.Minecraft.getInstance().gui instanceof net.minecraftforge.client.gui.overlay.ForgeGui gui ? Math.max(gui.leftHeight,gui.rightHeight) : 65; }
    public static boolean visible(MobEffectInstance effect) { return net.minecraftforge.client.extensions.common.IClientMobEffectExtensions.of(effect).isVisibleInGui(effect); }
    public static int left(AbstractContainerScreen<?> screen) { return screen.getGuiLeft(); }
    public static int top(AbstractContainerScreen<?> screen) { return screen.getGuiTop(); }
    public static int width(AbstractContainerScreen<?> screen) { return screen.getXSize(); }
    public static int height(AbstractContainerScreen<?> screen) { return screen.getYSize(); }
}

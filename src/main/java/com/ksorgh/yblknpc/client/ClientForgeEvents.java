package com.ksorgh.yblknpc.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.JournalButton;
import com.ksorgh.yblknpc.client.gui.screen.JournalScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.client.debug.ClientDebug;
import com.ksorgh.yblknpc.client.files.ClientFiles;
import com.ksorgh.yblknpc.client.skin.NpcSkins;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.mail.MailManager;
import com.ksorgh.yblknpc.network.NbtTransfer;

/** Client-only game events. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private ClientForgeEvents() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        BossMusic.clear();
        com.ksorgh.yblknpc.client.model.ClientModels.disconnect();
        com.ksorgh.yblknpc.client.render.DisguiseRenderer.clear();
        NpcSkins.onDisconnect();
        ClientFiles.onDisconnect();
        ClientDebug.onDisconnect();
        ClientQuests.clear();
        ClientJournal.clear();
        ClientSpeech.clear();
        Currency.clearClientView();
    }

    /** The journal button in the player's inventory. */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!Theme.config(ClientConfig.JOURNAL_BUTTON, true)) {
            return;
        }
        if (event.getScreen() instanceof InventoryScreen inventory) {
            event.addListener(new JournalButton(inventory, false));
        } else if (event.getScreen() instanceof CreativeModeInventoryScreen creative) {
            event.addListener(new JournalButton(creative, true));
        }
    }

    private static JournalButton journal(net.minecraft.client.gui.screens.Screen screen) {
        if (!(screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)) return null;
        for (var child : screen.children()) if (child instanceof JournalButton button) return button;
        return null;
    }

    @SubscribeEvent
    public static void beforeInventory(ScreenEvent.Render.Pre event) {
        JournalButton button = journal(event.getScreen());
        if (button != null) button.beginFrame();
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void inventoryEffects(ScreenEvent.RenderInventoryMobEffects event) {
        JournalButton button = journal(event.getScreen());
        if (button != null) button.effectPanel(event.getHorizontalOffset(), event.isCompact());
    }

    @SubscribeEvent
    public static void afterInventory(ScreenEvent.Render.Post event) {
        JournalButton button = journal(event.getScreen());
        if (button != null) button.drawAfterEffects(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void narrowRecipeClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof InventoryScreen inventory && inventory.width < 379
                && inventory.getRecipeBookComponent().isVisible()) {
            JournalButton button = journal(inventory);
            if (button != null && button.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton())) event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        com.ksorgh.yblknpc.client.model.ClientModels.tickRequests();
        while (ClientKeys.JOURNAL.consumeClick()) {
            if (mc.screen == null && mc.player != null) {
                mc.setScreen(new JournalScreen());
            }
        }
        while(ClientKeys.COMPANIONS.consumeClick()){
            var tag=new net.minecraft.nbt.CompoundTag();
            if(mc.crosshairPickEntity!=null){tag.putInt("Target",mc.crosshairPickEntity.getId());if(mc.crosshairPickEntity instanceof com.ksorgh.yblknpc.entity.NpcEntity)tag.putInt("Npc",mc.crosshairPickEntity.getId());}
            if(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)com.ksorgh.yblknpc.data.NbtUtil.putPos(tag,"Point",hit.getBlockPos().relative(hit.getDirection()));
            com.ksorgh.yblknpc.network.NbtTransfer.sendToServer(com.ksorgh.yblknpc.role.NpcSquads.CHANNEL_MENU,tag);
        }
        while (ClientKeys.MAIL.consumeClick()) {
            if (mc.screen == null && mc.player != null) {
                NbtTransfer.sendToServer(MailManager.CHANNEL_OPEN, new CompoundTag());
            }
        }
    }
}

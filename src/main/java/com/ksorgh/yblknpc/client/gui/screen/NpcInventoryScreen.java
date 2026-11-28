package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainerScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import net.minecraft.client.gui.GuiGraphics;
import com.ksorgh.yblknpc.inventory.CurioSlots;
import com.ksorgh.yblknpc.inventory.NpcInventoryMenu;
import com.ksorgh.yblknpc.network.ModNetwork;
import com.ksorgh.yblknpc.network.NpcActionPacket;
import com.ksorgh.yblknpc.util.Lang;

/** Equipment and inventory of an NPC next to the player's inventory. */
public class NpcInventoryScreen extends UiContainerScreen<NpcInventoryMenu> {
    public NpcInventoryScreen(NpcInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = menu.width();
        imageHeight = menu.imageHeight();
    }

    /** Empty curio slots name their slot type (Curios' own translations). */
    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (menu.getCarried().isEmpty() && hoveredSlot instanceof CurioSlots.CurioSlot curio && !curio.hasItem()) {
            g.renderTooltip(font, Component.translatable("curios.identifier." + curio.curioId()), mouseX, mouseY);
            return;
        }
        super.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void build() {
        UiPanel panel = ui.root().add(new UiPanel());
        panel.setBounds(leftPos - 4, topPos - 6, imageWidth + 8, imageHeight + 10);
        panel.add(new UiLabel(title).color(Theme.TEXT)).setBounds(leftPos + 4, topPos + 2, imageWidth - 80, 12);
        panel.add(new UiLabel(Lang.gui("inventory.player")).color(Theme.TEXT_DIM))
                .setBounds(leftPos + NpcInventoryMenu.GRID_X, topPos + menu.playerInventoryY() - 12, 160, 12);
        if (menu.hasCurios()) {
            panel.add(new UiLabel(Lang.gui("inventory.curios")).color(Theme.TEXT_DIM))
                    .setBounds(leftPos + NpcInventoryMenu.WIDTH + 2, topPos + NpcInventoryMenu.TOP - 11, imageWidth - NpcInventoryMenu.WIDTH, 10);
        }
        panel.add(new UiButton(Lang.gui("inventory.back"), () -> {
            ModNetwork.sendToServer(new NpcActionPacket(menu.entityId(), "reopen", new CompoundTag()));
        }).style(UiButton.Style.GHOST)).tooltip(Lang.gui("inventory.back.tooltip"))
                .setBounds(leftPos + NpcInventoryMenu.WIDTH - 74, topPos, 72, 14);
    }
}

package com.ksorgh.yblknpc.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.ClientKeys;
import com.ksorgh.yblknpc.client.gui.screen.JournalScreen;
import com.ksorgh.yblknpc.util.Lang;

/** Accessible inventory widget rendered after Forge has reported the final effect panel bounds. */
public final class JournalButton extends AbstractButton {
    public static final int SIZE = 20;
    private static final ItemStack ICON = new ItemStack(Items.WRITABLE_BOOK);
    private final AbstractContainerScreen<?> screen;
    /** The creative inventory has its tabs above and below, so the button goes beside it instead. */
    private final boolean creative;

    public JournalButton(AbstractContainerScreen<?> screen, boolean creative) {
        super(0, 0, SIZE, SIZE, Lang.gui("journal.title"));
        this.screen = screen;
        this.creative = creative;
        setTooltip(Tooltip.create(Component.empty().append(Lang.gui("journal.title")).append("\n")
                .append(Lang.gui("journal.button.tooltip", ClientKeys.JOURNAL.getTranslatedKeyMessage()))));
        place();
    }

    private JournalLayout.Rect effects;
    private boolean postRender;

    public void effectPanel(int x, boolean compact) {
        var player = Minecraft.getInstance().player;
        int count = player == null ? 0 : player.getActiveEffects().size();
        int stride = count > 5 ? 132 / (count - 1) : 33;
        effects = count == 0 ? null : new JournalLayout.Rect(x, com.ksorgh.yblknpc.platform.InventoryLayout.top(screen), compact ? 32 : 120,
                32 + (count - 1) * stride);
    }

    public void beginFrame() {
        effects = null;
    }

    public void drawAfterEffects(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        place();
        postRender = true;
        try {
            render(graphics, mouseX, mouseY, partialTick);
        } finally {
            postRender = false;
        }
    }

    private void place() {
        var box = JournalLayout.button(screen, creative, effects);
        visible = box != null;
        if (box != null) {
            setX(box.x());
            setY(box.y());
        }
    }

    @Override
    public void onPress() {
        Minecraft.getInstance().setScreen(new JournalScreen());
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!postRender) return;
        isHovered = mouseX >= getX() && mouseY >= getY() && mouseX < getX() + width && mouseY < getY() + height;
        super.renderWidget(g, mouseX, mouseY, partialTick);
        g.renderItem(ICON, getX() + 2, getY() + 2);
    }

    @Override
    public void renderString(GuiGraphics g, net.minecraft.client.gui.Font font, int color) {
        // Only the book; the name is in the tooltip.
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}

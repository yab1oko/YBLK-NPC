package com.ksorgh.yblknpc.client.debug;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.model.SourceModels;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.compat.geckolib.GeckoAnimationDiagnostics;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.EntityHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Local diagnostic preference, scoped to the debug wand and the NPC under the crosshair. */
public final class GeoAnimationHud {
    public static boolean enabled;
    private static java.util.function.Predicate<net.minecraft.world.entity.player.Player> holding = player -> false;
    public static void setTool(java.util.function.Predicate<net.minecraft.world.entity.player.Player> tool) { holding = tool; }
    private static int firstLine;
    private static int maximumOffset;
    private static int shownId = -1;

    private GeoAnimationHud() { }

    public static boolean isWatching(NpcEntity npc) {
        return target() == npc;
    }

    @Nullable
    private static NpcEntity target() {
        if (!enabled || !CompatHooks.isLoaded(CompatHooks.GECKOLIB)) return null;
        var game = Minecraft.getInstance();
        if (game.screen != null || game.options.hideGui || game.player == null || !holding.test(game.player)) return null;
        return game.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof NpcEntity npc ? npc : null;
    }

    public static void draw(net.minecraft.client.gui.GuiGraphics graphics) {
        NpcEntity npc = target();
        if (npc == null || npc.appearance().disguiseType() == null) {
            shownId = -1;
            return;
        }
        var source = SourceModels.get(npc, npc.appearance());
        if (source == null) {
            shownId = -1;
            return;
        }
        var font = Minecraft.getInstance().font;
        int panelWidth = Math.min(390, graphics.guiWidth() - 16);
        int lineHeight = font.lineHeight + 1;
        int visible = Math.max(1, (graphics.guiHeight() - 56) / lineHeight - 2);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component row : GeckoAnimationDiagnostics.describe(npc, source)) {
            lines.addAll(font.split(row, panelWidth - 12));
        }
        if (shownId != npc.getId()) firstLine = 0;
        shownId = npc.getId();
        maximumOffset = Math.max(0, lines.size() - visible);
        firstLine = Mth.clamp(firstLine, 0, maximumOffset);
        int count = Math.min(visible, lines.size());
        int footer = maximumOffset > 0 ? lineHeight : 0;
        graphics.fill(5, 5, 5 + panelWidth, 14 + (count + 1) * lineHeight + footer, 0xDA131B25);
        graphics.drawString(font, Lang.gui("geo_debug.title"), 10, 9, 0x9CD7FF);
        int y = 10 + lineHeight;
        for (int i = 0; i < count; i++, y += lineHeight) {
            graphics.drawString(font, lines.get(firstLine + i), 10, y, 0xEEEEEE);
        }
        if (maximumOffset > 0) {
            graphics.drawString(font, Lang.gui("geo_debug.scroll", firstLine + 1, firstLine + count, lines.size()), 10, y, 0x9CD7FF);
        }
    }

    public static boolean scroll(double delta) {
        var npc = target();
        if (npc == null || npc.getId() != shownId || maximumOffset == 0 || !Screen.hasShiftDown()) return false;
        firstLine = Mth.clamp(firstLine - (int)Math.signum(delta) * 3, 0, maximumOffset);
        return true;
    }
}

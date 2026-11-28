package com.ksorgh.yblknpc.client.debug;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.item.NpcDebugWandItem;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Renders the operator's last server sample. The client never requests or simulates a path. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class NavigationHud {
    private NavigationHud() {}

    private static Component label(String key, Object... args) {
        return Component.translatable("yblk_npc.navigation." + key, args);
    }

    private static String number(net.minecraft.nbt.CompoundTag tag, String key) {
        return String.format(Locale.ROOT, "%.2f", tag.getDouble(key));
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        var game = Minecraft.getInstance();
        var info = ClientDebug.navigationNpc;
        if (info == null || !ClientDebug.overlayEnabled || game.player == null || game.level == null
                || game.options.hideGui || game.screen != null || !NpcDebugWandItem.isHolding(game.player)
                || !game.level.dimension().location().toString().equals(ClientDebug.overlayDimension())) return;
        var npc = game.level.getEntity(info.id());
        if (npc == null) return;
        var nav = info.navigation();
        List<Component> rows = new ArrayList<>();
        rows.add(label("title", npc.getDisplayName()));
        if (nav.contains("FeetY")) {
            String state = nav.getBoolean("Airborne") ? "airborne" : nav.getBoolean("Blocked") ? "blocked" : "ground";
            rows.add(label("surface", number(nav,"FeetY"), nav.contains("NodeY") ? nav.getInt("NodeY") : "—", nav.getString("Floor")));
            rows.add(label("velocity", number(nav,"Speed"), nav.getInt("LowTicks"), label(state)));
        }
        String goal = nav.getString("Goal");
        rows.add(label("goal", goal.isEmpty() ? label("idle") : Component.literal(goal)));
        rows.add(label("nav", nav.getString("Navigation"), nav.getString("MoveControl"), nav.getString("LookControl")));
        if (nav.getBoolean("Active")) {
            var destination = NbtUtils.readBlockPos(nav.getCompound("Destination"));
            rows.add(label("node", nav.getInt("Index") + 1, nav.getInt("Length"), destination.toShortString()));
        } else {
            rows.add(label("inactive"));
        }
        if (nav.getBoolean("Mounted")) {
            rows.add(label("mounted"));
        } else {
            rows.add(label("searches", nav.getInt("Builds"), label("reason." + nav.getString("Reason"))));
        }
        if (nav.getBoolean("Active")) rows.add(label(nav.getBoolean("Reused") ? "reusing" : "fresh"));
        if (nav.contains("TargetDelta")) rows.add(label("delta", String.format(Locale.ROOT, "%.2f", nav.getDouble("TargetDelta"))));

        var motion = nav.getCompound("Motion");
        if (!motion.getList("History", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty()) {
            rows.add(label("yaws", number(motion, "BodyYaw"), number(motion, "HeadYaw"), number(motion, "MoveHeading")));
            rows.add(label("heading", number(motion, "SteerError"), number(motion, "MeanHeading"), number(motion, "MaxHeading")));
            rows.add(label("straight", number(motion, "MaxLateral"), number(motion, "Within15"), motion.getInt("Spins")));
        }

        var graphics = event.getGuiGraphics();
        int maxWidth = Math.max(40, Math.min(300, graphics.guiWidth() - 18));
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (var row : rows) lines.addAll(game.font.split(row, maxWidth));
        int width = lines.stream().mapToInt(game.font::width).max().orElse(0);
        int x = graphics.guiWidth() - width - 9;
        int y = Math.max(6, graphics.guiHeight() - 44 - lines.size() * (game.font.lineHeight + 1));
        graphics.fill(x - 4, y - 3, graphics.guiWidth() - 5, y + lines.size() * (game.font.lineHeight + 1) + 2, 0xDC13232A);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(game.font, lines.get(i), x, y, i == 0 ? 0x91EBDD : 0xF0F4F3);
            y += game.font.lineHeight + 1;
        }
    }
}

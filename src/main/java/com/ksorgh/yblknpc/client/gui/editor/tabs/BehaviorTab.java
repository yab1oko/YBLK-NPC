package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.util.Lang;

import java.util.Collections;
import java.util.List;

public final class BehaviorTab extends EditorTab {
    public BehaviorTab() {
        super(NpcSections.BEHAVIOR, new ItemStack(Items.COMPASS));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        BehaviorData data = editor.session().get(NpcSections.BEHAVIOR);
        UiForm form = form(editor, content, x, y, width);
        Runnable changedShape = () -> {
            editor.markDirty(NpcSections.BEHAVIOR);
            editor.rebuildTab();
        };

        form.section("ai");
        form.toggle("ai_disabled", () -> data.aiDisabled, value -> {
            data.aiDisabled = value;
            NpcEntity live = editor.session().entity();
            if (value && live != null) {
                data.lookYaw = Mth.wrapDegrees(live.getYHeadRot());
                data.lookPitch = live.getXRot();
            }
            changedShape.run();
        });
        if (data.aiDisabled) {
            form.number("look_yaw", -180, 180, 1, () -> data.lookYaw, value -> data.lookYaw = (float) value);
            form.number("look_pitch", -90, 90, 1, () -> data.lookPitch, value -> data.lookPitch = (float) value);
            UiRow lookButtons = new UiRow();
            lookButtons.add(new UiButton(form.label("look.at_me"), () -> {
                NpcEntity live = editor.session().entity();
                Player player = Minecraft.getInstance().player;
                if (live != null && player != null) {
                    Vec3 delta = player.getEyePosition().subtract(live.getEyePosition());
                    data.lookYaw = Mth.wrapDegrees((float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F);
                    data.lookPitch = Mth.clamp((float) -(Mth.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG), -90.0F, 90.0F);
                    changedShape.run();
                }
            })).tooltip(form.label("look.at_me"), form.tooltip("look.at_me"));
            lookButtons.add(new UiButton(form.label("look.my_direction"), () -> {
                Player player = Minecraft.getInstance().player;
                if (player != null) {
                    data.lookYaw = Mth.wrapDegrees(player.getYRot());
                    data.lookPitch = player.getXRot();
                    changedShape.run();
                }
            })).tooltip(form.label("look.my_direction"), form.tooltip("look.my_direction"));
            form.row("look", lookButtons);
            form.hint(form.label("ai_disabled.hint"));
        }

        form.section("movement");
        form.choice("movement", BehaviorData.Movement.class, () -> data.movement, value -> {
            data.movement = value;
            changedShape.run();
        });
        form.slider("walk_speed", 0.3, 2.0, 0.05, () -> data.walkSpeed, value -> data.walkSpeed = (float) value,
                value -> Component.literal(UiNumberField.format(value) + "×"));
        switch (data.movement) {
            case WANDER -> form.integer("wander_radius", 1, 64, () -> data.wanderRadius, value -> data.wanderRadius = value);
            case FOLLOW -> {
                UiTextField name = form.text("follow_player", () -> data.followPlayer, value -> data.followPlayer = value.trim());
                name.maxLength(16).placeholder(form.label("follow_player.nearest"));
                form.slider("follow_distance", 1, 16, 0.5, () -> data.followDistance, value -> data.followDistance = (float) value,
                        value -> Component.literal(UiNumberField.format(value)));
                form.toggle("follow_teleport", () -> data.followTeleport, value -> data.followTeleport = value);
            }
            case PATH -> buildPath(editor, content, form, data, x, width, changedShape);
            default -> {
            }
        }

        form.toggle("path_override", () -> data.overridePathfinding, value -> data.overridePathfinding = value);
        form.integer("path_interval", 1, 1200, () -> data.pathRecomputeIntervalTicks, v -> data.pathRecomputeIntervalTicks = v);
        form.integer("path_jitter", 0, 200, () -> data.pathRecomputeJitterTicks, v -> data.pathRecomputeJitterTicks = v);
        form.number("path_retarget", 0.1, 64, 0.1, () -> data.pathRetargetBlocks, v -> data.pathRetargetBlocks = v);
        form.integer("path_stuck", 10, 1200, () -> data.pathStuckTimeoutTicks, v -> data.pathStuckTimeoutTicks = v);

        form.section("home");
        form.row("home_position", new UiLabel(() -> data.home != null
                ? Component.literal(data.home.getX() + ", " + data.home.getY() + ", " + data.home.getZ())
                : form.label("home_position.unset")), 16);
        UiRow homeButtons = new UiRow();
        homeButtons.add(new UiButton(form.label("home.npc"), () -> {
            NpcEntity live = editor.session().entity();
            if (live != null) {
                data.home = live.blockPosition();
                data.homeYaw = live.getYRot();
                editor.markDirty(NpcSections.BEHAVIOR);
            }
        })).tooltip(form.label("home.npc"), form.tooltip("home.npc"));
        homeButtons.add(new UiButton(form.label("home.player"), () -> {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                data.home = player.blockPosition();
                data.homeYaw = player.getYRot();
                editor.markDirty(NpcSections.BEHAVIOR);
            }
        })).tooltip(form.label("home.player"), form.tooltip("home.player"));
        form.row("set_home", homeButtons);
        form.toggle("return_home", () -> data.returnHome, value -> data.returnHome = value);

        form.section("senses");
        form.toggle("look_at_players", () -> data.lookAtPlayers, value -> data.lookAtPlayers = value);
        form.slider("look_range", 2, 32, 1, () -> data.lookRange, value -> data.lookRange = (float) value,
                value -> Component.literal(UiNumberField.format(value)));
        form.toggle("open_doors", () -> data.openDoors, value -> data.openDoors = value);
        form.toggle("close_doors", () -> data.closeDoors, value -> data.closeDoors = value);
        form.toggle("can_swim", () -> data.canSwim, value -> data.canSwim = value);

        int afterSchedule=ScheduleEditor.build(editor,content,x,form.y(),width);
        int afterPersonality=PersonalityEditor.build(editor,content,x,afterSchedule,width);
        ExtrasEditor.build(editor, content, x, afterPersonality, width);
    }

    private void buildPath(NpcEditorScreen editor, UiContainer content, UiForm form, BehaviorData data, int x, int width,
                           Runnable changedShape) {
        form.choice("path_mode", BehaviorData.PathMode.class, () -> data.pathMode, value -> data.pathMode = value);
        if (data.waypoints.isEmpty()) {
            form.hint(form.label("waypoints.empty"));
        }
        List<BehaviorData.Waypoint> waypoints = data.waypoints;
        int button = Theme.CONTROL_HEIGHT;
        for (int i = 0; i < waypoints.size(); i++) {
            BehaviorData.Waypoint waypoint = waypoints.get(i);
            int index = i;
            int rowY = form.y();
            BlockPos pos = waypoint.pos;
            content.add(new UiLabel(Component.literal("#" + (i + 1) + "   " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()))
                    .color(Theme.TEXT_DIM)).setBounds(x, rowY, width / 2, Theme.CONTROL_HEIGHT);
            int fieldWidth = 46;
            int fx = x + width - button * 3 - 6 - fieldWidth;
            UiNumberField wait = new UiNumberField(form.label("waypoints.wait"), 0, 600, 0.5, false,
                    () -> waypoint.wait / 20.0, value -> {
                waypoint.wait = (int) Math.round(value * 20.0);
                editor.markDirty(NpcSections.BEHAVIOR);
            });
            content.add(wait).tooltip(form.label("waypoints.wait"), form.tooltip("waypoints.wait"))
                    .setBounds(fx, rowY, fieldWidth, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(Component.literal("▲"), () -> move(editor, data, index, -1)).style(UiButton.Style.GHOST))
                    .setEnabled(i > 0).setBounds(x + width - button * 3 - 4, rowY, button, button);
            content.add(new UiButton(Component.literal("▼"), () -> move(editor, data, index, 1)).style(UiButton.Style.GHOST))
                    .setEnabled(i < waypoints.size() - 1).setBounds(x + width - button * 2 - 2, rowY, button, button);
            content.add(new UiButton(Component.literal("✕"), () -> {
                data.waypoints.remove(index);
                changedShape.run();
            }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove")).setBounds(x + width - button, rowY, button, button);
            form.gap(Theme.CONTROL_HEIGHT + 3);
        }
        UiRow tools = new UiRow();
        tools.add(new UiButton(form.label("waypoints.give_tool"), () -> editor.sendAction("give_path_tool", new CompoundTag())))
                .tooltip(form.label("waypoints.give_tool"), form.tooltip("waypoints.give_tool"));
        tools.add(new UiButton(form.label("waypoints.clear"), () -> {
            data.waypoints.clear();
            changedShape.run();
        }).style(UiButton.Style.DANGER)).setEnabled(!waypoints.isEmpty())
                .tooltip(form.label("waypoints.clear"), form.tooltip("waypoints.clear"));
        form.gap(2);
        form.full(tools, Theme.CONTROL_HEIGHT);
    }

    private static void move(NpcEditorScreen editor, BehaviorData data, int index, int delta) {
        int target = index + delta;
        if (target >= 0 && target < data.waypoints.size()) {
            Collections.swap(data.waypoints, index, target);
            editor.markDirty(NpcSections.BEHAVIOR);
            editor.rebuildTab();
        }
    }
}

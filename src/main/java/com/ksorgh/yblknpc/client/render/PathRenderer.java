package com.ksorgh.yblknpc.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.PathEditing;
import com.ksorgh.yblknpc.item.PathToolItem;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Draws the selected NPC's waypoints, the lines between them and their numbers while a Path Tool is held. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class PathRenderer {
    private static final long REFRESH_MS = 3000L;

    private record View(UUID npc, String dimension, List<BlockPos> points, List<Integer> waits,
                        BehaviorData.PathMode mode, int current, @Nullable BlockPos home) {
    }

    @Nullable
    private static View view;
    @Nullable
    private static UUID requestedFor;
    private static long lastRequest;

    private PathRenderer() {
    }

    public static void onView(CompoundTag tag) {
        if (!tag.hasUUID("Npc")) {
            return;
        }
        if (tag.getBoolean("Missing")) {
            view = null;
            return;
        }
        List<BlockPos> points = new ArrayList<>();
        List<Integer> waits = new ArrayList<>();
        for (CompoundTag point : NbtUtil.getCompounds(tag, "Waypoints", BehaviorData.MAX_WAYPOINTS)) {
            BlockPos pos = NbtUtil.getPos(point, "Pos");
            if (pos != null) {
                points.add(pos);
                waits.add(point.getInt("Wait"));
            }
        }
        view = new View(tag.getUUID("Npc"), tag.getString("Dimension"), points, waits,
                NbtUtil.getEnum(tag, "Mode", BehaviorData.PathMode.LOOP), tag.getInt("Current"), NbtUtil.getPos(tag, "Home"));
    }

    @Nullable
    private static UUID heldSelection(Player player) {
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (stack.getItem() instanceof PathToolItem||stack.getItem() instanceof com.ksorgh.yblknpc.item.NpcDebugWandItem) {
                return PathToolItem.selected(stack);
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        UUID selection = heldSelection(player);
        if (selection == null) {
            return;
        }
        long now = Util.getMillis();
        // The server owns the path; it is asked again now and then so changes from the editor show up too.
        if (!selection.equals(requestedFor) || now - lastRequest > REFRESH_MS) {
            requestedFor = selection;
            lastRequest = now;
            CompoundTag request = new CompoundTag();
            request.putUUID("Npc", selection);
            NbtTransfer.sendToServer(PathEditing.CHANNEL_REQUEST, request);
        }
        View current = view;
        if (current == null || !current.npc().equals(selection)
                || !current.dimension().equals(minecraft.level.dimension().location().toString())) {
            return;
        }
        render(event.getPoseStack(), event.getCamera().getPosition(), current, minecraft);
    }

    private static void render(PoseStack poseStack, Vec3 camera, View current, Minecraft minecraft) {
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        List<BlockPos> points = current.points();
        int count = points.size();
        for (int i = 0; i < count; i++) {
            BlockPos pos = points.get(i);
            float t = count <= 1 ? 0.0F : i / (float) (count - 1);
            float r = Mth.lerp(t, 0.25F, 1.0F);
            float g = Mth.lerp(t, 0.9F, 0.35F);
            float b = 0.35F;
            boolean isCurrent = i == current.current();
            double inset = isCurrent ? 0.2 : 0.3;
            AABB box = new AABB(pos.getX() + inset, pos.getY(), pos.getZ() + inset,
                    pos.getX() + 1 - inset, pos.getY() + (isCurrent ? 0.6 : 0.4), pos.getZ() + 1 - inset);
            LevelRenderer.renderLineBox(poseStack, lines, box, isCurrent ? 1.0F : r, isCurrent ? 0.95F : g, isCurrent ? 0.2F : b, 1.0F);
            boolean closing = i == count - 1 && current.mode() == BehaviorData.PathMode.LOOP && count > 2;
            if (i < count - 1 || closing) {
                BlockPos next = closing ? points.get(0) : points.get(i + 1);
                line(poseStack, lines, Vec3.atBottomCenterOf(pos).add(0, 0.2, 0), Vec3.atBottomCenterOf(next).add(0, 0.2, 0),
                        r, g, b, closing ? 0.45F : 0.9F);
            }
        }
        if (current.home() != null) {
            BlockPos home = current.home();
            LevelRenderer.renderLineBox(poseStack, lines, new AABB(home).deflate(0.05).setMaxY(home.getY() + 0.05), 0.3F, 0.6F, 1.0F, 1.0F);
        }
        buffers.endBatch(RenderType.lines());

        Font font = minecraft.font;
        for (int i = 0; i < count; i++) {
            BlockPos pos = points.get(i);
            if (pos.distToCenterSqr(camera) > 32 * 32) {
                continue;
            }
            int wait = current.waits().get(i);
            Component label = wait > 0
                    ? Lang.gui("path.label_wait", i + 1, String.format(java.util.Locale.ROOT, "%.1f", wait / 20.0F))
                    : Lang.gui("path.label", i + 1);
            poseStack.pushPose();
            poseStack.translate(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5);
            poseStack.mulPose(minecraft.getEntityRenderDispatcher().cameraOrientation());
            poseStack.scale(-0.025F, -0.025F, 0.025F);
            Matrix4f matrix = poseStack.last().pose();
            float x = -font.width(label) / 2.0F;
            font.drawInBatch(label, x, 0, 0xFFFFFFFF, false, matrix, buffers, Font.DisplayMode.SEE_THROUGH, 0x60000000,
                    LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        }
        buffers.endBatch();
        poseStack.popPose();
    }

    private static void line(PoseStack poseStack, VertexConsumer lines, Vec3 from, Vec3 to, float r, float g, float b, float a) {
        Vec3 normal = to.subtract(from).normalize();
        PoseStack.Pose pose = poseStack.last();
        lines.vertex(pose.pose(), (float) from.x, (float) from.y, (float) from.z).color(r, g, b, a)
                .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
        lines.vertex(pose.pose(), (float) to.x, (float) to.y, (float) to.z).color(r, g, b, a)
                .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
    }
}

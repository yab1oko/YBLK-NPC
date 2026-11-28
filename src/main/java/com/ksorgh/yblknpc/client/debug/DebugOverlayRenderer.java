package com.ksorgh.yblknpc.client.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.item.NpcDebugWandItem;

import java.util.List;

/**
 * While the debug wand is held: a box in the faction's colour around every nearby NPC, a ring showing its aggro
 * radius and the line of its path. The data comes from the server once a second.
 */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class DebugOverlayRenderer {
    private static final int RING_SEGMENTS = 48;

    private DebugOverlayRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !ClientDebug.overlayEnabled) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null || !NpcDebugWandItem.isHolding(player)
                || !minecraft.level.dimension().location().toString().equals(ClientDebug.overlayDimension())) {
            return;
        }
        float partialTick = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        for (ClientDebug.OverlayNpc info : ClientDebug.overlay()) {
            Entity npc = minecraft.level.getEntity(info.id());
            if (npc == null) {
                continue;
            }
            float r = ((info.color() >> 16) & 0xFF) / 255.0F;
            float g = ((info.color() >> 8) & 0xFF) / 255.0F;
            float b = (info.color() & 0xFF) / 255.0F;
            Vec3 pos = npc.getPosition(partialTick);
            AABB box = npc.getBoundingBox().move(pos.subtract(npc.position())).inflate(0.05);
            LevelRenderer.renderLineBox(poseStack, lines, box, r, g, b, 1.0F);
            if (info.aggro() > 0.0F) {
                ring(poseStack, lines, pos.add(0.0, 0.1, 0.0), info.aggro(), r, g, b, 0.6F);
            }
            path(poseStack, lines, info.path(), info.loop(), r, g, b);
            if (info.navigation().getBoolean("Active")) {
                var nav = info.navigation();
                var nodes = nav.getList("Nodes", net.minecraft.nbt.Tag.TAG_COMPOUND);
                Vec3 previous = null;
                for (int i = 0; i < nodes.size(); i++) {
                    BlockPos block = net.minecraft.nbt.NbtUtils.readBlockPos(nodes.getCompound(i));
                    Vec3 center = Vec3.atBottomCenterOf(block).add(0, 0.28, 0);
                    if (previous != null) line(poseStack, lines, previous, center, 0.2F, 0.95F, 1.0F, 1.0F);
                    float size = i + nav.getInt("First") == nav.getInt("Index") ? 0.16F : 0.055F;
                    LevelRenderer.renderLineBox(poseStack, lines, new AABB(center, center).inflate(size), 1, 0.78F, 0.13F, 1);
                    previous = center;
                }
            }
        }
        buffers.endBatch(RenderType.lines());
        poseStack.popPose();
    }

    private static void ring(PoseStack poseStack, VertexConsumer lines, Vec3 center, float radius, float r, float g, float b, float a) {
        Vec3 previous = null;
        for (int i = 0; i <= RING_SEGMENTS; i++) {
            float angle = i / (float) RING_SEGMENTS * Mth.TWO_PI;
            Vec3 point = center.add(Mth.cos(angle) * radius, 0.0, Mth.sin(angle) * radius);
            if (previous != null) {
                line(poseStack, lines, previous, point, r, g, b, a);
            }
            previous = point;
        }
    }

    private static void path(PoseStack poseStack, VertexConsumer lines, List<BlockPos> points, boolean loop, float r, float g, float b) {
        int count = points.size();
        for (int i = 0; i < count; i++) {
            Vec3 from = Vec3.atBottomCenterOf(points.get(i)).add(0.0, 0.15, 0.0);
            LevelRenderer.renderLineBox(poseStack, lines, new AABB(points.get(i)).deflate(0.35).setMaxY(points.get(i).getY() + 0.3),
                    r, g, b, 0.8F);
            if (i < count - 1 || loop && count > 2) {
                Vec3 to = Vec3.atBottomCenterOf(points.get((i + 1) % count)).add(0.0, 0.15, 0.0);
                line(poseStack, lines, from, to, r, g, b, 0.8F);
            }
        }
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

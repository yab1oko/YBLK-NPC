package com.ksorgh.yblknpc.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import com.ksorgh.yblknpc.entity.CorpseEntity;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * Draws a corpse as the NPC's own model lying down: player models on their back, disguised NPCs on their side like a
 * dead mob. The model comes from a client-only NPC with the dead NPC's appearance.
 */
public class CorpseRenderer extends EntityRenderer<CorpseEntity> {
    public CorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.6F;
    }

    @Override
    public void render(CorpseEntity corpse, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight) {
        NpcEntity puppet = corpse.puppet();
        if (puppet != null) {
            // The puppet faces the corpse's direction; player models use the NPC renderer's lying pose (on the back,
            // centred), disguises are laid on their side here.
            float yaw = corpse.getYRot();
            puppet.yBodyRot = puppet.yBodyRotO = yaw;
            puppet.yHeadRot = puppet.yHeadRotO = yaw;
            puppet.setYRot(yaw);
            puppet.setXRot(0.0F);
            poseStack.pushPose();
            if (corpse.appearance().disguiseType() != null) {
                poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
                poseStack.translate(-puppet.getBbWidth() / 2.0F, 0.0F, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            }
            com.ksorgh.yblknpc.client.render.RenderLabels.hidden = true;
            try {
                entityRenderDispatcher.getRenderer(puppet).render(puppet, yaw, partialTick, poseStack, buffers, packedLight);
            } finally {
                com.ksorgh.yblknpc.client.render.RenderLabels.hidden = false;
            }
            poseStack.popPose();
        }
        super.render(corpse, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    /** The name shows while the corpse is looked at, as for mobs. */
    @Override
    protected boolean shouldShowName(CorpseEntity corpse) {
        return corpse.hasCustomName() && corpse == Minecraft.getInstance().crosshairPickEntity;
    }

    @Override
    public ResourceLocation getTextureLocation(CorpseEntity corpse) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

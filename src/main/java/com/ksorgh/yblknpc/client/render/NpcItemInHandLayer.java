package com.ksorgh.yblknpc.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.compat.bettercombat.client.BetterCombatClientBridge;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * The vanilla held item layer, plus the held item movement of a running Better Combat attack animation (what
 * PlayerAnimator adds to the item layer for players).
 */
public class NpcItemInHandLayer extends ItemInHandLayer<NpcEntity, PlayerModel<NpcEntity>> {
    private final ItemInHandRenderer itemRenderer;

    public NpcItemInHandLayer(RenderLayerParent<NpcEntity, PlayerModel<NpcEntity>> parent, ItemInHandRenderer itemRenderer) {
        super(parent, itemRenderer);
        this.itemRenderer = itemRenderer;
    }

    @Override
    protected void renderArmWithItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack,
                                     MultiBufferSource buffers, int light) {
        if (stack.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        getParentModel().translateToHand(arm, poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        boolean left = arm == HumanoidArm.LEFT;
        poseStack.translate((left ? -1 : 1) / 16.0F, 0.125F, -0.625F);
        if (entity instanceof NpcEntity npc && CompatHooks.isLoaded(CompatHooks.BETTER_COMBAT)) {
            BetterCombatClientBridge.applyItemTransform(npc, arm, poseStack);
        }
        itemRenderer.renderItem(entity, stack, context, left, poseStack, buffers, light);
        poseStack.popPose();
    }
}

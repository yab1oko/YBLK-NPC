package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.client.render.NpcItemInHandLayer;
import com.ksorgh.yblknpc.client.render.NpcPlayerModel;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.compat.bettercombat.client.BetterCombatClientBridge;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.faction.Faction;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

final class FabricNpcRenderer extends HumanoidMobRenderer<NpcEntity, PlayerModel<NpcEntity>> {
    private final PlayerModel<NpcEntity> wide;
    private final PlayerModel<NpcEntity> slim;

    FabricNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new NpcPlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        wide = model;
        slim = new NpcPlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        layers.removeIf(layer -> layer instanceof ItemInHandLayer);
        addLayer(new NpcItemInHandLayer(this, context.getItemInHandRenderer()));
        addLayer(new net.minecraft.client.renderer.entity.layers.ArrowLayer<>(context, this));
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override public void render(NpcEntity npc, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (npc.appearance().model == AppearanceData.Model.IMPORTED &&
                com.ksorgh.yblknpc.client.model.ImportedModelRenderer.render(npc, yaw, partial, pose, buffers, light)) {
            speech(npc, partial, pose, buffers);
            if (shouldShowName(npc)) renderNameTag(npc, npc.getDisplayName(), pose, buffers, light,partial);
            return;
        }
        if (npc.appearance().disguiseType() != null && com.ksorgh.yblknpc.client.render.DisguiseRenderer.render(npc, npc.appearance(), yaw, partial, pose, buffers, light)) {
            speech(npc, partial, pose, buffers);
            if (shouldShowName(npc)) renderNameTag(npc, npc.getDisplayName(), pose, buffers, light,partial);
            return;
        }
        model = npc.appearance().model == AppearanceData.Model.ALEX ? slim : wide;
        HumanoidModel.ArmPose mainHand = armPose(npc, InteractionHand.MAIN_HAND);
        HumanoidModel.ArmPose offHand = armPose(npc, InteractionHand.OFF_HAND);
        // A two-handed pose in the main hand wins, like for players.
        if (mainHand.isTwoHanded()) {
            offHand = npc.getOffhandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        }
        boolean rightHanded = npc.getMainArm() == HumanoidArm.RIGHT;
        model.rightArmPose = rightHanded ? mainHand : offHand;
        model.leftArmPose = rightHanded ? offHand : mainHand;
        super.render(npc, yaw, partial, pose, buffers, light);
        speech(npc, partial, pose, buffers);
    }

    private void speech(NpcEntity npc, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (!com.ksorgh.yblknpc.client.render.RenderLabels.hidden)
            com.ksorgh.yblknpc.client.ClientSpeech.render(npc,partial,pose,buffers,entityRenderDispatcher,getFont());
    }

    @Override protected boolean shouldShowName(NpcEntity npc) {
        return !com.ksorgh.yblknpc.client.render.RenderLabels.hidden && npc.getNameVisibility() != com.ksorgh.yblknpc.entity.NameVisibility.NEVER && super.shouldShowName(npc);
    }

    @Override public ResourceLocation getTextureLocation(NpcEntity npc) {
        return com.ksorgh.yblknpc.client.skin.NpcSkins.skinFor(npc.appearance());
    }

    @Override protected void scale(NpcEntity npc, PoseStack pose, float partial) {
        float scale = npc.appearance().scale * 0.9375F;
        pose.scale(scale, scale, scale);
    }

    private static HumanoidModel.ArmPose armPose(NpcEntity npc, InteractionHand hand) {
        ItemStack stack = npc.getItemInHand(hand);
        if (stack.isEmpty()) {
            return HumanoidModel.ArmPose.EMPTY;
        }
        if (npc.isUsingItem() && npc.getUsedItemHand() == hand && npc.getUseItemRemainingTicks() > 0) {
            UseAnim animation = stack.getUseAnimation();
            switch (animation) {
                case BLOCK:
                    return HumanoidModel.ArmPose.BLOCK;
                case BOW:
                    return HumanoidModel.ArmPose.BOW_AND_ARROW;
                case SPEAR:
                    return HumanoidModel.ArmPose.THROW_SPEAR;
                case CROSSBOW:
                    return HumanoidModel.ArmPose.CROSSBOW_CHARGE;
                case SPYGLASS:
                    return HumanoidModel.ArmPose.SPYGLASS;
                case TOOT_HORN:
                    return HumanoidModel.ArmPose.TOOT_HORN;
                case BRUSH:
                    return HumanoidModel.ArmPose.BRUSH;
                default:
                    break;
            }
        } else if (!npc.swinging && stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack)) {
            return HumanoidModel.ArmPose.CROSSBOW_HOLD;
        }
        return HumanoidModel.ArmPose.ITEM;
    }

    /** Lying NPCs are turned onto their back, with the body centred on their position. */
    @Override
    protected void setupRotations(NpcEntity npc, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float bodyScale) {
        super.setupRotations(npc, poseStack, ageInTicks, rotationYaw, partialTick,bodyScale);
        if (npc.appearance().pose == AppearanceData.Pose.LYING && !npc.isPassenger() && npc.deathTime <= 0) {
            float scale = npc.appearance().scale;
            poseStack.translate(0.0F, 0.15F * scale, 0.9F * scale);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        }
        if (CompatHooks.isLoaded(CompatHooks.BETTER_COMBAT)) {
            BetterCombatClientBridge.setupRotations(npc, poseStack, partialTick);
        }
    }

    @Override
    public Vec3 getRenderOffset(NpcEntity npc, float partialTick) {
        AppearanceData appearance = npc.appearance();
        if (appearance.model == AppearanceData.Model.ENTITY || npc.isPassenger()) {
            return super.getRenderOffset(npc, partialTick);
        }
        return switch (appearance.pose) {
            case SITTING -> new Vec3(0.0, -0.6 * appearance.scale, 0.0);
            case SNEAKING -> new Vec3(0.0, -0.125 * appearance.scale, 0.0);
            default -> super.getRenderOffset(npc, partialTick);
        };
    }

    @Override
    protected void renderNameTag(NpcEntity npc, Component name, PoseStack poseStack, MultiBufferSource buffers, int packedLight,float partialTick) {
        int color = com.ksorgh.yblknpc.client.render.NpcNameColors.colorFor(npc);
        Component colored = color >= 0 ? name.copy().withStyle(style -> style.withColor(color)) : name;
        poseStack.pushPose();
        double visualHeight = npc.getBoundingBox().getYsize();
        if (npc.appearance().model == AppearanceData.Model.IMPORTED) {
            var pack = com.ksorgh.yblknpc.client.model.ClientModels.pack(npc.appearance().importedModel);
            if (pack != null) visualHeight = Math.max(visualHeight, pack.model().labelHeight * npc.appearance().scale);
        }
        poseStack.translate(0, Math.max(0, visualHeight + 0.55 - (npc.getBbHeight()+0.5F)), 0);
        super.renderNameTag(npc, colored, poseStack, buffers, packedLight,partialTick);
        renderFactionTag(npc, poseStack, buffers, packedLight);
        poseStack.popPose();
    }

    /**
     * The faction as a smaller second line under the name, in the faction's color, drawn like the name tag itself
     * (seen through walls unless the NPC sneaks). Off for neutral NPCs, per NPC, or in the client settings.
     */
    private void renderFactionTag(NpcEntity npc, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        if (!npc.appearance().factionTag || Faction.NEUTRAL.equals(npc.factionId())
                || !Theme.config(ClientConfig.FACTION_TAGS, true)) {
            return;
        }
        Faction faction = ClientFactions.get(npc.factionId());
        if (faction == null || entityRenderDispatcher.distanceToSqr(npc) > 4096) {
            return;
        }
        Component text = faction.displayName().copy().withStyle(style -> style.withColor(faction.color & 0xFFFFFF));
        boolean seeThrough = !npc.isDiscrete();
        poseStack.pushPose();
        poseStack.translate(0.0F, (npc.getBbHeight()+0.5F), 0.0F);
        poseStack.mulPose(entityRenderDispatcher.cameraOrientation());
        float scale = 0.025F * 0.8F;
        poseStack.scale(-scale, -scale, scale);
        Matrix4f pose = poseStack.last().pose();
        int background = (int) (Minecraft.getInstance().options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        Font font = getFont();
        float x = -font.width(text) / 2.0F;
        // One name line (10 at the name's size) further down.
        float y = 10.0F / 0.8F + 0.5F;
        font.drawInBatch(text, x, y, 0x20FFFFFF, false, pose, buffers, seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL,
                background, packedLight);
        if (seeThrough) {
            font.drawInBatch(text, x, y, 0xFFFFFFFF, false, pose, buffers, Font.DisplayMode.NORMAL, 0, packedLight);
        }
        poseStack.popPose();
    }

}

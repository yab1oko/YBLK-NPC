package com.ksorgh.yblknpc.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.Event;
import org.joml.Matrix4f;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.ClientSpeech;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.client.skin.NpcSkins;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.compat.bettercombat.client.BetterCombatClientBridge;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NameVisibility;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * Renders NPCs as Steve (wide arms) or Alex (slim arms) with their skin, or as any living entity through
 * {@link DisguiseRenderer}. Scale, name color and glow come from the NPC's appearance.
 */
public class NpcRenderer extends HumanoidMobRenderer<NpcEntity, PlayerModel<NpcEntity>> {
    // Players are drawn at 15/16 scale; matching it keeps the model inside the 1.8-block hitbox.
    private static final float PLAYER_SCALE = 0.9375F;

    private final PlayerModel<NpcEntity> wideModel;
    private final PlayerModel<NpcEntity> slimModel;

    public NpcRenderer(EntityRendererProvider.Context context) {
        super(context, new ForgeNpcPlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        wideModel = model;
        slimModel = new ForgeNpcPlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        // Held items also follow Better Combat attack animations.
        layers.removeIf(layer -> layer instanceof ItemInHandLayer);
        addLayer(new NpcItemInHandLayer(this, context.getItemInHandRenderer()));
        addLayer(new net.minecraft.client.renderer.entity.layers.ArrowLayer<>(context, this));
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(NpcEntity npc) {
        return NpcSkins.skinFor(npc.appearance());
    }

    /** Set while a fixed preview (the dialog screen) draws an NPC: no name tag and no speech bubbles. */


    @Override
    public void render(NpcEntity npc, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        AppearanceData appearance = npc.appearance();
        if (appearance.model == AppearanceData.Model.IMPORTED
                && com.ksorgh.yblknpc.client.model.ImportedModelRenderer.render(npc, entityYaw, partialTick, poseStack, buffers, packedLight)) {
            shadowRadius = Math.max(0.2F, npc.getBbWidth() * 0.6F);
            if (!RenderLabels.hidden) {
                renderName(npc, partialTick, poseStack, buffers, packedLight);
                ClientSpeech.render(npc, partialTick, poseStack, buffers, entityRenderDispatcher, getFont());
            }
            return;
        }
        EntityType<?> disguise = appearance.disguiseType();
        if (disguise != null) {
            shadowRadius = Math.max(0.2F, disguise.getWidth() * 0.6F * appearance.scale);
            if (DisguiseRenderer.render(npc, appearance, entityYaw, partialTick, poseStack, buffers, packedLight)) {
                if (!RenderLabels.hidden) {
                    renderName(npc, partialTick, poseStack, buffers, packedLight);
                    ClientSpeech.render(npc, partialTick, poseStack, buffers, entityRenderDispatcher, getFont());
                }
                return;
            }
        }
        shadowRadius = 0.5F * appearance.scale;
        model = appearance.model == AppearanceData.Model.ALEX ? slimModel : wideModel;
        HumanoidModel.ArmPose mainHand = armPose(npc, InteractionHand.MAIN_HAND);
        HumanoidModel.ArmPose offHand = armPose(npc, InteractionHand.OFF_HAND);
        // A two-handed pose in the main hand wins, like for players.
        if (mainHand.isTwoHanded()) {
            offHand = npc.getOffhandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        }
        boolean rightHanded = npc.getMainArm() == HumanoidArm.RIGHT;
        model.rightArmPose = rightHanded ? mainHand : offHand;
        model.leftArmPose = rightHanded ? offHand : mainHand;
        super.render(npc, entityYaw, partialTick, poseStack, buffers, packedLight);
        if (!RenderLabels.hidden) {
            ClientSpeech.render(npc, partialTick, poseStack, buffers, entityRenderDispatcher, getFont());
        }
    }

    /** The name tag part of EntityRenderer#render, for disguises drawn by another renderer. */
    private void renderName(NpcEntity npc, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        RenderNameTagEvent event = new RenderNameTagEvent(npc, npc.getDisplayName(), this, poseStack, buffers, packedLight, partialTick);
        NeoForge.EVENT_BUS.post(event);
        if (event.canRender() != net.neoforged.neoforge.common.util.TriState.FALSE && (event.canRender() == net.neoforged.neoforge.common.util.TriState.TRUE || shouldShowName(npc))) {
            renderNameTag(npc, event.getContent(), poseStack, buffers, packedLight,partialTick);
        }
    }

    @Override
    protected void renderNameTag(NpcEntity npc, Component name, PoseStack poseStack, MultiBufferSource buffers, int packedLight,float partialTick) {
        int color = NpcNameColors.colorFor(npc);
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
        if (faction == null || !ClientHooks.isNameplateInRenderDistance(npc, entityRenderDispatcher.distanceToSqr(npc))) {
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

    /** The same pose rules as for players: drawing bows, charging crossbows, blocking with shields and so on. */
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
        HumanoidModel.ArmPose custom = IClientItemExtensions.of(stack).getArmPose(npc, hand, stack);
        return custom != null ? custom : HumanoidModel.ArmPose.ITEM;
    }

    /** Lying NPCs are turned onto their back, with the body centred on their position. */
    @Override
    protected void setupRotations(NpcEntity npc, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,float entityScale) {
        super.setupRotations(npc, poseStack, ageInTicks, rotationYaw, partialTick,entityScale);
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
    protected void scale(NpcEntity npc, PoseStack poseStack, float partialTick) {
        float scale = PLAYER_SCALE * npc.appearance().scale;
        poseStack.scale(scale, scale, scale);
    }

    @Override
    protected boolean shouldShowName(NpcEntity npc) {
        // ALWAYS is handled by NpcEntity#shouldShowName, HOVER by the vanilla crosshair check.
        return !RenderLabels.hidden && npc.getNameVisibility() != NameVisibility.NEVER && super.shouldShowName(npc);
    }
}

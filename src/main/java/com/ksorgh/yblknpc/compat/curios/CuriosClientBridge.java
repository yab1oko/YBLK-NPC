package com.ksorgh.yblknpc.compat.curios;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.NpcCurios;
import com.ksorgh.yblknpc.registry.ModEntities;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

/**
 * Draws worn curios on player-model NPCs. Curios only adds its own layer to player renderers, so the NPC renderer
 * gets this layer, which asks the same public renderer registry (items without a renderer stay invisible, as on
 * players). The worn items come from the NPC's synced data.
 */
public final class CuriosClientBridge {
    private CuriosClientBridge() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(CuriosClientBridge::onAddLayers);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        EntityRenderer<?> renderer = event.getRenderer(ModEntities.NPC.get());
        if (renderer instanceof LivingEntityRenderer living) {
            living.addLayer(new NpcCuriosLayer<>(living));
        }
    }

    private static final class NpcCuriosLayer<M extends EntityModel<NpcEntity>> extends RenderLayer<NpcEntity, M> {
        private final RenderLayerParent<NpcEntity, M> parent;

        NpcCuriosLayer(RenderLayerParent<NpcEntity, M> parent) {
            super(parent);
            this.parent = parent;
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int light, NpcEntity npc, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            for (NpcCurios.Worn worn : npc.wornCurios()) {
                SlotContext context = new SlotContext(worn.id(), npc, worn.index(), false, true);
                poseStack.pushPose();
                CuriosRendererRegistry.getRenderer(worn.stack().getItem()).ifPresent(renderer -> renderer.render(worn.stack(), context,
                        poseStack, parent, buffers, light, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch));
                poseStack.popPose();
            }
        }
    }
}

package com.ksorgh.yblknpc.compat.epicfight;

import net.minecraftforge.eventbus.api.IEventBus;
import com.ksorgh.yblknpc.registry.ModEntities;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;

/** Client half of the Epic Fight integration: the patched biped renderer for NPCs. */
public final class EpicFightClientBridge {
    private EpicFightClientBridge() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EpicFightClientBridge::onPatchedRenderers);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void onPatchedRenderers(PatchedRenderersEvent.Add event) {
        event.addPatchedEntityRenderer(ModEntities.NPC.get(),
                type -> new PHumanoidRenderer(Meshes.BIPED, event.getContext(), type).initLayerLast(event.getContext(), type));
    }
}

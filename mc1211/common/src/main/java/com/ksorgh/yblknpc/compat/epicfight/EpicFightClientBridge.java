package com.ksorgh.yblknpc.compat.epicfight;

import net.neoforged.bus.api.IEventBus;
import com.ksorgh.yblknpc.registry.ModEntities;
import yesman.epicfight.api.client.event.types.registry.RegisterPatchedRenderersEvent;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;

/** Client half of the Epic Fight integration: the patched biped renderer for NPCs. */
public final class EpicFightClientBridge {
    private EpicFightClientBridge() {
    }

    public static void init(IEventBus modBus) {
        yesman.epicfight.api.client.event.EpicFightClientEventHooks.Registry.ADD_PATCHED_ENTITY.registerEvent(EpicFightClientBridge::onPatchedRenderers);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void onPatchedRenderers(RegisterPatchedRenderersEvent.AddEntity event) {
        event.addPatchedEntityRenderer(ModEntities.NPC.get(),
                type -> new PHumanoidRenderer(Meshes.BIPED, event.getContext(), type).initLayerLast(event.getContext(), type));
    }
}

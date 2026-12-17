package com.ksorgh.yblknpc.entity;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.util.NpcPermissions;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class NpcEntityEvents {
    private NpcEntityEvents() {
    }

    /** Name tags bypass Mob#mobInteract, so renaming by players without edit rights is blocked here. */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof NpcEntity
                && event.getItemStack().is(Items.NAME_TAG)
                && !event.getLevel().isClientSide
                && !NpcPermissions.canEdit(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }
}

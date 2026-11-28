package com.ksorgh.yblknpc.loot;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.entity.CorpseEntity;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Leaves a corpse where an NPC with "corpse" switched on dies. Runs after the other drop handlers (Curios adds the
 * worn curios, "give to killer" takes what fits), so the corpse gets whatever would have fallen on the ground.
 */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class NpcCorpses {
    private NpcCorpses() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof NpcEntity npc) || !npc.spawnData().corpse || npc.isTransient() || npc.level().isClientSide) {
            return;
        }
        List<ItemStack> loot = new ArrayList<>();
        if (npc.spawnData().corpseItems == SpawnData.CorpseItems.CORPSE) {
            Iterator<ItemEntity> it = event.getDrops().iterator();
            while (it.hasNext() && loot.size() < CorpseEntity.SIZE) {
                loot.add(it.next().getItem());
                it.remove();
            }
        }
        CorpseEntity corpse = CorpseEntity.create(npc, event.getSource().getEntity(), loot);
        if (npc.level().addFreshEntity(corpse)) {
            npc.setCorpse(corpse);
        }
    }
}

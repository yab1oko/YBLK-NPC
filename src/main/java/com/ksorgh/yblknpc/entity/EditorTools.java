package com.ksorgh.yblknpc.entity;

import static com.ksorgh.yblknpc.entity.NpcActions.register;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.inventory.CurioSlots;
import com.ksorgh.yblknpc.inventory.NpcEquipmentContainer;
import com.ksorgh.yblknpc.inventory.NpcInventoryMenu;
import com.ksorgh.yblknpc.item.PathToolItem;
import com.ksorgh.yblknpc.registry.ModItems;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class EditorTools {
    static void install() {
        register("open_inventory", (player, npc, data) -> {
            List<CurioSlots.Group> curios = CompatHooks.curioLayout(npc);
            NetworkHooks.openScreen(player, new SimpleMenuProvider(
                    (id, playerInventory, opener) -> new NpcInventoryMenu(id, playerInventory, new NpcEquipmentContainer(npc),
                            npc.inventory(), npc.inventory().activeSize(), npc.getId(), npc, curios, npc.curios().container(curios)),
                    Lang.gui("inventory.title", npc.getDisplayName())), buf -> {
                buf.writeVarInt(npc.getId());
                buf.writeVarInt(npc.inventory().activeSize());
                CurioSlots.write(buf, curios);
            });
        });
    }
}

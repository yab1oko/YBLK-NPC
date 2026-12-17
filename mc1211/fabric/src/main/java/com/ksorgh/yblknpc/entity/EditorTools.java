package com.ksorgh.yblknpc.entity;

final class EditorTools {
    static void install() {
        NpcActions.register("open_inventory", (player, npc, data) -> {
            com.ksorgh.yblknpc.platform.MenuPlatform.open(player, new net.minecraft.world.SimpleMenuProvider(
                    (id, inventory, opener) -> new com.ksorgh.yblknpc.inventory.NpcInventoryMenu(id, inventory, new com.ksorgh.yblknpc.inventory.NpcEquipmentContainer(npc),
                            npc.inventory(),npc.inventory().activeSize(),npc.getId(),npc),
                    com.ksorgh.yblknpc.util.Lang.gui("inventory.title",npc.getDisplayName())), buf -> {
                buf.writeVarInt(npc.getId()); buf.writeVarInt(npc.inventory().activeSize());
                com.ksorgh.yblknpc.inventory.CurioSlots.write(buf,java.util.List.of());
            });
        });
        com.ksorgh.yblknpc.network.NbtTransfer.registerServer("editor_action", (player, tag) ->
                NpcActions.handle(player, tag.getInt("Entity"),tag.getString("Action"),tag.getCompound("Data")));
    }
}

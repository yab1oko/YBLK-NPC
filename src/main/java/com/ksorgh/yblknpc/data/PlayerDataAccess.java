package com.ksorgh.yblknpc.data;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

public abstract class PlayerDataAccess {
    public static final Capability<PlayerNpcData> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
    });

    /** The data of a player; a detached empty instance if the capability is missing (should not happen). */
    public static PlayerNpcData get(Player player) {
        return player.getCapability(CAPABILITY).orElseGet(PlayerNpcData::new);
    }
}

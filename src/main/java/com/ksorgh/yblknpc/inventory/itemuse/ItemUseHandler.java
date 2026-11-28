package com.ksorgh.yblknpc.inventory.itemuse;

import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * One kind of item an NPC knows how to use on its own (food, potions, shields, totems, weapon switching…).
 * Handlers run in registration order a few times per second; the first one that acts ends the round, so an NPC
 * does one thing at a time. Support for new (including modded) items is added by registering a handler in
 * {@link ItemUseHandlers}.
 */
public interface ItemUseHandler {
    /** Tries to start using an item now; true if it did something. */
    boolean tryUse(NpcEntity npc, NpcItemUser user);
}

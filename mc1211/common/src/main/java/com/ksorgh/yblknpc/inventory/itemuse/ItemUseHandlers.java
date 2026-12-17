package com.ksorgh.yblknpc.inventory.itemuse;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Registry of item use handlers, in the order they are tried. */
public final class ItemUseHandlers {
    private static final List<ItemUseHandler> HANDLERS = new CopyOnWriteArrayList<>(List.of(
            new TotemHandler(),
            new HealingHandler(),
            new ShieldHandler(),
            new WeaponSwitchHandler(),
            new PotionThrowHandler(),
            new BuffPotionHandler()));

    private ItemUseHandlers() {
    }

    public static List<ItemUseHandler> all() {
        return HANDLERS;
    }

    public static void register(ItemUseHandler handler) {
        HANDLERS.add(handler);
    }

    /** Adds a handler that is tried before all others. */
    public static void registerFirst(ItemUseHandler handler) {
        HANDLERS.add(0, handler);
    }
}

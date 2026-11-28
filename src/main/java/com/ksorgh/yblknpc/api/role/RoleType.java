package com.ksorgh.yblknpc.api.role;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * A job an NPC can have, chosen on the Role tab. The built-in roles are registered as {@code yblk_npc:<name>}; addons
 * register theirs through {@link com.ksorgh.yblknpc.api.YblkNpcApi#roles()}. A role has its own settings object, a
 * server-side reaction to a player's right click and a server-side tick that runs once a second for every NPC with
 * the role. Its editor section on the Role tab is registered on the client
 * ({@link com.ksorgh.yblknpc.api.client.YblkNpcClientApi#registerRoleEditor}).
 *
 * @param <S> the role's settings
 */
public final class RoleType<S extends RoleSettings> {
    /** Reacts to a right click; true if the role took over the interaction (no trade screen opens then). */
    @FunctionalInterface
    public interface Interaction<S extends RoleSettings> {
        boolean interact(ServerPlayer player, NpcEntity npc, S settings);
    }

    /** Runs once a second (every 20 ticks) for every loaded, living NPC with the role. */
    @FunctionalInterface
    public interface Ticker<S extends RoleSettings> {
        void tick(NpcEntity npc, S settings);
    }

    private final ResourceLocation id;
    private final String nameKey;
    private final String hintKey;
    private final Supplier<S> settings;
    private final Interaction<S> interaction;
    private final Ticker<S> ticker;
    private final Kind kind;
    /** What is written into the NPC's data for this role. */
    private final String storedName;

    private enum Kind { BUILTIN, ADDON, UNKNOWN }

    private RoleType(ResourceLocation id, String nameKey, String hintKey, Supplier<S> settings, Interaction<S> interaction,
                     Ticker<S> ticker, Kind kind, String storedName) {
        this.id = id;
        this.nameKey = nameKey;
        this.hintKey = hintKey;
        this.settings = settings;
        this.interaction = interaction;
        this.ticker = ticker;
        this.kind = kind;
        this.storedName = storedName;
    }

    /**
     * Starts an addon role.
     *
     * @param id       the role id, in the addon's namespace (e.g. {@code my_addon:pawnbroker})
     * @param settings creates the role's default settings
     */
    public static <S extends RoleSettings> Builder<S> builder(ResourceLocation id, Supplier<S> settings) {
        return new Builder<>(id, settings);
    }

    /** One of YBLK NPC's own roles; its behavior lives in the role service, its settings in the Role tab's fields. */
    public static RoleType<RoleSettings> builtin(String name) {
        String key = "gui.yblk_npc.editor.role.type." + name;
        return new RoleType<>(ResourceLocation.fromNamespaceAndPath("yblk_npc", name), key, key + ".hint", () -> RoleSettings.NONE,
                (player, npc, settings) -> false, (npc, settings) -> {
        }, Kind.BUILTIN, name);
    }

    /**
     * A role an NPC was saved with whose addon is not installed: it does nothing, and its name and settings are kept
     * as they are, so the NPC works again once the addon is back.
     */
    public static RoleType<RoleSettings> unknown(String storedName) {
        ResourceLocation id = ResourceLocation.tryParse(storedName);
        return new RoleType<>(id != null ? id : ResourceLocation.fromNamespaceAndPath("yblk_npc", "unknown"),
                "gui.yblk_npc.editor.role.type.unknown", "gui.yblk_npc.editor.role.type.unknown.hint", () -> RoleSettings.NONE,
                (player, npc, settings) -> false, (npc, settings) -> {
        }, Kind.UNKNOWN, storedName);
    }

    public ResourceLocation id() {
        return id;
    }

    public Component displayName() {
        return kind == Kind.UNKNOWN ? Component.translatable(nameKey, storedName) : Component.translatable(nameKey);
    }

    /** A sentence for the Role tab explaining what the role does. */
    public Component hint() {
        return Component.translatable(hintKey);
    }

    public boolean isBuiltin() {
        return kind == Kind.BUILTIN;
    }

    /** Whether the role belongs to an addon that is not installed. */
    public boolean isUnknown() {
        return kind == Kind.UNKNOWN;
    }

    /** The name written into saved NPCs: the plain name for built-in roles (as before roles were registered), else the id. */
    public String storedName() {
        return storedName;
    }

    public S createSettings() {
        return settings.get();
    }

    public boolean interact(ServerPlayer player, NpcEntity npc, S settings) {
        return interaction.interact(player, npc, settings);
    }

    public void tick(NpcEntity npc, S settings) {
        ticker.tick(npc, settings);
    }

    @Override
    public String toString() {
        return id.toString();
    }

    public static final class Builder<S extends RoleSettings> {
        private final ResourceLocation id;
        private final Supplier<S> settings;
        private String nameKey;
        private String hintKey;
        private Interaction<S> interaction = (player, npc, settings) -> false;
        private Ticker<S> ticker = (npc, settings) -> {
        };

        private Builder(ResourceLocation id, Supplier<S> settings) {
            this.id = Objects.requireNonNull(id);
            this.settings = Objects.requireNonNull(settings);
            this.nameKey = "role." + id.getNamespace() + "." + id.getPath();
            this.hintKey = nameKey + ".hint";
        }

        /** Translation key of the name in the role list; {@code <key>.hint} is used for the explanation unless set. */
        public Builder<S> name(String translationKey) {
            this.nameKey = translationKey;
            this.hintKey = translationKey + ".hint";
            return this;
        }

        public Builder<S> hint(String translationKey) {
            this.hintKey = translationKey;
            return this;
        }

        public Builder<S> onInteract(Interaction<S> interaction) {
            this.interaction = Objects.requireNonNull(interaction);
            return this;
        }

        public Builder<S> onTick(Ticker<S> ticker) {
            this.ticker = Objects.requireNonNull(ticker);
            return this;
        }

        public RoleType<S> build() {
            if ("yblk_npc".equals(id.getNamespace()) || "minecraft".equals(id.getNamespace())) {
                throw new IllegalArgumentException("Addon roles need their own namespace: " + id);
            }
            return new RoleType<>(id, nameKey, hintKey, settings, interaction, ticker, Kind.ADDON, id.toString());
        }
    }
}

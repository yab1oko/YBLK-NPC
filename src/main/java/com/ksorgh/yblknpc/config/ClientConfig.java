package com.ksorgh.yblknpc.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Per-player visual settings, stored in {@code config/yblk_npc-client.toml}. */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.ConfigValue<String> THEME;
    public static final ForgeConfigSpec.ConfigValue<String> ACCENT_COLOR;
    public static final ForgeConfigSpec.BooleanValue ANIMATIONS;
    public static final ForgeConfigSpec.DoubleValue ANIMATION_SPEED;
    public static final ForgeConfigSpec.DoubleValue PANEL_OPACITY;

    public static final ForgeConfigSpec.BooleanValue DOWNLOAD_SKINS;
    public static final ForgeConfigSpec.BooleanValue REQUEST_SERVER_SKINS;

    public static final ForgeConfigSpec.BooleanValue SPEECH_BUBBLES;
    public static final ForgeConfigSpec.BooleanValue QUEST_TRACKER;
    public static final ForgeConfigSpec.DoubleValue QUEST_TRACKER_SCALE;
    public static final ForgeConfigSpec.BooleanValue FACTION_TAGS;

    public enum JournalAnchor { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, INVENTORY }
    public static final ForgeConfigSpec.EnumValue<JournalAnchor> JOURNAL_ANCHOR;
    public static final ForgeConfigSpec.BooleanValue JOURNAL_BUTTON;
    public static final ForgeConfigSpec.IntValue JOURNAL_BUTTON_X;
    public static final ForgeConfigSpec.IntValue JOURNAL_BUTTON_Y;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Look and feel of the YBLK NPC interface.")
                .translation("config.yblk_npc.client.interface")
                .push("interface");
        THEME = builder
                .comment("Interface theme: dark, vanilla (standard Minecraft look) or light.")
                .translation("config.yblk_npc.client.interface.theme")
                .define("theme", "dark", value -> value instanceof String s && (s.equals("dark") || s.equals("vanilla") || s.equals("light")));
        ACCENT_COLOR = builder
                .comment("Accent color of buttons, toggles and highlights, as #RRGGBB.")
                .translation("config.yblk_npc.client.interface.accent_color")
                .define("accentColor", "#4C8DFF", value -> value instanceof String s && s.matches("#[0-9a-fA-F]{6}"));
        ANIMATIONS = builder
                .comment("Animate screen transitions, hover effects and scrolling.")
                .translation("config.yblk_npc.client.interface.animations")
                .define("animations", true);
        ANIMATION_SPEED = builder
                .comment("Animation speed multiplier.")
                .translation("config.yblk_npc.client.interface.animation_speed")
                .defineInRange("animationSpeed", 1.0, 0.25, 3.0);
        PANEL_OPACITY = builder
                .comment("Opacity of interface panels (0.5 = very transparent, 1 = opaque).")
                .translation("config.yblk_npc.client.interface.panel_opacity")
                .defineInRange("panelOpacity", 0.9, 0.5, 1.0);
        builder.pop();

        builder.comment("Where NPC skins may be loaded from.")
                .translation("config.yblk_npc.client.skins")
                .push("skins");
        DOWNLOAD_SKINS = builder
                .comment("Download skins by player name or URL from the internet.")
                .translation("config.yblk_npc.client.skins.download_skins")
                .define("downloadSkins", true);
        REQUEST_SERVER_SKINS = builder
                .comment("Ask the server for skin files that are missing locally.")
                .translation("config.yblk_npc.client.skins.request_server_skins")
                .define("requestServerSkins", true);
        builder.pop();

        builder.comment("In-world overlays.")
                .translation("config.yblk_npc.client.hud")
                .push("hud");
        SPEECH_BUBBLES = builder
                .comment("Show NPC lines as speech bubbles above their heads.")
                .translation("config.yblk_npc.client.hud.speech_bubbles")
                .define("speechBubbles", true);
        QUEST_TRACKER = builder
                .comment("Show the tracked quest in the corner of the screen.")
                .translation("config.yblk_npc.client.hud.quest_tracker")
                .define("questTracker", true);
        QUEST_TRACKER_SCALE = builder
                .comment("Size of the quest tracker.")
                .translation("config.yblk_npc.client.hud.quest_tracker_scale")
                .defineInRange("questTrackerScale", 1.0, 0.5, 2.0);
        FACTION_TAGS = builder
                .comment("Show an NPC's faction under its name (NPCs can also hide it themselves).")
                .translation("config.yblk_npc.client.hud.faction_tags")
                .define("factionTags", true);
        builder.pop();

        builder.comment("The journal button in the inventory.")
                .translation("config.yblk_npc.client.journal")
                .push("journal");
        JOURNAL_BUTTON = builder
                .comment("Show a button that opens the journal (quests and factions) in the inventory screen.")
                .translation("config.yblk_npc.client.journal.button")
                .define("button", true);
        JOURNAL_ANCHOR = builder.comment("Preferred corner for the journal button and quest tracker. INVENTORY uses the inventory frame.")
                .translation("yblk_npc.config.journal_anchor").defineEnum("anchor", JournalAnchor.TOP_LEFT);
        JOURNAL_BUTTON_X = builder
                .comment("Horizontal offset from the chosen journal anchor, in scaled GUI pixels.")
                .translation("config.yblk_npc.client.journal.button_x")
                .defineInRange("buttonX", 0, -400, 400);
        JOURNAL_BUTTON_Y = builder
                .comment("Vertical offset from the chosen journal anchor, in scaled GUI pixels.")
                .translation("config.yblk_npc.client.journal.button_y")
                .defineInRange("buttonY", 0, -400, 400);
        builder.pop();

        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}

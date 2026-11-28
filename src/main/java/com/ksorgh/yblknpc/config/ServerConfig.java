package com.ksorgh.yblknpc.config;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

/** Per-world settings, stored in {@code <world>/serverconfig/yblk_npc-server.toml}. */
public final class ServerConfig {
    public static final ForgeConfigSpec.BooleanValue SHARE_MODELS;
    public static final ForgeConfigSpec.IntValue MAX_MODEL_KB;
    public static final ForgeConfigSpec.IntValue GLOBAL_RECRUITS;
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue EDIT_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.BooleanValue CREATIVE_PLAYERS_CAN_EDIT;
    public static final ForgeConfigSpec.IntValue COMMAND_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.DoubleValue MIN_NPC_SCALE;
    public static final ForgeConfigSpec.DoubleValue MAX_NPC_SCALE;
    public static final ForgeConfigSpec.DoubleValue MAX_NPC_HEALTH;

    public static final ForgeConfigSpec.IntValue HATED_AT;
    public static final ForgeConfigSpec.IntValue UNFRIENDLY_AT;
    public static final ForgeConfigSpec.IntValue FRIENDLY_AT;
    public static final ForgeConfigSpec.IntValue HONORED_AT;
    public static final ForgeConfigSpec.BooleanValue NOTIFY_REPUTATION;

    public static final ForgeConfigSpec.BooleanValue SHARE_SKINS;
    public static final ForgeConfigSpec.IntValue MAX_SKIN_KB;
    public static final ForgeConfigSpec.IntValue MAX_SOUND_KB;

    public static final ForgeConfigSpec.ConfigValue<String> CURRENCY_ITEM;
    public static final ForgeConfigSpec.ConfigValue<String> CURRENCY_NBT;
    public static final ForgeConfigSpec.BooleanValue CURRENCY_AS_ITEMS;

    public static final ForgeConfigSpec.LongValue MAIL_POSTAGE;
    public static final ForgeConfigSpec.IntValue MAIL_BOX_SIZE;

    public static final ForgeConfigSpec.BooleanValue NATURAL_SPAWNING;
    public static final ForgeConfigSpec.IntValue NATURAL_SPAWN_INTERVAL;

    public static final ForgeConfigSpec.DoubleValue BODY_TURN;
    public static final ForgeConfigSpec.DoubleValue HEAD_TURN;
    public static final ForgeConfigSpec.BooleanValue PATH_DEBUG_OVERLAY;
    public static final ForgeConfigSpec.IntValue PATH_RECOMPUTE_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue PATH_RECOMPUTE_JITTER_TICKS;
    public static final ForgeConfigSpec.DoubleValue PATH_RETARGET_BLOCKS;
    public static final ForgeConfigSpec.IntValue PATH_STUCK_TIMEOUT_TICKS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Who may create, edit and remove NPCs.")
                .translation("config.yblk_npc.server.permissions")
                .push("permissions");
        EDIT_PERMISSION_LEVEL = builder
                .comment("Minimum operator permission level required to edit NPCs (0 = everyone, 2 = operators with cheat commands, 4 = server owner).")
                .translation("config.yblk_npc.server.permissions.edit_permission_level")
                .defineInRange("editPermissionLevel", 2, 0, 4);
        CREATIVE_PLAYERS_CAN_EDIT = builder
                .comment("Players in creative mode may edit NPCs regardless of their permission level.")
                .translation("config.yblk_npc.server.permissions.creative_players_can_edit")
                .define("creativePlayersCanEdit", true);
        COMMAND_PERMISSION_LEVEL = builder
                .comment("Permission level the \"run command\" action runs with. Only players with at least this level may save NPCs, dialogs, quests or scripts containing such actions, so creative players cannot use NPCs to run operator commands.")
                .translation("config.yblk_npc.server.permissions.command_permission_level")
                .defineInRange("commandActionLevel", 2, 0, 4);
        builder.pop();

        builder.comment("Limits of NPC settings.")
                .translation("config.yblk_npc.server.limits")
                .push("limits");
        MIN_NPC_SCALE = builder
                .comment("Smallest NPC size.")
                .translation("config.yblk_npc.server.limits.min_scale")
                .defineInRange("minScale", 0.1, 0.05, 20.0);
        MAX_NPC_SCALE = builder
                .comment("Largest NPC size.")
                .translation("config.yblk_npc.server.limits.max_scale")
                .defineInRange("maxScale", 10.0, 0.05, 20.0);
        MAX_NPC_HEALTH = builder.comment("Maximum editable NPC health. Raises the vanilla attribute ceiling without lowering another mod's ceiling.")
                .translation("config.yblk_npc.server.limits.max_health")
                .defineInRange("maxHealth", 1_000_000.0, 1024.0, 10_000_000.0);
        builder.pop();

        builder.translation("yblk_npc.config.navigation").push("navigation");
        BODY_TURN = builder.comment("Maximum ground NPC body turn in degrees per movement tick.")
                .translation("yblk_npc.config.body_turn").defineInRange("maxBodyTurnDegreesPerTick", 25.0, 1.0, 90.0);
        HEAD_TURN = builder.comment("Maximum ground NPC head yaw change in degrees per movement tick.")
                .translation("yblk_npc.config.head_turn").defineInRange("maxHeadTurnDegreesPerTick", 35.0, 1.0, 90.0);
        PATH_DEBUG_OVERLAY = builder.comment("Show the selected NPC's actual route to operators holding the debug wand.")
                .translation("yblk_npc.config.path_debug").define("pathDebugOverlay", false);
        PATH_RECOMPUTE_INTERVAL_TICKS = builder.comment("Minimum ticks between routine route updates.")
                .translation("yblk_npc.config.path_interval").defineInRange("pathRecomputeIntervalTicks", 20, 1, 1200);
        PATH_RECOMPUTE_JITTER_TICKS = builder.comment("Random variation on either side of the routine interval.")
                .translation("yblk_npc.config.path_jitter").defineInRange("pathRecomputeJitterTicks", 5, 0, 200);
        PATH_RETARGET_BLOCKS = builder.comment("Destination displacement in blocks before retargeting.")
                .translation("yblk_npc.config.path_retarget").defineInRange("pathRetargetBlocks", 2.0, 0.1, 64.0);
        PATH_STUCK_TIMEOUT_TICKS = builder.comment("Ticks without progress before retrying a route.")
                .translation("yblk_npc.config.path_stuck").defineInRange("pathStuckTimeoutTicks", 80, 10, 1200);
        builder.pop();

        builder.push("models");
        SHARE_MODELS = builder.comment("Send imported model packages to clients on request.")
                .translation("config.yblk_npc.server.models.share").define("shareModels", true);
        MAX_MODEL_KB = builder.comment("Maximum total bytes of one imported model package in KiB.")
                .translation("config.yblk_npc.server.models.max_kb").defineInRange("maxModelKb", 2048, 64, 3072);
        builder.pop();

        builder.comment("Reputation tiers: Hated <= hatedAt < Unfriendly <= unfriendlyAt < Neutral < friendlyAt <= Friendly < honoredAt <= Honored.")
                .translation("config.yblk_npc.server.reputation")
                .push("reputation");
        HATED_AT = builder.translation("config.yblk_npc.server.reputation.hated_at")
                .defineInRange("hatedAt", -500, -10000, 10000);
        UNFRIENDLY_AT = builder.translation("config.yblk_npc.server.reputation.unfriendly_at")
                .defineInRange("unfriendlyAt", -100, -10000, 10000);
        FRIENDLY_AT = builder.translation("config.yblk_npc.server.reputation.friendly_at")
                .defineInRange("friendlyAt", 100, -10000, 10000);
        HONORED_AT = builder.translation("config.yblk_npc.server.reputation.honored_at")
                .defineInRange("honoredAt", 500, -10000, 10000);
        NOTIFY_REPUTATION = builder
                .comment("Tell players when their reputation changes.")
                .translation("config.yblk_npc.server.reputation.notify")
                .define("notifyChanges", true);
        builder.pop();

        builder.comment("Skins, textures, images and sounds shared between the server and its players (folder yblk_npc).")
                .translation("config.yblk_npc.server.skins")
                .push("skins");
        SHARE_SKINS = builder
                .comment("Send files from the server's yblk_npc folder to players who lack them, and accept uploads from editors.")
                .translation("config.yblk_npc.server.skins.share_skins")
                .define("shareSkins", true);
        MAX_SKIN_KB = builder
                .comment("Largest skin, texture or image file, in kilobytes, the server sends or accepts.")
                .translation("config.yblk_npc.server.skins.max_skin_kb")
                .defineInRange("maxSkinKb", 256, 16, 1024);
        MAX_SOUND_KB = builder
                .comment("Largest sound file, in kilobytes, the server sends or accepts.")
                .translation("config.yblk_npc.server.skins.max_sound_kb")
                .defineInRange("maxSoundKb", 2048, 64, 4000);
        builder.pop();

        builder.comment("The currency: what prices are paid with (trades, hiring, transport, postage) and what money rewards are.")
                .translation("config.yblk_npc.server.economy")
                .push("economy");
        CURRENCY_ITEM = builder
                .comment("Item id of the currency, e.g. minecraft:emerald; empty uses the built-in coin (yblk_npc:coin).")
                .translation("config.yblk_npc.server.economy.currency_item")
                .define("currencyItem", "", value -> value instanceof String s && (s.isEmpty() || ResourceLocation.isValidResourceLocation(s)));
        CURRENCY_NBT = builder
                .comment("NBT a currency item must have (SNBT, e.g. {display:{Name:'\"Gold mark\"'}}); empty accepts the item with any NBT.")
                .translation("config.yblk_npc.server.economy.currency_nbt")
                .define("currencyNbt", "");
        CURRENCY_AS_ITEMS = builder
                .comment("Money rewards (quests, actions, resource givers) are handed out as currency items instead of going to the wallet.")
                .translation("config.yblk_npc.server.economy.rewards_as_items")
                .define("rewardsAsItems", false);
        builder.pop();

        builder.comment("Letters between players.")
                .translation("config.yblk_npc.server.mail")
                .push("mail");
        MAIL_POSTAGE = builder
                .comment("Money a player pays to send a letter.")
                .translation("config.yblk_npc.server.mail.postage")
                .defineInRange("postage", 0L, 0L, 1_000_000L);
        MAIL_BOX_SIZE = builder
                .comment("Most letters a mailbox holds; further letters are refused.")
                .translation("config.yblk_npc.server.mail.box_size")
                .defineInRange("boxSize", 100, 1, 1000);
        builder.pop();

        builder.comment("NPCs appearing by themselves according to the spawn rules.")
                .translation("config.yblk_npc.server.spawning")
                .push("spawning");
        NATURAL_SPAWNING = builder
                .comment("Run the natural spawn rules.")
                .translation("config.yblk_npc.server.spawning.natural_spawning")
                .define("naturalSpawning", true);
        NATURAL_SPAWN_INTERVAL = builder
                .comment("Seconds between two spawn attempts of every rule around every player.")
                .translation("config.yblk_npc.server.spawning.interval")
                .defineInRange("intervalSeconds", 30, 1, 3600);
        builder.pop();

        GLOBAL_RECRUITS = builder.defineInRange("recruiter.globalPlayerLimit", 16, 1, 1024);
        SPEC = builder.build();
    }

    private ServerConfig() {
    }
}

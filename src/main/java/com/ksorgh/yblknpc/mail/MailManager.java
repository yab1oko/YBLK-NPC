package com.ksorgh.yblknpc.mail;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.Param;
import com.ksorgh.yblknpc.action.Placeholders;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Letters between players and from NPCs, with up to four attached items ({@code data/yblk_npc_mail.dat}). */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class MailManager extends SavedData {
    public static final String CHANNEL_OPEN = "mail_open";
    public static final String CHANNEL_BOX = "mail_box";
    public static final String CHANNEL_SEND = "mail_send";
    public static final String CHANNEL_CLAIM = "mail_claim";
    public static final String CHANNEL_DELETE = "mail_delete";
    public static final String CHANNEL_READ = "mail_read";
    public static final int MAX_ITEMS = 4;
    private static final String DATA_NAME = "yblk_npc_mail";

    public static final class Letter {
        public long id;
        public String from = "";
        public String subject = "";
        public String body = "";
        public final List<ItemStack> items = new ArrayList<>();
        public long sent;
        public boolean read;

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Id", id);
            tag.putString("From", from);
            tag.putString("Subject", subject);
            tag.putString("Body", body);
            ListTag list = new ListTag();
            for (ItemStack stack : items) {
                CompoundTag entry = new CompoundTag();
                NbtUtil.putItem(entry, "Item", stack);
                list.add(entry);
            }
            tag.put("Items", list);
            tag.putLong("Sent", sent);
            tag.putBoolean("Read", read);
            return tag;
        }

        public static Letter load(CompoundTag tag) {
            Letter letter = new Letter();
            letter.id = tag.getLong("Id");
            letter.from = NbtUtil.getString(tag, "From", "", 64);
            letter.subject = NbtUtil.getString(tag, "Subject", "", 64);
            letter.body = NbtUtil.getString(tag, "Body", "", 2048);
            for (CompoundTag entry : NbtUtil.getCompounds(tag, "Items", MAX_ITEMS)) {
                ItemStack stack = NbtUtil.getItem(entry, "Item");
                if (!stack.isEmpty()) {
                    letter.items.add(stack);
                }
            }
            letter.sent = tag.getLong("Sent");
            letter.read = tag.getBoolean("Read");
            return letter;
        }
    }

    private final Map<UUID, List<Letter>> boxes = new HashMap<>();
    private long nextId = 1;

    public static MailManager get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(MailManager::load, MailManager::new, DATA_NAME);
    }

    private static MailManager load(CompoundTag tag) {
        MailManager manager = new MailManager();
        manager.nextId = Math.max(1, tag.getLong("NextId"));
        CompoundTag boxes = tag.getCompound("Boxes");
        for (String key : boxes.getAllKeys()) {
            try {
                UUID owner = UUID.fromString(key);
                List<Letter> letters = new ArrayList<>();
                ListTag list = boxes.getList(key, Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    letters.add(Letter.load(list.getCompound(i)));
                }
                manager.boxes.put(owner, letters);
            } catch (IllegalArgumentException ignored) {
                // Not a player id: skip the entry.
            }
        }
        return manager;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("NextId", nextId);
        CompoundTag boxesTag = new CompoundTag();
        boxes.forEach((owner, letters) -> {
            ListTag list = new ListTag();
            letters.forEach(letter -> list.add(letter.save()));
            boxesTag.put(owner.toString(), list);
        });
        tag.put("Boxes", boxesTag);
        return tag;
    }

    public List<Letter> box(UUID owner) {
        return boxes.computeIfAbsent(owner, id -> new ArrayList<>());
    }

    /** Delivers a letter; false if the recipient's mailbox is full. */
    public boolean deliver(MinecraftServer server, UUID to, Letter letter) {
        List<Letter> box = box(to);
        if (box.size() >= ServerConfig.MAIL_BOX_SIZE.get()) {
            return false;
        }
        letter.id = nextId++;
        letter.sent = System.currentTimeMillis();
        box.add(0, letter);
        setDirty();
        ServerPlayer online = server.getPlayerList().getPlayer(to);
        if (online != null) {
            online.sendSystemMessage(Lang.msg("mail.received", letter.from).withStyle(style -> style.withColor(ChatFormatting.GOLD)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/npcmail"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Lang.msg("mail.open_hint")))));
        }
        return true;
    }

    public static void sendBox(ServerPlayer player) {
        ListTag list = new ListTag();
        for (Letter letter : get(player.server).box(player.getUUID())) {
            list.add(letter.save());
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Letters", list);
        tag.putLong("Postage", ServerConfig.MAIL_POSTAGE.get());
        NbtTransfer.sendToPlayer(player, CHANNEL_BOX, tag);
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_OPEN, (player, tag) -> sendBox(player));
        NbtTransfer.registerServer(CHANNEL_SEND, MailManager::send);
        NbtTransfer.registerServer(CHANNEL_READ, (player, tag) -> {
            for (Letter letter : get(player.server).box(player.getUUID())) {
                if (letter.id == tag.getLong("Id") && !letter.read) {
                    letter.read = true;
                    get(player.server).setDirty();
                }
            }
        });
        NbtTransfer.registerServer(CHANNEL_CLAIM, (player, tag) -> {
            MailManager manager = get(player.server);
            for (Letter letter : manager.box(player.getUUID())) {
                if (letter.id == tag.getLong("Id")) {
                    for (ItemStack stack : letter.items) {
                        if (!player.getInventory().add(stack.copy())) {
                            player.drop(stack.copy(), false);
                        }
                    }
                    letter.items.clear();
                    manager.setDirty();
                }
            }
            sendBox(player);
        });
        NbtTransfer.registerServer(CHANNEL_DELETE, (player, tag) -> {
            MailManager manager = get(player.server);
            // Letters with unclaimed items are kept, so nothing is lost by accident.
            if (manager.box(player.getUUID()).removeIf(letter -> letter.id == tag.getLong("Id") && letter.items.isEmpty())) {
                manager.setDirty();
            }
            sendBox(player);
        });
        Actions.register(ActionType.of("send_mail", List.of(Param.text("Subject", ""), Param.text("Text", ""), Param.of("Item", Param.Kind.ITEM)),
                (cfg, ctx) -> {
                    ServerPlayer player = ctx.player();
                    if (player == null) {
                        return;
                    }
                    Letter letter = new Letter();
                    letter.from = ctx.npc() != null ? ctx.npc().getName().getString() : Lang.gui("mail.server").getString();
                    letter.subject = Placeholders.apply(cfg.getString("Subject"), ctx);
                    letter.body = Placeholders.apply(cfg.getString("Text"), ctx);
                    ItemStack item = NbtUtil.getItem(cfg, "Item");
                    if (!item.isEmpty()) {
                        letter.items.add(item.copy());
                    }
                    get(player.server).deliver(player.server, player.getUUID(), letter);
                }));
    }

    /** A player sends a letter; the attached items are taken from the given inventory slots. */
    private static void send(ServerPlayer player, CompoundTag tag) {
        MinecraftServer server = player.server;
        String to = NbtUtil.getString(tag, "To", "", 16);
        Optional<GameProfile> profile = server.getProfileCache() != null ? server.getProfileCache().get(to) : Optional.empty();
        if (profile.isEmpty()) {
            player.displayClientMessage(Lang.msg("mail.unknown_player", to).withStyle(ChatFormatting.RED), false);
            return;
        }
        long postage = ServerConfig.MAIL_POSTAGE.get();
        if (!Currency.canPay(player, postage)) {
            player.displayClientMessage(Lang.msg("role.cannot_afford").withStyle(ChatFormatting.RED), false);
            return;
        }
        Letter letter = new Letter();
        letter.from = player.getGameProfile().getName();
        letter.subject = NbtUtil.getString(tag, "Subject", "", 64);
        letter.body = NbtUtil.getString(tag, "Body", "", 2048);
        Set<Integer> slots = new HashSet<>();
        for (int slot : tag.getIntArray("Slots")) {
            if (slots.size() < MAX_ITEMS && slot >= 0 && slot < player.getInventory().items.size()) {
                slots.add(slot);
            }
        }
        MailManager manager = get(server);
        if (manager.box(profile.get().getId()).size() >= ServerConfig.MAIL_BOX_SIZE.get()) {
            player.displayClientMessage(Lang.msg("mail.box_full", to).withStyle(ChatFormatting.RED), false);
            return;
        }
        for (int slot : slots) {
            ItemStack stack = player.getInventory().items.get(slot);
            if (!stack.isEmpty()) {
                letter.items.add(stack.copy());
                player.getInventory().items.set(slot, ItemStack.EMPTY);
            }
        }
        Currency.pay(player, postage);
        manager.deliver(server, profile.get().getId(), letter);
        player.displayClientMessage(Lang.msg("mail.sent", profile.get().getName()).withStyle(ChatFormatting.GREEN), false);
        sendBox(player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            long unread = get(player.server).box(player.getUUID()).stream().filter(letter -> !letter.read).count();
            if (unread > 0) {
                player.sendSystemMessage(Lang.msg("mail.unread", unread).withStyle(style -> style.withColor(ChatFormatting.GOLD)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/npcmail"))));
            }
        }
    }
}

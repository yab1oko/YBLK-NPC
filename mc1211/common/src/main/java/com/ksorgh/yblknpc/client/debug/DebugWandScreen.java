package com.ksorgh.yblknpc.client.debug;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiList;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiPopup;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.debug.NpcDebug;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The NPC Debug Wand screen: every loaded NPC, grouped by faction, distance, dimension, role or template, with search
 * and sorting. Actions on the selected NPC or the whole group are sent to the server, which checks and performs them.
 */
public class DebugWandScreen extends UiScreen {
    public enum GroupBy { FACTION, DISTANCE, DIMENSION, ROLE, TEMPLATE }

    public enum Sort { NAME, DISTANCE, HEALTH }

    private record Group(String key, Component label, int color, List<ClientDebug.NpcInfo> npcs) {
    }

    private static final String ALL = "*";
    /** The group of NPCs that died or left and wait to come back. */
    private static final String DEAD = "#dead";
    // Remembered while the game runs, so the screen opens the way it was left.
    private static GroupBy groupBy = GroupBy.FACTION;
    private static Sort sort = Sort.NAME;
    private static int radius = 64;
    /** "Bring here" takes a riding NPC with its mount, or off it first. */
    private static boolean withMount = true;

    private String search = "";
    private String selectedGroup = ALL;
    @Nullable
    private UUID selectedNpc;
    @Nullable
    private UiList<Group> groupList;
    @Nullable
    private UiList<ClientDebug.NpcInfo> npcList;
    private final List<Group> groups = new ArrayList<>();
    private int statusWidth;

    public DebugWandScreen() {
        super(Lang.gui("debug.title"), null);
    }

    /** New data from the server. */
    public void refresh() {
        refreshLists();
    }

    @Override
    protected void build() {
        int w = Math.min(620, width - 20);
        int h = Math.min(360, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;

        int x = px + 8;
        UiTextField searchField = new UiTextField(Lang.gui("common.search"));
        searchField.placeholder(Lang.gui("common.search"));
        searchField.setValue(search);
        searchField.onChange(value -> {
            search = value;
            refreshLists();
        });
        panel.add(searchField).setBounds(x, top, 140, Theme.CONTROL_HEIGHT);
        x += 144;
        panel.add(new UiDropdown<>(() -> List.of(GroupBy.values()), value -> Lang.gui("debug.group_by." + lower(value)), () -> groupBy,
                value -> {
                    groupBy = value;
                    selectedGroup = ALL;
                    rebuild();
                })).tooltip(Lang.gui("debug.group_by"), Lang.gui("debug.group_by.tooltip")).setBounds(x, top, 120, Theme.CONTROL_HEIGHT);
        x += 124;
        panel.add(new UiDropdown<>(() -> List.of(Sort.values()), value -> Lang.gui("debug.sort." + lower(value)), () -> sort,
                value -> {
                    sort = value;
                    refreshLists();
                })).tooltip(Lang.gui("debug.sort"), Lang.gui("debug.sort.tooltip")).setBounds(x, top, 110, Theme.CONTROL_HEIGHT);
        x += 114;
        if (groupBy == GroupBy.DISTANCE) {
            panel.add(new UiNumberField(Lang.gui("debug.radius"), 4, 1024, 4, true, () -> radius, value -> {
                radius = (int) value;
                refreshLists();
            })).tooltip(Lang.gui("debug.radius"), Lang.gui("debug.radius.tooltip")).setBounds(x, top, 54, Theme.CONTROL_HEIGHT);
            x += 58;
        }
        // Refresh and the switches sit in the bottom bar, so the top row fits narrow screens.
        int right = px + w - 8;
        int barY = py + h - Theme.CONTROL_HEIGHT - 5;
        panel.add(new UiButton(Lang.gui("debug.refresh"), () -> NbtTransfer.sendToServer(NpcDebug.CHANNEL_REQUEST, new CompoundTag())))
                .tooltip(Lang.gui("debug.refresh"), Lang.gui("debug.refresh.tooltip")).setBounds(right - 70, barY, 70, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("debug.overlay"), () -> ClientDebug.overlayEnabled = !ClientDebug.overlayEnabled)
                .style(UiButton.Style.SECONDARY).selected(() -> ClientDebug.overlayEnabled))
                .tooltip(Lang.gui("debug.overlay"), Lang.gui("debug.overlay.tooltip"))
                .setBounds(right - 70 - 4 - 80, barY, 80, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("debug.with_mount"), () -> withMount = !withMount)
                .style(UiButton.Style.SECONDARY).selected(() -> withMount))
                .tooltip(Lang.gui("debug.with_mount"), Lang.gui("debug.with_mount.tooltip"))
                .setBounds(right - 70 - 4 - 80 - 4 - 80, barY, 80, Theme.CONTROL_HEIGHT);
        statusWidth = w - 16 - 70 - 80 - 80 - 16;

        int listTop = top + Theme.CONTROL_HEIGHT + 6;
        int buttonsHeight = Theme.CONTROL_HEIGHT * 2 + 6;
        int bottom = barY - 6;
        int groupWidth = Math.min(180, w / 3);
        groupList = new UiList<Group>(Group::label).secondary(group -> Lang.gui("debug.count", group.npcs().size()))
                .color(Group::color).rowHeight(24).selected(this::currentGroup).onSelect(group -> {
                    boolean wasDead = deadSelected();
                    selectedGroup = group.key();
                    selectedNpc = null;
                    if (wasDead != deadSelected()) {
                        // The dead group has its own actions.
                        rebuild();
                    } else {
                        refreshLists();
                    }
                });
        panel.add(groupList).setBounds(px + 8, listTop, groupWidth, bottom - listTop);

        int lx = px + groupWidth + 14;
        int lw = w - groupWidth - 22;
        boolean dead = deadSelected();
        npcList = new UiList<ClientDebug.NpcInfo>(npc -> Component.literal(npc.name())).secondary(this::details).rowHeight(24)
                .rowTooltip(npc -> npc.dead() == null && !npc.healthDebug().isEmpty() ? com.ksorgh.yblknpc.debug.NpcHealthInfo.lines(npc.healthDebug()) : List.of(details(npc)))
                .color(npc -> factionColor(npc.faction()))
                .selected(this::currentNpc).onSelect(npc -> selectedNpc = npc.uuid())
                .onActivate(npc -> act(dead ? "dead_tp_death" : "tp_to", List.of(npc)))
                .emptyText(Lang.gui(dead ? "debug.dead.empty" : "debug.empty"));
        panel.add(npcList).setBounds(lx, listTop, lw, bottom - listTop - buttonsHeight - 4);

        int by = bottom - buttonsHeight;
        if (dead) {
            buildDeadButtons(panel, lx, by, lw);
            addStatus(panel, px, py, w, h);
            refreshLists();
            return;
        }
        int bw = (lw - 4 * 4) / 5;
        npcButton(panel, "tp_to", lx, by, bw, UiButton.Style.PRIMARY, npc -> act("tp_to", List.of(npc)));
        npcButton(panel, "tp_here", lx + (bw + 4), by, bw, UiButton.Style.SECONDARY, npc -> act("tp_here", List.of(npc)));
        npcButton(panel, "edit", lx + (bw + 4) * 2, by, bw, UiButton.Style.SECONDARY, npc -> {
            act("edit", List.of(npc));
        });
        npcButton(panel, "glow", lx + (bw + 4) * 3, by, bw, UiButton.Style.SECONDARY, npc -> act("glow", List.of(npc)));
        npcButton(panel, "delete", lx + (bw + 4) * 4, by, lw - (bw + 4) * 4, UiButton.Style.DANGER,
                npc -> confirm("delete", List.of(npc)));

        int gy = by + Theme.CONTROL_HEIGHT + 6;
        int gw = (lw - 3 * 4) / 4;
        groupButton(panel, "tp_all", lx, gy, gw, UiButton.Style.SECONDARY, npcs -> confirm("tp_here", npcs));
        groupButton(panel, "glow_all", lx + (gw + 4), gy, gw, UiButton.Style.SECONDARY, npcs -> act("glow", npcs));
        groupButton(panel, "bulk_edit", lx + (gw + 4) * 2, gy, gw, UiButton.Style.SECONDARY, this::openBulkEdit);
        groupButton(panel, "delete_all", lx + (gw + 4) * 3, gy, lw - (gw + 4) * 3, UiButton.Style.DANGER, npcs -> confirm("delete", npcs));

        addStatus(panel, px, py, w, h);
        refreshLists();
    }

    /** Respawn now, go to the corpse or the place of death, forget for good; for one NPC or the whole group. */
    private void buildDeadButtons(UiPanel panel, int lx, int by, int lw) {
        int bw = (lw - 3 * 4) / 4;
        npcButton(panel, "respawn", lx, by, bw, UiButton.Style.PRIMARY, npc -> act("dead_respawn", List.of(npc)));
        UiButton corpse = npcButton(panel, "tp_corpse", lx + (bw + 4), by, bw, UiButton.Style.SECONDARY,
                npc -> act("dead_tp_corpse", List.of(npc)));
        corpse.enabledWhen(() -> currentNpc() != null && currentNpc().dead() != null && currentNpc().dead().corpsePos() != null);
        npcButton(panel, "tp_death", lx + (bw + 4) * 2, by, bw, UiButton.Style.SECONDARY, npc -> act("dead_tp_death", List.of(npc)));
        npcButton(panel, "forget", lx + (bw + 4) * 3, by, lw - (bw + 4) * 3, UiButton.Style.DANGER, npc -> confirm("dead_forget", List.of(npc)));

        int gy = by + Theme.CONTROL_HEIGHT + 6;
        int gw = (lw - 4) / 2;
        groupButton(panel, "respawn_all", lx, gy, gw, UiButton.Style.SECONDARY, npcs -> confirm("dead_respawn", npcs));
        groupButton(panel, "forget_all", lx + gw + 4, gy, lw - gw - 4, UiButton.Style.DANGER, npcs -> confirm("dead_forget", npcs));
    }

    private void addStatus(UiPanel panel, int px, int py, int w, int h) {
        panel.add(new UiLabel(() -> Lang.gui("debug.status", ClientDebug.npcs().size(), groupNpcs().size(), ClientDebug.dead().size()))
                .color(Theme.TEXT_MUTED)).setBounds(px + 8, py + h - Theme.CONTROL_HEIGHT - 1, Math.max(40, statusWidth), 10);
    }

    private boolean deadSelected() {
        return DEAD.equals(selectedGroup);
    }

    private UiButton npcButton(UiPanel panel, String key, int x, int y, int w, UiButton.Style style, Consumer<ClientDebug.NpcInfo> action) {
        UiButton button = new UiButton(Lang.gui("debug.npc." + key), () -> {
            ClientDebug.NpcInfo npc = currentNpc();
            if (npc != null) {
                action.accept(npc);
            }
        }).style(style);
        button.enabledWhen(() -> currentNpc() != null);
        panel.add(button).tooltip(Lang.gui("debug.npc." + key), Lang.gui("debug.npc." + key + ".tooltip")).setBounds(x, y, w, Theme.CONTROL_HEIGHT);
        return button;
    }

    private void groupButton(UiPanel panel, String key, int x, int y, int w, UiButton.Style style, Consumer<List<ClientDebug.NpcInfo>> action) {
        UiButton button = new UiButton(Lang.gui("debug.group." + key), () -> {
            List<ClientDebug.NpcInfo> npcs = groupNpcs();
            if (!npcs.isEmpty()) {
                action.accept(npcs);
            }
        }).style(style);
        button.enabledWhen(() -> !groupNpcs().isEmpty());
        panel.add(button).tooltip(Lang.gui("debug.group." + key), Lang.gui("debug.group." + key + ".tooltip")).setBounds(x, y, w, Theme.CONTROL_HEIGHT);
    }

    // ---- grouping and filtering --------------------------------------------------------------------------------

    private void refreshLists() {
        groups.clear();
        List<ClientDebug.NpcInfo> matching = new ArrayList<>();
        String query = search.trim().toLowerCase(Locale.ROOT);
        for (ClientDebug.NpcInfo npc : ClientDebug.npcs()) {
            if (query.isEmpty() || npc.name().toLowerCase(Locale.ROOT).contains(query)) {
                matching.add(npc);
            }
        }
        matching.sort(comparator());
        groups.add(new Group(ALL, Lang.gui("debug.group.all"), Theme.TEXT, matching));
        List<ClientDebug.NpcInfo> dead = new ArrayList<>();
        for (ClientDebug.NpcInfo npc : ClientDebug.dead()) {
            if (query.isEmpty() || npc.name().toLowerCase(Locale.ROOT).contains(query)) {
                dead.add(npc);
            }
        }
        dead.sort(Comparator.comparing(ClientDebug.NpcInfo::name, String.CASE_INSENSITIVE_ORDER));
        groups.add(new Group(DEAD, Lang.gui("debug.group.dead"), Theme.DANGER, dead));
        Map<String, Group> byKey = new LinkedHashMap<>();
        for (ClientDebug.NpcInfo npc : matching) {
            String key = groupKey(npc);
            byKey.computeIfAbsent(key, k -> new Group(k, groupLabel(k), groupColor(k), new ArrayList<>())).npcs().add(npc);
        }
        List<Group> sorted = new ArrayList<>(byKey.values());
        if (groupBy != GroupBy.DISTANCE) {
            sorted.sort(Comparator.comparing(group -> group.label().getString(), String.CASE_INSENSITIVE_ORDER));
        }
        groups.addAll(sorted);
        if (currentGroup() == null) {
            selectedGroup = ALL;
        }
        if (groupList != null) {
            groupList.setItems(groups);
        }
        if (npcList != null) {
            npcList.setItems(groupNpcs());
        }
    }

    private Comparator<ClientDebug.NpcInfo> comparator() {
        return switch (sort) {
            case NAME -> Comparator.comparing(ClientDebug.NpcInfo::name, String.CASE_INSENSITIVE_ORDER);
            case DISTANCE -> Comparator.comparingDouble(this::distance);
            case HEALTH -> Comparator.comparingDouble(npc -> npc.health() / Math.max(1.0F, npc.maxHealth()));
        };
    }

    /** Blocks from the player, or infinity in another dimension. */
    private double distance(ClientDebug.NpcInfo npc) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !player.level().dimension().location().toString().equals(npc.dimension())) {
            return Double.POSITIVE_INFINITY;
        }
        return player.position().distanceTo(npc.pos());
    }

    private String groupKey(ClientDebug.NpcInfo npc) {
        return switch (groupBy) {
            case FACTION -> npc.faction();
            case DISTANCE -> {
                double distance = distance(npc);
                yield Double.isInfinite(distance) ? "other" : distance <= radius ? "near" : "far";
            }
            case DIMENSION -> npc.dimension();
            case ROLE -> npc.role();
            case TEMPLATE -> npc.template();
        };
    }

    private Component groupLabel(String key) {
        return switch (groupBy) {
            case FACTION -> {
                ClientDebug.FactionInfo faction = ClientDebug.factions().get(key);
                yield Component.literal(faction != null ? faction.name() : key);
            }
            case DISTANCE -> key.equals("near") ? Lang.gui("debug.group.near", radius)
                    : key.equals("far") ? Lang.gui("debug.group.far", radius) : Lang.gui("debug.group.other_dimension");
            case DIMENSION -> Component.literal(key);
            case ROLE -> com.ksorgh.yblknpc.role.RoleTypes.byStoredName(key).displayName();
            case TEMPLATE -> key.isEmpty() ? Lang.gui("debug.group.no_template") : Component.literal(ClientIndex.templateName(key));
        };
    }

    private int groupColor(String key) {
        return groupBy == GroupBy.FACTION ? factionColor(key) : Theme.TEXT;
    }

    private static int factionColor(String faction) {
        ClientDebug.FactionInfo info = ClientDebug.factions().get(faction);
        return info != null ? Theme.readable(0xFF000000 | info.color()) : Theme.TEXT;
    }

    private Component details(ClientDebug.NpcInfo npc) {
        ClientDebug.Dead dead = npc.dead();
        if (dead != null) {
            long seconds = dead.secondsLeft();
            Component status = seconds >= 0 ? (dead.when().isEmpty() ? Lang.gui("debug.dead.respawn_in", seconds)
                    : Lang.gui("debug.dead.waits_" + dead.when())) : Lang.gui("debug.dead.manual");
            Component death = dead.deathPos() != null ? place(dead.deathDimension(), dead.deathPos()) : Lang.gui("debug.dead.left");
            Component corpse = dead.corpsePos() != null ? place(dead.corpseDimension(), dead.corpsePos()) : Lang.gui("debug.dead.no_corpse");
            return Lang.gui("debug.dead.details", status, death, corpse);
        }
        double distance = distance(npc);
        String where = Double.isInfinite(distance) ? npc.dimension() : Math.round(distance) + " m";
        ClientDebug.FactionInfo faction = ClientDebug.factions().get(npc.faction());
        return Lang.gui("debug.details", where, faction != null ? faction.name() : npc.faction(),
                Math.round(npc.health()), Math.round(npc.maxHealth()));
    }

    /** Coordinates, with the dimension when it is not the player's. */
    private static Component place(@Nullable String dimension, Vec3 pos) {
        String coordinates = Math.round(pos.x) + ", " + Math.round(pos.y) + ", " + Math.round(pos.z);
        Player player = Minecraft.getInstance().player;
        if (dimension != null && (player == null || !player.level().dimension().location().toString().equals(dimension))) {
            return Component.literal(coordinates + " (" + dimension + ")");
        }
        return Component.literal(coordinates);
    }

    @Nullable
    private Group currentGroup() {
        for (Group group : groups) {
            if (group.key().equals(selectedGroup)) {
                return group;
            }
        }
        return null;
    }

    private List<ClientDebug.NpcInfo> groupNpcs() {
        Group group = currentGroup();
        return group != null ? group.npcs() : List.of();
    }

    @Nullable
    private ClientDebug.NpcInfo currentNpc() {
        for (ClientDebug.NpcInfo npc : groupNpcs()) {
            if (npc.uuid().equals(selectedNpc)) {
                return npc;
            }
        }
        return null;
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    // ---- actions -----------------------------------------------------------------------------------------------

    private void act(String action, List<ClientDebug.NpcInfo> npcs) {
        act(action, npcs, null);
    }

    private void act(String action, List<ClientDebug.NpcInfo> npcs, @Nullable CompoundTag changes) {
        ListTag ids = new ListTag();
        for (ClientDebug.NpcInfo npc : npcs) {
            ids.add(NbtUtils.createUUID(npc.uuid()));
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("Action", action);
        tag.put("Npcs", ids);
        if (changes != null) {
            tag.put("Changes", changes);
        }
        if (action.equals("tp_here")) {
            tag.putBoolean("WithMount", withMount);
        }
        NbtTransfer.sendToServer(NpcDebug.CHANNEL_ACTION, tag);
        if (action.equals("tp_to") || action.equals("dead_tp_corpse") || action.equals("dead_tp_death")) {
            onClose();
        }
    }

    /** Asks first, showing how many NPCs the action will affect. */
    private void confirm(String action, List<ClientDebug.NpcInfo> npcs) {
        boolean destructive = action.equals("delete") || action.equals("dead_forget");
        UiDialog.open(ui, Lang.gui("debug.confirm." + action), Lang.gui("debug.confirm." + action + ".message", npcs.size()), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("debug.confirm." + action), destructive ? UiButton.Style.DANGER : UiButton.Style.PRIMARY,
                        () -> act(action, npcs))));
    }

    private void openBulkEdit(List<ClientDebug.NpcInfo> npcs) {
        BulkEdit popup = new BulkEdit(npcs);
        int pw = 300;
        int ph = 190;
        popup.setBounds((width - pw) / 2, (height - ph) / 2, pw, ph);
        popup.build();
        ui.openPopup(popup);
    }

    /** Settings to change on a whole group; "unchanged" leaves a setting as each NPC has it. */
    private final class BulkEdit extends UiPopup {
        private final List<ClientDebug.NpcInfo> npcs;
        private String faction = "";
        private String combat = "";
        private String movement = "";
        private String visibility = "";
        private String respawn = "";

        BulkEdit(List<ClientDebug.NpcInfo> npcs) {
            this.npcs = npcs;
        }

        void build() {
            add(new UiLabel(Lang.gui("debug.bulk.title", npcs.size())).color(Theme.TEXT)).setBounds(x + 10, y + 8, width - 20, 12);
            UiForm form = new UiForm(this, "debug.bulk", x + 10, y + 26, width - 20);
            List<String> factionIds = new ArrayList<>();
            factionIds.add("");
            factionIds.addAll(ClientDebug.factions().keySet());
            form.dropdown("faction", () -> factionIds, id -> id.isEmpty() ? unchanged()
                    : Component.literal(ClientDebug.factions().get(id).name()), () -> faction, value -> faction = value).popupWidth(180);
            form.dropdown("combat", () -> List.of("", "on", "off"), this::onOff, () -> combat, value -> combat = value);
            form.dropdown("movement", () -> List.of("", "stand", "wander", "path", "follow"),
                    value -> value.isEmpty() ? unchanged() : Lang.gui("editor.behavior.movement." + value), () -> movement, value -> movement = value);
            form.dropdown("name_visibility", () -> List.of("", "always", "hover", "never"),
                    value -> value.isEmpty() ? unchanged() : Lang.gui("name_visibility." + value), () -> visibility, value -> visibility = value);
            form.dropdown("respawn", () -> List.of("", "on", "off"), this::onOff, () -> respawn, value -> respawn = value);
            int by = y + height - Theme.CONTROL_HEIGHT - 8;
            int bw = (width - 24) / 2;
            add(new UiButton(Lang.gui("common.cancel"), this::close).style(UiButton.Style.GHOST)).setBounds(x + 8, by, bw, Theme.CONTROL_HEIGHT);
            add(new UiButton(Lang.gui("debug.bulk.apply", npcs.size()), this::apply).style(UiButton.Style.PRIMARY))
                    .setBounds(x + 16 + bw, by, width - 24 - bw, Theme.CONTROL_HEIGHT);
        }

        private Component unchanged() {
            return Lang.gui("debug.bulk.unchanged");
        }

        private Component onOff(String value) {
            return value.isEmpty() ? unchanged() : Lang.gui("debug.bulk." + value);
        }

        private void apply() {
            CompoundTag changes = new CompoundTag();
            if (!faction.isEmpty()) {
                changes.putString("Faction", faction);
            }
            if (!combat.isEmpty()) {
                changes.putBoolean("Combat", combat.equals("on"));
            }
            if (!movement.isEmpty()) {
                changes.putString("Movement", movement);
            }
            if (!visibility.isEmpty()) {
                changes.putString("NameVisibility", visibility);
            }
            if (!respawn.isEmpty()) {
                changes.putBoolean("Respawn", respawn.equals("on"));
            }
            if (!changes.isEmpty()) {
                act("bulk", npcs, changes);
            }
            close();
        }
    }
}

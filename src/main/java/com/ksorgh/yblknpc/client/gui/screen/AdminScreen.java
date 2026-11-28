package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.entity.NpcAdmin;
import com.ksorgh.yblknpc.network.ModNetwork;
import com.ksorgh.yblknpc.role.RoleTypes;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.network.NpcActionPacket;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** All loaded NPCs: find, edit, visit, fetch or remove them, and copy editor tabs from one NPC to many. */
public class AdminScreen extends UiScreen {
    private final List<CompoundTag> npcs = new ArrayList<>();
    private final List<String> sections = new ArrayList<>();
    private final Set<UUID> selected = new LinkedHashSet<>();
    private final Set<String> copySections = new LinkedHashSet<>();
    @Nullable
    private UUID copySource;
    private String filter = "";
    private float scroll;
    @Nullable
    private UiScrollPanel list;

    public AdminScreen(CompoundTag tag) {
        super(Lang.gui("admin.title"), null);
        update(tag);
    }

    public void update(CompoundTag tag) {
        npcs.clear();
        ListTag list = tag.getList("Npcs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            npcs.add(list.getCompound(i));
        }
        npcs.sort((a, b) -> Double.compare(distance(a), distance(b)));
        sections.clear();
        ListTag ids = tag.getList("Sections", Tag.TAG_STRING);
        for (int i = 0; i < ids.size(); i++) {
            sections.add(ids.getString(i));
        }
        selected.removeIf(uuid -> npcs.stream().noneMatch(npc -> npc.getUUID("Uuid").equals(uuid)));
        if (minecraft != null) {
            rebuildKeepingScroll();
        }
    }

    private static double distance(CompoundTag npc) {
        double distance = npc.getDouble("Distance");
        return distance < 0 ? Double.MAX_VALUE : distance;
    }

    private void rebuildKeepingScroll() {
        scroll = list != null ? (float) list.childScrollY() : 0;
        rebuild();
    }

    private void action(CompoundTag npc, String action) {
        CompoundTag data = new CompoundTag();
        data.putUUID("Uuid", npc.getUUID("Uuid"));
        ModNetwork.sendToServer(new NpcActionPacket(npc.getInt("Id"), action, data));
    }

    @Override
    protected void build() {
        int w = Math.min(560, width - 12);
        int h = height - 12;
        int px = (width - w) / 2;
        int py = 6;
        UiPanel panel = ui.root().add(new UiPanel().title(Lang.gui("admin.title_count", npcs.size())));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;
        int actionWidth=Math.min(86,Math.max(48,w/4)),searchWidth=w-24-actionWidth*2;

        UiTextField search = new UiTextField(Lang.gui("common.search"));
        search.placeholder(Lang.gui("common.search"));
        search.setValue(filter);
        search.onCommit(value -> {
            filter = value.trim().toLowerCase(Locale.ROOT);
            rebuild();
        });
        panel.add(search).setBounds(px + 8, top, searchWidth, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("admin.refresh"), () -> NbtTransfer.sendToServer(NpcAdmin.CHANNEL_LIST, new CompoundTag())))
                .setBounds(px + 12+searchWidth, top, actionWidth, Theme.CONTROL_HEIGHT);

        int bulkHeight = Theme.CONTROL_HEIGHT * 3 + 24;
        panel.add(new UiButton(Lang.gui("exports.short"),()->NbtTransfer.sendToServer(com.ksorgh.yblknpc.data.NpcTransfer.REQUEST,new CompoundTag()))).tooltip(Lang.gui("exports.title")).setBounds(px+w-8-actionWidth,top,actionWidth,Theme.CONTROL_HEIGHT);
        int listTop = top + Theme.CONTROL_HEIGHT + 4;
        list = panel.add(new UiScrollPanel());
        list.setBounds(px + 4, listTop, w - 8, py + h - listTop - bulkHeight - 8);
        int y = listTop + 2;
        int button = Theme.CONTROL_HEIGHT;
        for (CompoundTag npc : npcs) {
            String name = npc.getString("Name");
            if (!filter.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(filter)
                    && !npc.getString("Faction").contains(filter) && !npc.getString("Role").contains(filter)) {
                continue;
            }
            UUID uuid = npc.getUUID("Uuid");
            int rx = px + 8;
            int rw = w - 24;
            boolean checked = selected.contains(uuid);
            list.add(new UiButton(Component.literal(checked ? "✔" : ""), () -> {
                if (!selected.remove(uuid)) {
                    selected.add(uuid);
                }
                rebuildKeepingScroll();
            }).style(checked ? UiButton.Style.PRIMARY : UiButton.Style.SECONDARY)).tooltip(Lang.gui("admin.select"))
                    .setBounds(rx, y, button, button);
            double distance = npc.getDouble("Distance");
            String where = npc.getInt("X") + " " + npc.getInt("Y") + " " + npc.getInt("Z") + "  "
                    + npc.getString("Dimension").replace("minecraft:", "") + (distance >= 0 ? "  " + (int) distance + "m" : "");
            int textWidth = rw - button * 5 - 20;
            list.add(new UiLabel(Component.literal(name + (copySource != null && copySource.equals(uuid) ? "  ★" : ""))).color(Theme.TEXT))
                    .setBounds(rx + button + 4, y, textWidth / 2, button);
            list.add(new UiLabel(Component.literal(where + "  · " + npc.getString("Faction") + " · "
                    + RoleTypes.byStoredName(npc.getString("Role")).displayName().getString())).color(Theme.TEXT_MUTED))
                    .setBounds(rx + button + 4 + textWidth / 2, y, textWidth / 2, button);
            int bx = rx + rw - button * 4 - 6;
            list.add(new UiButton(Component.literal("✎"), () -> action(npc, "reopen"))).tooltip(Lang.gui("admin.edit"))
                    .setBounds(bx, y, button, button);
            list.add(new UiButton(Component.literal("➜"), () -> {
                action(npc, "teleport_to");
                onClose();
            })).tooltip(Lang.gui("admin.teleport")).setBounds(bx + button + 2, y, button, button);
            list.add(new UiButton(Component.literal("⇦"), () -> {
                action(npc, "summon");
                NbtTransfer.sendToServer(NpcAdmin.CHANNEL_LIST, new CompoundTag());
            })).tooltip(Lang.gui("admin.summon")).setEnabled(distance >= 0).setBounds(bx + (button + 2) * 2, y, button, button);
            list.add(new UiButton(Component.literal("★"), () -> {
                copySource = uuid;
                rebuildKeepingScroll();
            }).style(copySource != null && copySource.equals(uuid) ? UiButton.Style.PRIMARY : UiButton.Style.SECONDARY))
                    .tooltip(Lang.gui("admin.source")).setBounds(bx + (button + 2) * 3, y, button, button);
            y += button + 3;
        }
        list.scrollTo(scroll, false);

        int by = py + h - bulkHeight - 2;
        panel.add(new UiLabel(Lang.gui("admin.selected", selected.size()))).setBounds(px + 10, by, 200, 10);
        int third = (w - 28) / 3;
        panel.add(new UiButton(Lang.gui("admin.select_shown"), () -> {
            for (CompoundTag npc : npcs) {
                if (filter.isEmpty() || npc.getString("Name").toLowerCase(Locale.ROOT).contains(filter)) {
                    selected.add(npc.getUUID("Uuid"));
                }
            }
            rebuildKeepingScroll();
        })).setBounds(px + 8, by + 12, third, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("admin.clear_selection"), () -> {
            selected.clear();
            rebuildKeepingScroll();
        }).style(UiButton.Style.GHOST)).setBounds(px + 12 + third, by + 12, third, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("admin.remove_selected"), () -> UiDialog.open(ui, Lang.gui("admin.remove_selected"),
                Lang.gui("admin.remove_confirm", selected.size()), List.of(
                        new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                        }),
                        new UiDialog.Choice(Lang.gui("admin.remove_selected"), UiButton.Style.DANGER, () -> send(NpcAdmin.CHANNEL_REMOVE, null))
                ))).style(UiButton.Style.DANGER)).setEnabled(!selected.isEmpty())
                .setBounds(px + 16 + third * 2, by + 12, w - 24 - third * 2, Theme.CONTROL_HEIGHT);

        int cy = by + 16 + Theme.CONTROL_HEIGHT;
        UiDropdown<String> sectionChoice = new UiDropdown<>(() -> sections, id -> Component.literal(
                (copySections.contains(id) ? "✔ " : "    ") + sectionName(id).getString()), () -> null, id -> {
            if (!copySections.remove(id)) {
                copySections.add(id);
            }
            rebuildKeepingScroll();
        });
        sectionChoice.emptyLabel(copySections.isEmpty() ? Lang.gui("admin.copy_tabs")
                : Component.literal(String.join(", ", copySections.stream().map(id -> sectionName(id).getString()).toList())));
        panel.add(sectionChoice).tooltip(Lang.gui("admin.copy_tabs.tooltip")).setBounds(px + 8, cy, w - 24 - third, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("admin.copy"), () -> send(NpcAdmin.CHANNEL_COPY, copySource)).style(UiButton.Style.PRIMARY))
                .setEnabled(copySource != null && !copySections.isEmpty() && !selected.isEmpty()).tooltip(Lang.gui("admin.copy.tooltip"))
                .setBounds(px + w - 12 - third, cy, third, Theme.CONTROL_HEIGHT);
    }

    private static Component sectionName(String id) {
        return switch (id) {
            case "extras" -> Lang.gui("admin.section.extras");
            case "abilities" -> Lang.gui("admin.section.abilities");
            default -> NpcSections.label(id);
        };
    }

    private void send(String channel, @Nullable UUID source) {
        CompoundTag tag = new CompoundTag();
        ListTag targets = new ListTag();
        selected.forEach(uuid -> targets.add(NbtUtils.createUUID(uuid)));
        tag.put("Targets", targets);
        if (source != null) {
            tag.putUUID("Source", source);
            ListTag ids = new ListTag();
            copySections.forEach(id -> ids.add(StringTag.valueOf(id)));
            tag.put("Sections", ids);
        }
        NbtTransfer.sendToServer(channel, tag);
        if (channel.equals(NpcAdmin.CHANNEL_REMOVE)) {
            selected.clear();
        }
    }
}

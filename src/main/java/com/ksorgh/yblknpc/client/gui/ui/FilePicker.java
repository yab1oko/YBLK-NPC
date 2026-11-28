package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.files.ClientFiles;
import com.ksorgh.yblknpc.client.files.ClientImages;
import com.ksorgh.yblknpc.client.files.ClientSounds;
import com.ksorgh.yblknpc.client.skin.ClientFolders;
import com.ksorgh.yblknpc.client.skin.FileImport;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.util.Lang;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Chooses a texture, image or sound: the user's own files (with import, folder and refresh, image preview and
 * playback) in one tab, built-in game resources in the other. Picking a local file also uploads it to the server
 * so other players get it.
 */
public class FilePicker extends UiPopup {
    /** What was chosen: a user file name, or a built-in resource / sound id. */
    public record Pick(boolean file, String value) {
        /** The value as stored for sounds and images: {@code file:<name>} or the resource id. */
        public String id() {
            return file ? FileKind.FILE_PREFIX + value : value;
        }
    }

    private static final int W = 380;
    private static final int H = 250;

    private final FileKind kind;
    private final String subfolder;
    private final Consumer<Pick> onPick;
    private boolean builtIn;
    @Nullable
    private String selected;
    @Nullable
    private SoundInstance playing;
    private String filter = "";

    private FilePicker(FileKind kind, String subfolder, @Nullable String current, boolean builtInFirst, Consumer<Pick> onPick) {
        this.kind = kind;
        this.subfolder = subfolder;
        this.onPick = onPick;
        builtIn = builtInFirst;
        if (current != null && !current.isEmpty()) {
            builtIn = !FileKind.isFileId(current);
            selected = builtIn ? current : FileKind.fileName(current);
        }
        onClosed(() -> ClientSounds.stop(playing));
    }

    /**
     * Opens the picker. {@code current} is the stored value as a {@link Pick#id()} ({@code file:<name>} or a resource id);
     * {@code subfolder} limits local files to a folder of the kind (e.g. one entity's textures).
     */
    public static void open(UiHost host, FileKind kind, String subfolder, @Nullable String current, Consumer<Pick> onPick) {
        open(host, kind, subfolder, current, false, onPick);
    }

    /** As {@link #open(UiHost, FileKind, String, String, Consumer)}; with nothing chosen yet it starts on the built-in tab. */
    public static void open(UiHost host, FileKind kind, String subfolder, @Nullable String current, boolean builtInFirst,
                            Consumer<Pick> onPick) {
        FilePicker picker = new FilePicker(kind, subfolder, current, builtInFirst, onPick);
        picker.setBounds((host.screenWidth() - W) / 2, Math.max(4, (host.screenHeight() - H) / 2), W, H);
        picker.build();
        host.openPopup(picker);
    }

    private void build() {
        clear();
        int px = x + 8;
        int py = y + 8;
        int tab = (W - 24) / 2;
        add(new UiButton(Lang.gui("files.mine"), () -> switchTab(false)).style(UiButton.Style.SECONDARY).selected(() -> !builtIn))
                .setBounds(px, py, tab, Theme.CONTROL_HEIGHT);
        add(new UiButton(Lang.gui("files.builtin"), () -> switchTab(true)).style(UiButton.Style.SECONDARY).selected(() -> builtIn))
                .setBounds(px + tab + 8, py, tab, Theme.CONTROL_HEIGHT);

        int listTop = py + Theme.CONTROL_HEIGHT + 6;
        int listWidth = 200;
        int bottom = y + H - Theme.CONTROL_HEIGHT - 12;
        UiSearchList<String> list = new UiSearchList<>(value -> Component.literal(label(value)));
        list.search().setValue(filter);
        list.search().onChange(value -> {
            filter = value;
            list.list().setFilter(value);
        });
        list.list().selected(() -> selected).onSelect(value -> {
            selected = value;
            build();
        }).onActivate(value -> {
            selected = value;
            choose();
        }).emptyText(Lang.gui(builtIn ? "files.none_builtin" : "files.none_local"));
        list.list().setItems(builtIn ? builtInEntries() : ClientFiles.list(kind, subfolder));
        list.list().setFilter(filter);
        add(list).setBounds(px, listTop, listWidth, bottom - listTop);

        int rx = px + listWidth + 8;
        int rw = W - listWidth - 24;
        add(new Preview()).setBounds(rx, listTop, rw, rw);
        int ry = listTop + rw + 4;
        add(new UiLabel(() -> Component.literal(selected != null ? selected : "")).color(Theme.TEXT_DIM).wrap())
                .setBounds(rx, ry, rw, 20);
        if (kind == FileKind.SOUNDS) {
            int half = (rw - 4) / 2;
            add(new UiButton(Lang.gui("files.play"), this::play).style(UiButton.Style.PRIMARY)).setEnabled(selected != null)
                    .setBounds(rx, ry + 22, half, Theme.CONTROL_HEIGHT);
            add(new UiButton(Lang.gui("files.stop"), () -> ClientSounds.stop(playing)))
                    .setBounds(rx + half + 4, ry + 22, rw - half - 4, Theme.CONTROL_HEIGHT);
        }

        int by = y + H - Theme.CONTROL_HEIGHT - 8;
        int bw = (W - 16 - 16) / 5;
        if (!builtIn) {
            add(new UiButton(Lang.gui("files.import"), this::importFile)).tooltip(Lang.gui("files.import"), Lang.gui("files.import.tooltip"))
                    .setBounds(px, by, bw, Theme.CONTROL_HEIGHT);
            add(new UiButton(Lang.gui("files.folder"), () -> ClientFolders.open(subfolder.isEmpty() ? ClientFolders.folder(kind)
                    : ClientFolders.folder(kind).resolve(subfolder)))).tooltip(Lang.gui("files.folder"), Lang.gui("files.folder.tooltip"))
                    .setBounds(px + bw + 4, by, bw, Theme.CONTROL_HEIGHT);
            add(new UiButton(Lang.gui("files.refresh"), () -> {
                ClientImages.reload();
                build();
            })).setBounds(px + (bw + 4) * 2, by, bw, Theme.CONTROL_HEIGHT);
        }
        add(new UiButton(Lang.gui("common.cancel"), this::close).style(UiButton.Style.GHOST))
                .setBounds(px + (bw + 4) * 3, by, bw, Theme.CONTROL_HEIGHT);
        add(new UiButton(Lang.gui("files.select"), this::choose).style(UiButton.Style.PRIMARY)).setEnabled(selected != null)
                .setBounds(x + W - 8 - bw, by, bw, Theme.CONTROL_HEIGHT);
    }

    private void switchTab(boolean toBuiltIn) {
        if (builtIn != toBuiltIn) {
            builtIn = toBuiltIn;
            selected = null;
            filter = "";
            build();
        }
    }

    private List<String> builtInEntries() {
        List<String> ids = new ArrayList<>();
        if (kind == FileKind.SOUNDS) {
            BuiltInRegistries.SOUND_EVENT.keySet().forEach(key -> ids.add(key.toString()));
        } else {
            Minecraft.getInstance().getResourceManager().listResources(builtInRoot(), path -> path.getPath().endsWith(".png"))
                    .keySet().forEach(location -> ids.add(location.toString()));
        }
        ids.sort(String.CASE_INSENSITIVE_ORDER);
        return ids;
    }

    /** Built-in entries without the namespace and folder they all share. */
    private String label(String value) {
        if (!builtIn || kind == FileKind.SOUNDS) {
            return value;
        }
        String root = builtInRoot() + "/";
        String path = value.startsWith("minecraft:") ? value.substring("minecraft:".length()) : value;
        int colon = path.indexOf(':');
        String bare = colon >= 0 ? path.substring(colon + 1) : path;
        if (bare.startsWith(root)) {
            bare = bare.substring(root.length());
            return colon >= 0 ? path.substring(0, colon + 1) + bare : bare;
        }
        return path;
    }

    private String builtInRoot() {
        return switch (kind) {
            case SKINS -> "textures/entity/player";
            case TEXTURES -> "textures/entity";
            default -> "textures";
        };
    }

    private String selectedId() {
        return builtIn ? selected : FileKind.FILE_PREFIX + selected;
    }

    private void play() {
        if (selected != null) {
            ClientSounds.stop(playing);
            playing = ClientSounds.playUi(selectedId(), 1.0F);
        }
    }

    private void importFile() {
        String pattern = "*" + kind.extension();
        FileImport.pickFile(Lang.gui("files.import").getString(), pattern, kind.extension().substring(1).toUpperCase(), path -> {
            try {
                selected = ClientFiles.importFile(kind, path, subfolder);
                ClientImages.reload();
                build();
            } catch (IOException e) {
                UiHost host = host();
                if (host != null) {
                    host.toast(Lang.gui("files.import_failed", e.getMessage()), Theme.DANGER);
                }
            }
        });
    }

    private void choose() {
        if (selected == null) {
            return;
        }
        if (!builtIn) {
            ClientFiles.upload(kind, selected);
        }
        onPick.accept(new Pick(!builtIn, !builtIn && !subfolder.isEmpty() && selected.startsWith(subfolder + "/")
                ? selected.substring(subfolder.length() + 1) : selected));
        close();
    }

    /** The selected image scaled into the box, or a sound note. */
    private final class Preview extends UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Theme.drawField(g, x, y, width, height, 0.0F, 0.0F, false);
            if (selected == null) {
                return;
            }
            if (kind == FileKind.SOUNDS) {
                UiRender.textCentered(g, font(), Component.literal("♪"), x + width / 2.0F, y + height / 2.0F - 4, Theme.FIELD_TEXT_DIM);
                return;
            }
            ClientImages.Image image = ClientImages.get(kind == FileKind.SKINS ? FileKind.SKINS : kind, selectedId());
            if (image == null) {
                UiRender.textCentered(g, font(), Lang.gui("files.no_preview"), x + width / 2.0F, y + height / 2.0F - 4, Theme.FIELD_TEXT_MUTED);
                return;
            }
            float scale = Math.min((width - 8) / (float) image.width(), (height - 8) / (float) image.height());
            int w = Math.max(1, (int) (image.width() * scale));
            int h = Math.max(1, (int) (image.height() * scale));
            g.blit(image.texture(), x + (width - w) / 2, y + (height - h) / 2, w, h, 0.0F, 0.0F, 1, 1, 1, 1);
        }
    }
}

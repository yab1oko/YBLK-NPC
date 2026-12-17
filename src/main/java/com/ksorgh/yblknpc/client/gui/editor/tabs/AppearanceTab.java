package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiFileField;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.client.gui.ui.UiSlider;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.client.render.DisguiseTypes;
import com.ksorgh.yblknpc.client.skin.ClientFolders;
import com.ksorgh.yblknpc.client.skin.NpcSkins;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.util.Lang;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class AppearanceTab extends EditorTab {
    public AppearanceTab() {
        super(NpcSections.APPEARANCE, new ItemStack(Items.PLAYER_HEAD));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        AppearanceData data = editor.session().get(NpcSections.APPEARANCE);
        UiForm form = form(editor, content, x, y, width);
        Runnable changedShape = () -> {
            editor.markDirty(NpcSections.APPEARANCE);
            editor.rebuildTab();
        };

        form.section("model");
        form.choice("model", AppearanceData.Model.class, () -> data.model, model -> {
                    data.model = model;
                    ModelSettingsEditor.selected(editor, data);
                    changedShape.run();
                });
        if (data.model == AppearanceData.Model.ENTITY) {
            UiDropdown<EntityType<?>> type = new UiDropdown<>(DisguiseTypes::all, EntityType::getDescription,
                    () -> entityType(data), value -> {
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(value);
                if (id != null) {
                    data.entityType = id.toString();
                    data.texture = "";
                    data.textureSource = AppearanceData.TextureSource.DEFAULT;
                    ModelSettingsEditor.selected(editor, data);
                    changedShape.run();
                }
            });
            type.icon(DisguiseTypes::icon).secondary(value -> Component.literal(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(value))))
                    .popupWidth(Math.max(200, width * 2 / 3));
            form.row("entity_type", type);
            UiTextField nbt = new UiTextField(form.label("entity_nbt"));
            nbt.maxLength(2048).placeholder(Component.literal("{Variant:1}"));
            nbt.setValue(data.entityNbt);
            nbt.onCommit(value -> {
                data.entityNbt = value.trim();
                editor.markDirty(NpcSections.APPEARANCE);
            });
            form.row("entity_nbt", nbt);
            buildTexture(editor, content, form, data, changedShape);
        } else if (data.model == AppearanceData.Model.IMPORTED) {
            ModelSettingsEditor.imported(editor, form, data);
        } else {
            form.full(new UiButton(Lang.gui("routine.title"), () ->
                    net.minecraft.client.Minecraft.getInstance().setScreen(
                            new com.ksorgh.yblknpc.client.gui.screen.RoutineScreen(editor, data))),
                    Theme.CONTROL_HEIGHT).tooltip(Lang.gui("routine.title"), Lang.gui("routine.hint"));
            buildSkin(editor, content, form, data, changedShape);
        }
        if (data.model == AppearanceData.Model.ENTITY || data.model == AppearanceData.Model.IMPORTED) {
            ModelSettingsEditor.controls(editor, content, form, data);
        }

        form.section("size");
        // Any value within the server's limits can be typed; the slider is for quick changes.
        CompoundTag context = editor.session().context();
        double minScale = context.contains("MinScale") ? context.getDouble("MinScale") : 0.1;
        double maxScale = context.contains("MaxScale") ? context.getDouble("MaxScale") : 10.0;
        form.number("scale", minScale, maxScale, 0.01, () -> data.scale, value -> data.scale = (float) value);
        form.full(new UiSlider(minScale, maxScale, 0.01, () -> data.scale, value -> {
            data.scale = (float) value;
            editor.markDirty(NpcSections.APPEARANCE);
        }, value -> Component.literal(UiNumberField.format(value) + "×")), Theme.CONTROL_HEIGHT)
                .tooltip(form.label("scale"), form.tooltip("scale"));
        form.hint(Lang.gui("editor.appearance.scale.hint", UiNumberField.format(minScale), UiNumberField.format(maxScale)));

        if (data.model == AppearanceData.Model.STEVE || data.model == AppearanceData.Model.ALEX) {
            buildPose(editor, content, form, data, changedShape);
        }

        form.section("effects");
        form.toggle("glowing", () -> data.glowing, value -> data.glowing = value);
        form.color("glow_color", () -> data.glowColor, value -> data.glowColor = value);
        form.toggle("custom_name_color", () -> data.customNameColor, value -> data.customNameColor = value);
        form.color("name_color", () -> data.nameColor, value -> data.nameColor = value);
        form.toggle("faction_name_color", () -> data.factionNameColor, value -> data.factionNameColor = value);
        form.toggle("faction_tag", () -> data.factionTag, value -> data.factionTag = value);
    }

    private void buildSkin(NpcEditorScreen editor, UiContainer content, UiForm form, AppearanceData data, Runnable changedShape) {
        form.section("skin");
        form.choice("skin_source", AppearanceData.SkinSource.class, () -> data.skinSource, value -> {
            data.skinSource = value;
            data.skin = "";
            changedShape.run();
        });
        switch (data.skinSource) {
            case FILE, RESOURCE -> form.row("skin_file", new UiFileField(FileKind.SKINS, "", () -> pickId(data.skinSource
                    == AppearanceData.SkinSource.RESOURCE, "", data.skin), value -> {
                data.skinSource = FileKind.isFileId(value) || value.isEmpty() ? AppearanceData.SkinSource.FILE : AppearanceData.SkinSource.RESOURCE;
                data.skin = FileKind.isFileId(value) ? FileKind.fileName(value) : value;
                NpcSkins.invalidateFile(data.skin);
                changedShape.run();
            }).builtInFirst(() -> data.skinSource == AppearanceData.SkinSource.RESOURCE));
            case PLAYER -> form.row("skin_player", committedField(form, "skin_player", data.skin, 16, "Notch", value -> {
                data.skin = value.trim();
                changedShape.run();
            }));
            case URL -> form.row("skin_url", committedField(form, "skin_url", data.skin, 512, "https://…", value -> {
                data.skin = value.trim();
                changedShape.run();
            }));
            default -> {
            }
        }
        if (data.skinSource != AppearanceData.SkinSource.DEFAULT) {
            statusRow(content, form, () -> NpcSkins.skinStatus(data));
            form.hint(form.label("skin.hint"));
        }
    }

    private void buildTexture(NpcEditorScreen editor, UiContainer content, UiForm form, AppearanceData data, Runnable changedShape) {
        form.section("texture");
        form.choice("texture_source", AppearanceData.TextureSource.class, () -> data.textureSource, value -> {
            data.textureSource = value;
            changedShape.run();
        });
        if (data.textureSource != AppearanceData.TextureSource.DEFAULT) {
            Path folder = NpcSkins.textureFolder(data.entityType);
            String subfolder = NpcSkins.textureSubfolder(data.entityType);
            form.row("texture_file", new UiFileField(FileKind.TEXTURES, subfolder, () -> pickId(data.textureSource
                    == AppearanceData.TextureSource.RESOURCE, subfolder, data.texture), value -> {
                data.textureSource = FileKind.isFileId(value) || value.isEmpty() ? AppearanceData.TextureSource.FILE
                        : AppearanceData.TextureSource.RESOURCE;
                data.texture = FileKind.isFileId(value) ? FileKind.fileName(value) : value;
                NpcSkins.invalidateTexture(data.entityType, data.texture);
                changedShape.run();
            }).builtInFirst(() -> data.textureSource == AppearanceData.TextureSource.RESOURCE));
            statusRow(content, form, () -> NpcSkins.textureStatus(data));
            Path relative = ClientFolders.textures().getParent().relativize(folder);
            form.hint(form.label("texture.hint").copy().append(Component.literal(" " + relative.toString().replace('\\', '/'))));
        }
    }

    /** The stored skin or texture as a file picker value. */
    private static String pickId(boolean resource, String subfolder, String value) {
        if (value.isEmpty()) {
            return "";
        }
        return resource ? value : FileKind.FILE_PREFIX + (subfolder.isEmpty() ? value : subfolder + "/" + value);
    }

    private static UiTextField committedField(UiForm form, String key, String value, int maxLength, String hint,
                                              java.util.function.Consumer<String> onCommit) {
        UiTextField field = new UiTextField(form.label(key));
        field.maxLength(maxLength).placeholder(Component.literal(hint));
        field.setValue(value);
        // Committed on Enter or focus loss only, so lookups do not run for every typed character.
        field.onCommit(text -> {
            if (!text.trim().equals(value)) {
                onCommit.accept(text);
            }
        });
        return field;
    }

    private static void statusRow(UiContainer content, UiForm form, java.util.function.Supplier<NpcSkins.Status> status) {
        UiLabel label = new UiLabel(() -> statusText(form, status.get()));
        form.row("status", label, 14);
    }

    private static Component statusText(UiForm form, NpcSkins.Status status) {
        MutableComponent text = Lang.gui("editor.appearance.state." + status.state().name().toLowerCase(Locale.ROOT));
        int color = switch (status.state()) {
            case READY -> Theme.SUCCESS;
            case LOADING -> Theme.TEXT_DIM;
            case MISSING, DISABLED -> Theme.WARNING;
            case FAILED -> Theme.DANGER;
            case NONE -> Theme.TEXT_MUTED;
        };
        if (status.state() == NpcSkins.State.FAILED && !status.detail().isEmpty()) {
            text.append(": " + status.detail());
        }
        return text.withStyle(style -> style.withColor(color & 0xFFFFFF));
    }

    private static EntityType<?> entityType(AppearanceData data) {
        EntityType<?> type = data.disguiseType();
        return type != null ? type : EntityType.ZOMBIE;
    }

    private static void importSkin(NpcEditorScreen editor, AppearanceData data, Path path) {
        try {
            String name = NpcSkins.importFile(path, ClientFolders.skins());
            NpcSkins.invalidateFile(name);
            data.skinSource = AppearanceData.SkinSource.FILE;
            data.skin = name;
            editor.markDirty(NpcSections.APPEARANCE);
            editor.ui().toast(Lang.gui("editor.appearance.imported", name), Theme.SUCCESS);
        } catch (IOException e) {
            editor.ui().toast(Lang.gui("editor.appearance.import_failed", e.getMessage()), Theme.DANGER);
        }
        editor.rebuildTab();
    }

    private static void buildPose(NpcEditorScreen editor, UiContainer content, UiForm form, AppearanceData data, Runnable changedShape) {
        form.section("pose");
        form.choice("pose", AppearanceData.Pose.class, () -> data.pose, value -> data.pose = value);
        if (data.routine.idleEnabled()) form.hint(Lang.gui("routine.override"));
        else form.choice("idle", AppearanceData.IdleAnimation.class, () -> data.idle, value -> data.idle = value);
        form.toggle("custom_pose", () -> data.customPose, value -> {
            data.customPose = value;
            changedShape.run();
        });
        if (data.customPose) {
            String[] axes = {"X", "Y", "Z"};
            for (AppearanceData.Part part : AppearanceData.Part.values()) {
                float[] rotation = data.rotations[part.ordinal()];
                Component partName = form.label("part." + part.name().toLowerCase(Locale.ROOT));
                for (int axis = 0; axis < 3; axis++) {
                    int index = axis;
                    UiSlider slider = new UiSlider(-180, 180, 1, () -> rotation[index], value -> {
                        rotation[index] = (float) value;
                        editor.markDirty(NpcSections.APPEARANCE);
                    }, value -> Component.literal((int) value + "°"));
                    form.row(Component.empty().append(partName).append(" " + axes[axis]), form.tooltip("custom_pose"), slider, Theme.ROW_HEIGHT);
                }
            }
            form.full(new UiButton(form.label("custom_pose.reset"), () -> {
                for (float[] rotation : data.rotations) {
                    Arrays.fill(rotation, 0.0F);
                }
                changedShape.run();
            }).style(UiButton.Style.GHOST), Theme.CONTROL_HEIGHT);
        }
        form.hint(form.label("pose.hint"));
    }

    private static void importTexture(NpcEditorScreen editor, AppearanceData data, Path path) {
        try {
            String name = NpcSkins.importFile(path, NpcSkins.textureFolder(data.entityType));
            NpcSkins.invalidateTexture(data.entityType, name);
            data.textureSource = AppearanceData.TextureSource.FILE;
            data.texture = name;
            editor.markDirty(NpcSections.APPEARANCE);
            editor.ui().toast(Lang.gui("editor.appearance.imported", name), Theme.SUCCESS);
        } catch (IOException e) {
            editor.ui().toast(Lang.gui("editor.appearance.import_failed", e.getMessage()), Theme.DANGER);
        }
        editor.rebuildTab();
    }

    @Override
    public boolean onFilesDropped(NpcEditorScreen editor, List<Path> files) {
        AppearanceData data = editor.session().get(NpcSections.APPEARANCE);
        for (Path file : files) {
            if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
                if (data.model == AppearanceData.Model.ENTITY) {
                    importTexture(editor, data, file);
                } else {
                    importSkin(editor, data, file);
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public void onSave(NpcEditorScreen editor) {
        AppearanceData data = editor.session().get(NpcSections.APPEARANCE);
        if (data.model == AppearanceData.Model.ENTITY && data.textureSource == AppearanceData.TextureSource.FILE && !data.texture.isEmpty()) {
            NpcSkins.uploadTexture(data.entityType, data.texture);
        }
        if (data.model != AppearanceData.Model.ENTITY && data.skinSource == AppearanceData.SkinSource.FILE && !data.skin.isEmpty()) {
            NpcSkins.upload(data.skin);
        }
    }
}

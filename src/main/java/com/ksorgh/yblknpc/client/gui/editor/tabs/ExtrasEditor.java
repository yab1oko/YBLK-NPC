package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiFileField;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.data.ExtrasData;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The Behavior tab's part for {@link ExtrasData}: random lines, sounds, particles and the mount. */
final class ExtrasEditor {
    private ExtrasEditor() {
    }

    static void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        ExtrasData data = editor.session().get(NpcSections.EXTRAS);
        Runnable dirty = () -> editor.markDirty(NpcSections.EXTRAS);
        UiForm form = new UiForm(content, "editor.behavior", x, y, width).onChange(dirty);

        form.section("talk");
        form.hint(form.label("talk.hint"));
        for (int i = 0; i < data.chatLines.size(); i++) {
            int index = i;
            int rowY = form.y();
            UiTextField line = new UiTextField(form.label("talk.line"));
            line.maxLength(256);
            line.setValue(data.chatLines.get(i));
            line.onChange(value -> {
                data.chatLines.set(index, value);
                dirty.run();
            });
            content.add(line).setBounds(x, rowY, width - Theme.CONTROL_HEIGHT - 4, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(Component.literal("✕"), () -> {
                data.chatLines.remove(index);
                dirty.run();
                editor.rebuildTab();
            }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove"))
                    .setBounds(x + width - Theme.CONTROL_HEIGHT, rowY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 3);
        }
        if (data.chatLines.size() < ExtrasData.MAX_LINES) {
            form.full(new UiButton(form.label("talk.add"), () -> {
                data.chatLines.add("");
                dirty.run();
                editor.rebuildTab();
            }), Theme.CONTROL_HEIGHT);
        }
        form.integer("talk.interval", 2, 3600, () -> data.chatInterval, value -> data.chatInterval = value);
        form.slider("talk.range", 2, 32, 1, () -> data.chatRange, value -> data.chatRange = (float) value,
                value -> Component.literal(UiNumberField.format(value)));

        form.section("sounds");
        sound(form, dirty, "sounds.idle", () -> data.idleSound, value -> data.idleSound = value);
        sound(form, dirty, "sounds.hurt", () -> data.hurtSound, value -> data.hurtSound = value);
        sound(form, dirty, "sounds.death", () -> data.deathSound, value -> data.deathSound = value);
        sound(form, dirty, "sounds.aggro", () -> data.aggroSound, value -> data.aggroSound = value);
        form.hint(Lang.gui("files.sound.hint"));

        form.section("particles");
        List<String> particles = new ArrayList<>();
        particles.add("");
        BuiltInRegistries.PARTICLE_TYPE.entrySet().stream()
                .filter(entry -> entry.getValue() instanceof SimpleParticleType)
                .map(entry -> entry.getKey().location().toString()).sorted().forEach(particles::add);
        form.dropdown("particles.type", () -> particles, id -> id.isEmpty() ? Lang.gui("common.none") : Component.literal(id),
                () -> data.particle, value -> data.particle = value).popupWidth(Math.max(200, width / 2));
        form.integer("particles.rate", 1, 20, () -> data.particleRate, value -> data.particleRate = value);

        form.section("mount");
        form.toggle("mount.enabled", () -> data.mounted, value -> data.mounted = value);
        List<String> mounts = BuiltInRegistries.ENTITY_TYPE.entrySet().stream()
                .filter(entry -> entry.getValue().getCategory() != MobCategory.MISC && entry.getValue() != ModEntities.NPC.get())
                .map(Map.Entry::getKey).map(key -> key.location().toString())
                .sorted(Comparator.comparing((String id) -> !id.contains("horse") && !id.contains("donkey") && !id.contains("mule")
                        && !id.contains("camel") && !id.contains("pig") && !id.contains("strider") && !id.contains("llama"))
                        .thenComparing(Comparator.naturalOrder()))
                .toList();
        form.dropdown("mount.type", () -> mounts, ExtrasEditor::entityName, () -> data.mountType, value -> data.mountType = value)
                .popupWidth(Math.max(220, width / 2));
        form.toggle("mount.loot", () -> data.mountLoot, value -> data.mountLoot = value);
        form.hint(form.label("mount.hint"));
    }

    private static void sound(UiForm form, Runnable dirty, String key, Supplier<String> getter, Consumer<String> setter) {
        form.row(key, new UiFileField(FileKind.SOUNDS, "", getter, value -> {
            setter.accept(value);
            dirty.run();
        }));
    }

    private static Component entityName(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        EntityType<?> type = key != null ? BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElse(null) : null;
        return type != null ? Component.empty().append(type.getDescription()).append(Component.literal("  " + id)) : Component.literal(id);
    }
}

package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.files.ClientSounds;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiFileField;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.util.Lang;

/**
 * The voice-over of a dialog line in the editors: the sound file (from the player's sounds folder, the server's or
 * the game's own sounds, through the usual file picker), a button to listen to it at the line's volume, and the
 * volume itself.
 */
final class VoiceRow {
    @Nullable
    private static SoundInstance preview;

    private VoiceRow() {
    }

    static void add(UiForm form, DialogTree.Node node, Runnable dirty) {
        UiRow row = new UiRow().fixedLast(Theme.CONTROL_HEIGHT + 8);
        row.add(new UiFileField(FileKind.SOUNDS, "", () -> node.voice, value -> {
            node.voice = value;
            stop();
            dirty.run();
        }).emptyLabel(Lang.gui("files.none")));
        row.add(new UiButton(() -> Component.literal(isPlaying() ? "■" : "▶"), () -> {
            if (isPlaying()) {
                stop();
            } else if (!node.voice.isEmpty()) {
                preview = ClientSounds.playUi(node.voice, SoundSource.VOICE, node.voiceVolume);
            }
        }).style(UiButton.Style.GHOST)).tooltip(Lang.gui("dialog_editor.voice.play"), Lang.gui("dialog_editor.voice.play.tooltip"));
        form.row(form.label("voice"), form.tooltip("voice"), row, Theme.ROW_HEIGHT);
        form.slider("voice_volume", 0.0, 2.0, 0.05, () -> node.voiceVolume, value -> node.voiceVolume = (float) value,
                value -> Component.literal(Math.round(value * 100) + "%"));
    }

    private static boolean isPlaying() {
        return preview != null && Minecraft.getInstance().getSoundManager().isActive(preview);
    }

    /** Stops a voice that is being listened to (also when the editor closes). */
    static void stop() {
        ClientSounds.stop(preview);
        preview = null;
    }
}

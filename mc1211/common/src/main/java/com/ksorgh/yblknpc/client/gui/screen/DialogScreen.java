package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import com.ksorgh.yblknpc.client.files.ClientSounds;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.dialog.DialogService;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.dialog.DialogStyle;
import com.ksorgh.yblknpc.dialog.DialogTree;
import java.util.ArrayList;
import java.util.List;

/**
 * A conversation with an NPC: the line appears letter by letter, responses are clicked or picked with 1-9. Above the
 * text the NPC model (fixed, without name tag), an image or nothing is shown; a line's voice-over plays while it is
 * on screen and stops when the player moves on.
 */
public class DialogScreen extends UiScreen {
    private final DialogStyle style = new DialogStyle();

    private CompoundTag page;
    private String text;
    private long shownAt;
    private boolean closedByServer;
    @Nullable
    private SoundInstance voice;

    public DialogScreen(CompoundTag page) {
        super(Lang.gui("dialog.title"), null);
        setPage(page);
    }

    /** Shows the next page of the same conversation without reopening the screen. */
    public void showPage(CompoundTag next) {
        setPage(next);
        rebuild();
    }

    private void setPage(CompoundTag next) {
        this.page = next;
        style.load(next.getCompound("Style"));
        this.text = text(next, "Text");
        this.shownAt = Util.getMillis();
        stopVoice();
        float volume = next.contains("VoiceVolume") ? next.getFloat("VoiceVolume") : 1.0F;
        voice = volume > 0.0F ? ClientSounds.playUi(next.getString("Voice"), SoundSource.VOICE, volume) : null;
    }

    /** A text of the page; translation keys are looked up in the player's own language. */
    private static String text(CompoundTag tag, String key) {
        return tag.contains(key + "Key", Tag.TAG_STRING) ? I18n.get(tag.getString(key + "Key")) : tag.getString(key);
    }

    private void stopVoice() {
        ClientSounds.stop(voice);
        voice = null;
    }

    /** Skipping the line (shows all of its text at once) also cuts its voice-over. */
    private void skip() {
        shownAt = 0L;
        stopVoice();
    }

    public void closeFromServer() {
        closedByServer = true;
        onClose();
    }

    private int revealed() {
        if (shownAt == 0 || style.speed == 0) return text.length();
        long elapsed = Math.max(0, Util.getMillis() - shownAt);
        int n = (int)Math.min(text.length(), elapsed * style.speed / 1000L);
        return n > 0 && n < text.length() && Character.isHighSurrogate(text.charAt(n-1)) ? n-1 : n;
    }

    private boolean fullyShown() {
        return revealed() >= text.length();
    }

    @Override
    protected void build() {
        var entity = minecraft == null || minecraft.level == null ? null : minecraft.level.getEntity(page.getInt("Entity"));
        var display = NbtUtil.getEnum(page, "Display", DialogTree.Display.MODEL);
        List<DialogView.Answer> answers = new ArrayList<>();
        for (var entry : page.getList("Options", Tag.TAG_COMPOUND)) {
            CompoundTag option = (CompoundTag)entry;
            answers.add(new DialogView.Answer(option.getInt("Index"), text(option, "Text"), option.getBoolean("Locked")));
        }
        var content = new DialogView.Page(text(page, "Speaker"),text,display,page.getString("Image"),
                entity instanceof LivingEntity living ? living : null,answers);
        ui.root().add(new DialogView(style,content,width,height,this::revealed,this::choose));
    }

    private void choose(int index) {
        if (!fullyShown()) {
            skip();
            return;
        }
        stopVoice();
        if (index < 0) {
            onClose();
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("Option", index);
        NbtTransfer.sendToServer(DialogService.CHANNEL_CHOOSE, tag);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            ListTag options = page.getList("Options", Tag.TAG_COMPOUND);
            int number = keyCode - GLFW.GLFW_KEY_1;
            if (options.isEmpty() && number == 0) {
                choose(-1);
                return true;
            }
            if (number < options.size() && !options.getCompound(number).getBoolean("Locked")) {
                choose(options.getCompound(number).getInt("Index"));
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE && !fullyShown()) {
            skip();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        super.removed();
        stopVoice();
        if (!closedByServer) {
            NbtTransfer.sendToServer(DialogService.CHANNEL_CLOSE, new CompoundTag());
        }
    }

    @Override
    protected void renderDim(GuiGraphics g) {
        DialogView.dim(g,width,height,style,ui.openProgress());
    }
}

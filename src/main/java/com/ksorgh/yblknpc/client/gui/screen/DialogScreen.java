package com.ksorgh.yblknpc.client.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import com.ksorgh.yblknpc.client.files.ClientImages;
import com.ksorgh.yblknpc.client.files.ClientSounds;
import com.ksorgh.yblknpc.client.gui.ui.AnimatedFloat;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiEntityPreview;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.dialog.DialogService;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

/**
 * A conversation with an NPC: the line appears letter by letter, responses are clicked or picked with 1-9. Above the
 * text the NPC model (fixed, without name tag), an image or nothing is shown; a line's voice-over plays while it is
 * on screen and stops when the player moves on.
 */
public class DialogScreen extends UiScreen {
    private static final float CHARS_PER_SECOND = 70.0F;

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
        long elapsed = Util.getMillis() - shownAt;
        return Math.min(text.length(), (int) (elapsed / 1000.0F * CHARS_PER_SECOND));
    }

    private boolean fullyShown() {
        return revealed() >= text.length();
    }

    @Override
    protected void build() {
        int w = Math.min(width - 20, 440);
        int optionsCount = page.getList("Options", Tag.TAG_COMPOUND).size();
        Font font = Minecraft.getInstance().font;
        int textHeight = Math.max(30, font.split(Component.literal(text), w - 24).size() * 10);
        int h = 30 + textHeight + 10 + Math.max(1, optionsCount) * 20 + 10;
        int px = (width - w) / 2;
        int py = height - h - 12;
        UiPanel panel = ui.root().add(new UiPanel());
        panel.setBounds(px, py, w, h);
        panel.add(new SpeechText()).setBounds(px + 12, py + 10, w - 24, 20 + textHeight);

        String display = page.contains("Display", Tag.TAG_STRING) ? page.getString("Display") : "model";
        if (display.equals("image") && py > 50) {
            int size = Math.min(160, py - 10);
            panel.add(new DialogImage(page.getString("Image"))).setBounds(px + 6, py - size - 6, Math.min(w - 12, size * 2), size);
        } else if (display.equals("model")) {
            Entity entity = minecraft != null && minecraft.level != null ? minecraft.level.getEntity(page.getInt("Entity")) : null;
            if (entity instanceof LivingEntity living && py > 110) {
                int size = Math.min(110, py - 10);
                panel.add(new UiEntityPreview(() -> living).fixed().hideLabels()).setBounds(px + 6, py - size - 6, (int) (size * 0.75), size);
            }
        }

        ListTag options = page.getList("Options", Tag.TAG_COMPOUND);
        int oy = py + 30 + textHeight + 6;
        if (options.isEmpty()) {
            panel.add(new OptionButton(-1, Lang.gui("dialog.goodbye"), false, 0)).setBounds(px + 12, oy, w - 24, 18);
        }
        for (int i = 0; i < options.size(); i++) {
            CompoundTag option = options.getCompound(i);
            panel.add(new OptionButton(option.getInt("Index"), Component.literal(text(option, "Text")), option.getBoolean("Locked"), i + 1))
                    .setBounds(px + 12, oy + i * 20, w - 24, 18);
        }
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
        UiRender.gradientV(g, 0, height * 0.4F, width, height * 0.6F, 0x00000000, UiRender.withAlpha(0xA0000000, ui.openProgress()));
    }

    /** The speaker's name and the gradually revealed line. */
    private final class SpeechText extends UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Font font = font();
            UiRender.roundedRect(g, x, y + 2, 3, 10, 1.5F, Theme.accent());
            UiRender.text(g, font, Component.literal(text(page, "Speaker")), x + 8, y + 3, Theme.accent());
            String shown = text.substring(0, revealed());
            List<FormattedCharSequence> lines = font.split(Component.literal(shown), width);
            for (int i = 0; i < lines.size(); i++) {
                UiRender.text(g, font, lines.get(i), x, y + 20 + i * 10, Theme.TEXT);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (isMouseOver(mouseX, mouseY) && !fullyShown()) {
                skip();
                return true;
            }
            return false;
        }
    }

    /** The line's picture, scaled to fit and anchored bottom-left above the text panel. */
    private static final class DialogImage extends UiElement {
        private final String image;

        DialogImage(String image) {
            this.image = image;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            ClientImages.Image picture = ClientImages.get(FileKind.IMAGES, image);
            if (picture == null) {
                return;
            }
            float scale = Math.min(width / (float) picture.width(), height / (float) picture.height());
            int w = Math.max(1, (int) (picture.width() * scale));
            int h = Math.max(1, (int) (picture.height() * scale));
            int top = y + height - h;
            UiRender.shadow(g, x, top, w, h, Theme.RADIUS, 6, Theme.SHADOW);
            RenderSystem.enableBlend();
            g.setColor(1.0F, 1.0F, 1.0F, UiRender.alpha());
            g.blit(picture.texture(), x, top, w, h, 0.0F, 0.0F, picture.width(), picture.height(), picture.width(), picture.height());
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }

    /** A response: number, text, hover highlight; locked responses are shown dimmed and cannot be chosen. */
    private final class OptionButton extends UiElement {
        private final int index;
        private final Component text;
        private final boolean locked;
        private final int number;
        private final AnimatedFloat appear = new AnimatedFloat(0.0F, 10.0F);

        OptionButton(int index, Component text, boolean locked, int number) {
            this.index = index;
            this.text = text;
            this.locked = locked;
            this.number = number;
            appear.setTarget(1.0F);
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (!fullyShown()) {
                appear.snap(0.0F);
                appear.setTarget(1.0F);
                return;
            }
            float a = appear.get();
            float h = locked ? 0.0F : hoverAnim.get();
            UiRender.pushAlpha(a);
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS_SMALL, UiRender.lerpColor(Theme.SURFACE, Theme.accent(0x55), h));
            if (h > 0.01F) {
                UiRender.roundedRect(g, x, y + 3, 2, height - 6, 1, Theme.accent());
            }
            Font font = font();
            int color = locked ? Theme.TEXT_MUTED : UiRender.lerpColor(Theme.TEXT_DIM, 0xFFFFFFFF, h);
            if (number > 0) {
                UiRender.text(g, font, Component.literal(number + "."), x + 6 + h * 2, y + 5, locked ? Theme.TEXT_MUTED : Theme.accent());
            }
            UiRender.text(g, font, UiRender.ellipsize(font, text, width - 30), x + 20 + h * 2, y + 5, color);
            UiRender.popAlpha();
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !isMouseOver(mouseX, mouseY) || locked) {
                return false;
            }
            playClick();
            choose(index);
            return true;
        }
    }
}

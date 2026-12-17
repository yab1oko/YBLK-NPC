package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Base screen of the interface. Subclasses build their element tree in {@link #build()}, which runs again
 * on every resize, so all state worth keeping lives in screen fields rather than in widgets.
 */
public abstract class UiScreen extends Screen {
    protected final UiHost ui = new UiHost();
    @Nullable
    protected final Screen parent;
    private boolean opened;
    private final java.util.List<UiForm.Entry> settings=new java.util.ArrayList<>();
    private void buildTracked(){
        settings.clear();if(!collectSettings()){build();return;}
        var previous=UiForm.recorder;UiForm.recorder=entry->{settings.add(entry);if(previous!=null)previous.accept(entry);};try{build();}finally{UiForm.recorder=previous;}
    }

    protected boolean collectSettings() { return true; }

    protected UiScreen(Component title, @Nullable Screen parent) {
        super(title);
        this.parent = parent;
    }

    @Override
    protected final void init() {
        // The palette must be the selected theme's before the first build (widgets keep the colors they get).
        themeVersion = Theme.version();
        ui.reset(width, height);
        buildTracked();
        if (!opened) {
            opened = true;
            ui.playOpenAnimation();
        }
    }

    protected abstract void build();

    /** Rebuilds the element tree in place, e.g. after the edited data changed shape. */
    public void rebuild() {
        ui.reset(width, height);
        buildTracked();
    }

    public UiHost ui() {
        return ui;
    }

    private int themeVersion = -1;

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Widgets keep the colors they were built with; a theme switch rebuilds them in place.
        int version = Theme.version();
        if (themeVersion != version) {
            if (themeVersion != -1) {
                rebuild();
            }
            themeVersion = version;
        }
        renderDim(g);
        ui.render(g, mouseX, mouseY, partialTick);
    }

    protected void renderDim(GuiGraphics g) {
        UiRender.rect(g, 0, 0, width, height, UiRender.withAlpha(Theme.SCREEN_DIM, ui.openProgress()));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return ui.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return ui.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return ui.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,double horizontal,double delta) {
        return ui.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if(keyCode==org.lwjgl.glfw.GLFW.GLFW_KEY_F&&(hasControlDown()||(modifiers&org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL)!=0)&&!settings.isEmpty()){UiSettingsSearch.open(ui,java.util.List.copyOf(settings));return true;}
        if (ui.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return ui.charTyped(codePoint, modifiers);
    }

    @Override
    public void tick() {
        ui.tick();
    }

    @Override
    public void removed() {
        ui.close();
        super.removed();
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

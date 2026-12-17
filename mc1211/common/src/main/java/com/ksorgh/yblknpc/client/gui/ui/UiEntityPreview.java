package com.ksorgh.yblknpc.client.gui.ui;

import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.client.render.RenderLabels;

import java.util.List;
import java.util.function.Supplier;

/**
 * A 3D view of an entity that can be rotated by dragging and zoomed with the wheel; a fixed view (as in the dialog
 * screen) does neither and can hide the NPC's name tag and speech bubbles.
 */
public class UiEntityPreview extends UiElement {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Supplier<LivingEntity> entity;
    private final AnimatedFloat yaw = new AnimatedFloat(-25.0F, 14.0F);
    private final AnimatedFloat pitch = new AnimatedFloat(-5.0F, 14.0F);
    private final AnimatedFloat zoom = new AnimatedFloat(1.0F, 14.0F);
    private boolean dragging;
    private double lastMouseX;
    private double lastMouseY;
    private boolean failed;
    @Nullable
    private Component caption;
    private boolean fixed;
    private boolean hideLabels;
    private boolean backdrop = true;
    public UiEntityPreview transparent() {
        backdrop = false;
        return this;
    }
    private boolean lying;
    private float defaultYaw = -25.0F;
    private float defaultPitch = -5.0F;

    public UiEntityPreview(Supplier<LivingEntity> entity) {
        this.entity = entity;
        tooltip(com.ksorgh.yblknpc.util.Lang.gui("preview.hint"));
    }

    public UiEntityPreview caption(@Nullable Component caption) {
        this.caption = caption;
        return this;
    }

    /** The starting view (also restored by right-click), e.g. from above for a lying model. */
    public UiEntityPreview view(float yawDegrees, float pitchDegrees) {
        defaultYaw = yawDegrees;
        defaultPitch = pitchDegrees;
        yaw.snap(yawDegrees);
        pitch.snap(pitchDegrees);
        return this;
    }

    /** No rotating or zooming with the mouse. */
    public UiEntityPreview fixed() {
        this.fixed = true;
        tooltip((Supplier<List<Component>>) null);
        return this;
    }

    /** The entity lies down (a corpse): it is fitted by its length and drawn in the middle. */
    public UiEntityPreview lying() {
        this.lying = true;
        return this;
    }

    public UiEntityPreview hideLabels() {
        this.hideLabels = true;
        return this;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (backdrop) {
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS, 0x40000000);
            UiRender.gradientV(g, x + 1, y + height * 0.55F, width - 2, height * 0.45F - 1, 0x00000000, Theme.accent(0x22));
            UiRender.roundedBorder(g, x, y, width, height, Theme.RADIUS, 1.0F,
                    UiRender.lerpColor(Theme.SURFACE_BORDER, Theme.accent(0x80), Math.max(hoverAnim.get() * 0.5F, dragging ? 1.0F : 0.0F)));
        }
        if (caption != null) {
            UiRender.textCentered(g, font(), caption, x + width / 2.0F, y + height - 12, Theme.TEXT_DIM);
        }
        LivingEntity target = entity.get();
        if (target == null || failed) {
            return;
        }
        float bodyYaw = yaw.get();
        float viewPitch = pitch.get();
        float entityHeight = Math.max(0.3F, target.getBbHeight());
        float entityWidth = Math.max(0.3F, target.getBbWidth());
        if (target instanceof com.ksorgh.yblknpc.entity.NpcEntity npc && npc.appearance().disguiseType() != null) {
            // Editable collision sizes can be smaller than the original visual model, especially for Wardens.
            entityHeight = Math.max(entityHeight, npc.appearance().disguiseType().getHeight() * npc.appearance().scale);
            entityWidth = Math.max(entityWidth, npc.appearance().disguiseType().getWidth() * npc.appearance().scale);
        }
        if (target instanceof com.ksorgh.yblknpc.entity.NpcEntity npc
                && npc.appearance().model == com.ksorgh.yblknpc.data.AppearanceData.Model.IMPORTED) {
            var pack = com.ksorgh.yblknpc.client.model.ClientModels.pack(npc.appearance().importedModel);
            if (pack != null) {
                double top = 0, extent = 0;
                for (var bone : pack.model().bones) if (bone.has("cubes")) for (var raw : bone.getAsJsonArray("cubes")) {
                    var cube = raw.getAsJsonObject();
                    if (cube.has("origin") && cube.has("size")) {
                        var origin = cube.getAsJsonArray("origin"); var size = cube.getAsJsonArray("size");
                        top = Math.max(top, origin.get(1).getAsDouble() + size.get(1).getAsDouble());
                        extent = Math.max(extent, Math.abs(origin.get(0).getAsDouble()) + size.get(0).getAsDouble());
                    }
                }
                float scale = npc.appearance().scale * (float)com.ksorgh.yblknpc.model.ModelDefinition.number(pack.model().meta, "scale", 1);
                entityHeight = Math.max(entityHeight, (float)top / 16 * scale * 1.05F);
                entityWidth = Math.max(entityWidth, (float)extent / 16 * scale);
            }
        }
        // A lying model is as long as the entity is tall and only about a quarter of that high.
        float fit = lying ? Math.min((height - 24) / (entityHeight * 0.6F), (width - 12) / (entityHeight * 1.3F))
                : Math.min((height - 30) / entityHeight, (width - 12) / (entityWidth * 2.2F));
        int scale = Math.max(4, (int) (fit * zoom.get()));

        float oldBody = target.yBodyRot;
        float oldBodyO = target.yBodyRotO;
        float oldYaw = target.getYRot();
        float oldPitch = target.getXRot();
        float oldHead = target.yHeadRot;
        float oldHeadO = target.yHeadRotO;
        target.yBodyRot = 180.0F + bodyYaw;
        target.yBodyRotO = target.yBodyRot;
        target.setYRot(180.0F + bodyYaw);
        target.setXRot(0.0F);
        target.yHeadRot = target.getYRot();
        target.yHeadRotO = target.getYRot();

        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf camera = new Quaternionf().rotateX(viewPitch * Mth.DEG_TO_RAD);
        pose.mul(camera);
        UiRender.pushScissor(g, x + 1, y + 1, width - 2, height - 2);
        com.ksorgh.yblknpc.client.render.RenderLabels.hidden = hideLabels;
        try {
            int baseline = lying ? y + (int) (height * 0.55F) : y + height - 16;
            InventoryScreen.renderEntityInInventory(g, x + width / 2, baseline, scale, new org.joml.Vector3f(), pose, camera, target);
        } catch (RuntimeException e) {
            // A broken renderer from another mod must not take the whole editor down.
            failed = true;
            LOGGER.warn("Preview of {} failed", target.getType(), e);
        } finally {
            com.ksorgh.yblknpc.client.render.RenderLabels.hidden = false;
            UiRender.popScissor(g);
            target.yBodyRot = oldBody;
            target.yBodyRotO = oldBodyO;
            target.setYRot(oldYaw);
            target.setXRot(oldPitch);
            target.yHeadRot = oldHead;
            target.yHeadRotO = oldHeadO;
        }
    }

    /** Lets a new entity try rendering again after a previous one failed. */
    public void resetFailure() {
        failed = false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (fixed || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (button == 1) {
            yaw.setTarget(defaultYaw);
            pitch.setTarget(defaultPitch);
            zoom.setTarget(1.0F);
            return true;
        }
        dragging = true;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        captureMouse();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!dragging) {
            return false;
        }
        yaw.snap(yaw.get() - (float) (mouseX - lastMouseX) * 1.6F);
        pitch.snap(Mth.clamp(pitch.get() - (float) (mouseY - lastMouseY) * 1.2F, -40.0F, 40.0F));
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (fixed) {
            return false;
        }
        zoom.setTarget(Mth.clamp(zoom.target() + (float) delta * 0.12F, 0.5F, 2.5F));
        return true;
    }
}

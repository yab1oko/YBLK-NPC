package com.ksorgh.yblknpc.client.gui.ui;

import net.minecraft.Util;

/**
 * A value that eases towards its target with frame-rate independent exponential smoothing.
 * Reading the value advances the animation, so it behaves the same at any FPS.
 */
public final class AnimatedFloat {
    private final float speed;
    private float value;
    private float target;
    private long lastUpdate = -1L;

    /** @param speed how quickly the value converges; around 10-20 feels responsive. */
    public AnimatedFloat(float initial, float speed) {
        this.value = initial;
        this.target = initial;
        this.speed = speed;
    }

    public float get() {
        long now = Util.getMillis();
        if (lastUpdate >= 0L && value != target) {
            if (!Theme.animations()) {
                value = target;
            } else {
                float seconds = Math.min((now - lastUpdate) / 1000.0F, 0.1F);
                float factor = 1.0F - (float) Math.exp(-speed * Theme.animationSpeed() * seconds);
                value += (target - value) * factor;
                if (Math.abs(target - value) < 0.0005F) {
                    value = target;
                }
            }
        }
        lastUpdate = now;
        return value;
    }

    public float target() {
        return target;
    }

    public void setTarget(float target) {
        this.target = target;
    }

    /** Jumps to the value without animating. */
    public void snap(float value) {
        this.value = value;
        this.target = value;
        this.lastUpdate = Util.getMillis();
    }

    public boolean isAnimating() {
        return value != target;
    }
}

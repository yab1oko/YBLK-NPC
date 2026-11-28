package com.ksorgh.yblknpc.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Function;

/**
 * Replaces one texture with another for everything a renderer draws. The usual entity render types are
 * cached per texture, so a render type built for the original texture can be recognized by identity and swapped
 * for the same kind of render type with the replacement texture.
 */
final class TextureSwapBuffers implements MultiBufferSource {
    private static final List<Function<ResourceLocation, RenderType>> FACTORIES = List.of(
            RenderType::entityCutoutNoCull,
            RenderType::entityCutout,
            RenderType::entitySolid,
            RenderType::entityTranslucent,
            RenderType::entityTranslucentCull,
            RenderType::entitySmoothCutout,
            RenderType::itemEntityTranslucentCull,
            RenderType::entityCutoutNoCullZOffset,
            RenderType::entityNoOutline,
            RenderType::outline);

    private final MultiBufferSource delegate;
    private final ResourceLocation from;
    private final ResourceLocation to;

    TextureSwapBuffers(MultiBufferSource delegate, ResourceLocation from, ResourceLocation to) {
        this.delegate = delegate;
        this.from = from;
        this.to = to;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        for (Function<ResourceLocation, RenderType> factory : FACTORIES) {
            if (type == factory.apply(from)) {
                return delegate.getBuffer(factory.apply(to));
            }
        }
        return delegate.getBuffer(type);
    }
}

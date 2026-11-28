package com.ksorgh.yblknpc.client.skin;

import com.mojang.blaze3d.platform.NativeImage;

import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Decodes and validates PNG images for skins (64x64 or legacy 64x32) and free-form mob textures. */
public final class SkinImage {
    public static final int MAX_TEXTURE_SIZE = 4096;

    private SkinImage() {
    }

    /** Decodes a player skin; a legacy 64x32 skin is converted to the 64x64 layout. */
    public static NativeImage decodeSkin(byte[] png) throws IOException {
        NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
        if (image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32)) {
            int w = image.getWidth();
            int h = image.getHeight();
            image.close();
            throw new IOException("Skin must be 64x64 or 64x32, got " + w + "x" + h);
        }
        if (image.getHeight() == 32) {
            NativeImage converted = new NativeImage(64, 64, true);
            converted.copyFrom(image);
            image.close();
            convertLegacy(converted);
            image = converted;
        }
        // The base layer (not the hat and jacket overlays) must be opaque, as the game renders it.
        makeOpaque(image, 0, 0, 32, 16);
        makeOpaque(image, 0, 16, 64, 32);
        makeOpaque(image, 16, 48, 48, 64);
        return image;
    }

    public static NativeImage decodeTexture(byte[] png) throws IOException {
        NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
        if (image.getWidth() > MAX_TEXTURE_SIZE || image.getHeight() > MAX_TEXTURE_SIZE) {
            image.close();
            throw new IOException("Texture is larger than " + MAX_TEXTURE_SIZE + " pixels");
        }
        return image;
    }

    /**
     * Legacy skins have one arm and one leg that are used for both sides. The 64x64 layout has separate left
     * limbs below them, so the right limbs are copied there mirrored, face by face.
     */
    private static void convertLegacy(NativeImage image) {
        // Leg: top, bottom, then the four sides (outer, front, inner, back) of the 4x12 sides strip.
        image.copyRect(4, 16, 16, 32, 4, 4, true, false);
        image.copyRect(8, 16, 16, 32, 4, 4, true, false);
        image.copyRect(0, 20, 24, 32, 4, 12, true, false);
        image.copyRect(4, 20, 16, 32, 4, 12, true, false);
        image.copyRect(8, 20, 8, 32, 4, 12, true, false);
        image.copyRect(12, 20, 16, 32, 4, 12, true, false);
        // Arm, same faces.
        image.copyRect(44, 16, -8, 32, 4, 4, true, false);
        image.copyRect(48, 16, -8, 32, 4, 4, true, false);
        image.copyRect(40, 20, 0, 32, 4, 12, true, false);
        image.copyRect(44, 20, -8, 32, 4, 12, true, false);
        image.copyRect(48, 20, -16, 32, 4, 12, true, false);
        image.copyRect(52, 20, -8, 32, 4, 12, true, false);
    }

    private static void makeOpaque(NativeImage image, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                image.setPixelRGBA(x, y, image.getPixelRGBA(x, y) | 0xFF000000);
            }
        }
    }
}

package com.viscriptquests.gui.theme;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FastColor.ABGR32;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.Mth;

import java.io.IOException;

/** 单独加载书页上的题图，仅在首次使用和资源重载时着色，不修改深色主题的原图。 */
final class ParchmentBannerTexture extends SimpleTexture {
    ParchmentBannerTexture(ResourceLocation source) {
        super(source);
    }

    @Override
    protected TextureImage getTextureImage(ResourceManager resources) {
        var texture = super.getTextureImage(resources);
        try {
            tint(texture.getImage());
        } catch (IOException ignored) {
            // 由 SimpleTexture.load 处理原始读取错误。
        }
        return texture;
    }

    private static void tint(NativeImage image) {
        int width = image.getWidth(), height = image.getHeight();
        for (int y = 0; y < height; y++) {
            float top = Math.min(1, (y + 0.5f) / (height * 0.23f));
            for (int x = 0; x < width; x++) {
                float u = (x + 0.5f) / width;
                float left = Math.min(1, u / 0.43f);
                float right = Math.min(1, (1 - u) / 0.1f);
                float fade = 0.94f * left * left * (3 - 2 * left) * top * right;
                int pixel = image.getPixelRGBA(x, y);
                int alpha = Math.round(ABGR32.alpha(pixel) * fade);
                image.setPixelRGBA(x, y, ABGR32.color(alpha, sepia(pixel)));
            }
        }
    }

    private static int sepia(int pixel) {
        int r = ABGR32.red(pixel), g = ABGR32.green(pixel), b = ABGR32.blue(pixel);
        float light = (0.25f * r + 0.60f * g + 0.15f * b) / 255;
        int ink = light < 0.25f ? ARGB32.lerp(light / 0.25f, 0xFF522B1D, 0xFFA96E41)
                : light < 0.6f ? ARGB32.lerp((light - 0.25f) / 0.35f, 0xFFA96E41, 0xFFE7CBA0)
                : ARGB32.lerp((light - 0.6f) / 0.4f, 0xFFE7CBA0, 0xFFF9DB96);
        // 保留灯光和炉火等暖色细节。
        float warmth = 0.63f * Mth.clamp(((r - b) / 255f - 0.28f) * 2, 0, 1);
        return fromArgb32(ARGB32.lerp(warmth, ink, ARGB32.color(255, r, g, b)));
    }

    public static int fromArgb32(int color) {
        return color & -16711936 | (color & 16711680) >> 16 | (color & 255) << 16;
    }
}

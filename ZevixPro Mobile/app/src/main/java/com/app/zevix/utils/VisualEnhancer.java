package com.app.zevix.utils;

import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;

/** Picture presets for the player. Each one is a colour filter drawn over the video by the GPU. */
public final class VisualEnhancer {

    public static final String[] NAMES = {
            "Original", "HDR", "Clear", "Ultra Clear", "Vivid", "Warm", "Cool", "Cinema"
    };

    private VisualEnhancer() {}

    /** Filter for a preset, or null for Original. */
    public static ColorMatrixColorFilter filter(int preset) {
        switch (preset) {
            case 1: return build(1.18f, 6f, 1.35f, 1f, 1f, 1f);
            case 2: return build(1.10f, 8f, 1.08f, 1f, 1f, 1f);
            case 3: return build(1.22f, 10f, 1.15f, 1f, 1f, 1f);
            case 4: return build(1.06f, 2f, 1.55f, 1f, 1f, 1f);
            case 5: return build(1.04f, 2f, 1.10f, 1.08f, 1.01f, 0.88f);
            case 6: return build(1.04f, 2f, 1.05f, 0.92f, 1.00f, 1.10f);
            case 7: return build(1.14f, -8f, 0.85f, 1.04f, 1.00f, 0.95f);
            default: return null;
        }
    }

    private static ColorMatrixColorFilter build(float contrast, float brightness, float saturation,
                                                float r, float g, float b) {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(saturation);
        float offset = 128f * (1f - contrast) + brightness;
        matrix.postConcat(new ColorMatrix(new float[]{
                contrast * r, 0, 0, 0, offset,
                0, contrast * g, 0, 0, offset,
                0, 0, contrast * b, 0, offset,
                0, 0, 0, 1, 0
        }));
        return new ColorMatrixColorFilter(matrix);
    }
}

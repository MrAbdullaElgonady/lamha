package com.elgonady.lamha;

import android.graphics.ColorMatrix;

/** الفلاتر الـ١٢ — نفس أسماء ومزاج نسخة الويب. */
public final class Filters {

    public static class Filter {
        public final String name;
        public final ColorMatrix matrix;
        public final int tintColor;
        public final float tintAlpha;
        public final float grain;
        public final float vignette;
        public final float fade;

        Filter(String name, ColorMatrix matrix, int tintColor, float tintAlpha,
               float grain, float vignette, float fade) {
            this.name = name;
            this.matrix = matrix;
            this.tintColor = tintColor;
            this.tintAlpha = tintAlpha;
            this.grain = grain;
            this.vignette = vignette;
            this.fade = fade;
        }
    }

    public static final Filter[] ALL = new Filter[]{
            build("أصلي", 1f, 1f, 1f, 0f, 0f, 1f, 0, 0f, 0f, 0f, 0f),
            build("فيلم ٤٠٠", 1.02f, 1.12f, 1.18f, 0f, 0f, 1f, 0xFFFFD9A0, 0.10f, 0.28f, 0.22f, 0f),
            build("بورتريه", 1.06f, 0.96f, 0.92f, 0f, 0f, 1f, 0xFFFFCDB0, 0.14f, 0.16f, 0.18f, 0.06f),
            build("أبيض وأسود", 1.02f, 1.18f, 1f, 1f, 0f, 1f, 0, 0f, 0.42f, 0.30f, 0f),
            build("سينما", 1f, 1.10f, 0.95f, 0f, 0f, 1f, 0xFF9FD0E0, 0.12f, 0.20f, 0.35f, 0.08f),
            build("سبعينات", 1.04f, 0.88f, 0.82f, 0f, 0f, 1f, 0xFFFFE0A8, 0.20f, 0.30f, 0.25f, 0.22f),
            build("ليلي", 1.12f, 1.05f, 0.80f, 0f, 0f, 1f, 0xFF7AA8FF, 0.14f, 0.34f, 0.45f, 0.05f),
            build("قديم", 1f, 1.08f, 0.70f, 0f, 0.55f, 1f, 0xFFE8C89A, 0.18f, 0.50f, 0.50f, 0.20f),
            build("باستيل", 1.10f, 0.90f, 1.05f, 0f, 0f, 1f, 0xFFFFD7EE, 0.12f, 0.12f, 0.10f, 0.18f),
            build("حاد", 0.98f, 1.22f, 1.10f, 0f, 0f, 1f, 0, 0f, 0.10f, 0.12f, 0f),
            build("دافئ", 1.04f, 1.05f, 1.12f, 0f, 0f, 1f, 0xFFFFB85C, 0.16f, 0.20f, 0.20f, 0.04f),
            build("بارد", 1f, 1.08f, 0.90f, 0f, 0f, 1f, 0xFF6F8FFF, 0.16f, 0.20f, 0.25f, 0.04f)
    };

    private Filters() {
    }

    /**
     * @param brightness معامل السطوع (١ = زي ما هو)
     * @param contrast   معامل التباين
     * @param saturation معامل التشبّع
     * @param gray       مقدار التحويل لأبيض وأسود (٠..١)
     * @param sepia      مقدار السيبيا (٠..١)
     * @param warmth     ميل اللون (١ = متعادل، أكبر = دافئ)
     */
    private static Filter build(String name, float brightness, float contrast, float saturation,
                                float gray, float sepia, float warmth, int tintColor, float tintAlpha,
                                float grain, float vignette, float fade) {
        float[] result = identity();
        result = compose(contrastMatrix(contrast), result);
        result = compose(saturationMatrix(saturation), result);
        if (gray > 0f) {
            result = compose(mix(identity(), grayMatrix(), gray), result);
        }
        if (sepia > 0f) {
            result = compose(mix(identity(), sepiaMatrix(), sepia), result);
        }
        result = compose(brightnessMatrix(brightness), result);
        if (warmth != 1f) {
            result = compose(warmthMatrix(warmth), result);
        }
        ColorMatrix cm = new ColorMatrix(result);
        return new Filter(name, cm, tintColor, tintAlpha, grain, vignette, fade);
    }

    private static float[] identity() {
        return new float[]{
                1, 0, 0, 0, 0,
                0, 1, 0, 0, 0,
                0, 0, 1, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] contrastMatrix(float c) {
        float t = (1f - c) * 128f;
        return new float[]{
                c, 0, 0, 0, t,
                0, c, 0, 0, t,
                0, 0, c, 0, t,
                0, 0, 0, 1, 0
        };
    }

    private static float[] brightnessMatrix(float b) {
        return new float[]{
                b, 0, 0, 0, 0,
                0, b, 0, 0, 0,
                0, 0, b, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] saturationMatrix(float s) {
        final float lr = 0.213f, lg = 0.715f, lb = 0.072f;
        return new float[]{
                lr + (1 - lr) * s, lg - lg * s, lb - lb * s, 0, 0,
                lr - lr * s, lg + (1 - lg) * s, lb - lb * s, 0, 0,
                lr - lr * s, lg - lg * s, lb + (1 - lb) * s, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] grayMatrix() {
        final float lr = 0.213f, lg = 0.715f, lb = 0.072f;
        return new float[]{
                lr, lg, lb, 0, 0,
                lr, lg, lb, 0, 0,
                lr, lg, lb, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] sepiaMatrix() {
        return new float[]{
                0.393f, 0.769f, 0.189f, 0, 0,
                0.349f, 0.686f, 0.168f, 0, 0,
                0.272f, 0.534f, 0.131f, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] warmthMatrix(float w) {
        float r = 1f + (w - 1f);
        float b = 1f - (w - 1f);
        return new float[]{
                r, 0, 0, 0, 0,
                0, 1, 0, 0, 0,
                0, 0, b, 0, 0,
                0, 0, 0, 1, 0
        };
    }

    private static float[] mix(float[] a, float[] b, float t) {
        float[] out = new float[20];
        for (int i = 0; i < 20; i++) {
            out[i] = a[i] * (1f - t) + b[i] * t;
        }
        return out;
    }

    /** out = a ∘ b (يعني b بيتطبق الأول). */
    private static float[] compose(float[] a, float[] b) {
        float[] out = new float[20];
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += a[row * 5 + k] * b[k * 5 + col];
                }
                out[row * 5 + col] = sum;
            }
            float offset = a[row * 5 + 4];
            for (int k = 0; k < 4; k++) {
                offset += a[row * 5 + k] * b[k * 5 + 4];
            }
            out[row * 5 + 4] = offset;
        }
        return out;
    }
}

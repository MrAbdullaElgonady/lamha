package com.elgonady.lamha;

import android.graphics.ColorMatrix;

/**
 * الفلاتر — كل فلتر تدريج لوني حقيقي على البكسل (مصفوفة 4×5: توازن أبيض، تعريض، تباين،
 * تشبّع، خلط قنوات، رفع/كسب لكل قناة) + حبيبات فيلم + فينييت.
 *
 * <p>المصفوفات بتتولّد من {@code gen_filters.py} في مستودع الويب، ونفس الأرقام بالظبط
 * بتستخدمها نسخة الويب — فالصورة المحفوظة على أندرويد هي هي على الويب.</p>
 */
public final class Filters {

    public static class Filter {
        public final String name;
        public final ColorMatrix matrix;
        /** بقايا طبقة اللون القديمة — اتشالت، الفلتر بقى كله في المصفوفة. */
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

    public static final Filter[] ALL = buildAll();

    private static Filter[] buildAll() {
        int n = FilterData.NAMES.length;
        Filter[] out = new Filter[n];
        for (int i = 0; i < n; i++) {
            float[] m = FilterData.MATRICES[i].clone();

            out[i] = new Filter(FilterData.NAMES[i], new ColorMatrix(m),
                    0, 0f, FilterData.GRAIN[i], FilterData.VIGNETTE[i], 0f);
        }
        return out;
    }

    private Filters() {
    }
}

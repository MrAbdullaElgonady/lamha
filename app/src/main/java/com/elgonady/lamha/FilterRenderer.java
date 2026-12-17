package com.elgonady.lamha;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** بيرسم الفلتر على صورة: منحنى ألوان + طبقة لون + حبيبات + فينييت + بهتان. */
public final class FilterRenderer {

    private static Bitmap noise;

    private FilterRenderer() {
    }

    /** حبيبات فيلم محايدة (رمادي ٥٠٪) عشان وضع OVERLAY يعدّل بدون ما يفتح الصورة. */
    public static synchronized Bitmap noise() {
        if (noise != null) {
            return noise;
        }
        int size = 256;
        int[] pixels = new int[size * size];
        java.util.Random random = new java.util.Random(7);
        for (int i = 0; i < pixels.length; i++) {
            int v = 128 + (int) ((random.nextFloat() - 0.5f) * 160f);
            v = Math.max(0, Math.min(255, v));
            pixels[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
        }
        noise = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        noise.setPixels(pixels, 0, size, 0, 0, size, size);
        return noise;
    }

    /** بيرجع صورة جديدة بالفلاتر — المصدر مش بيتغيّر. */
    public static Bitmap apply(Bitmap source, Filters.Filter filter) {
        if (source == null || filter == null) {
            return source;
        }
        int width = source.getWidth();
        int height = source.getHeight();
        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);

        Paint base = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        base.setColorFilter(new ColorMatrixColorFilter(filter.matrix));
        canvas.drawBitmap(source, 0, 0, base);

        float tintAlpha = Math.min(0.9f, filter.tintAlpha + filter.fade);
        if (tintAlpha > 0f) {
            Paint tint = new Paint();
            tint.setColor(filter.tintColor != 0 ? filter.tintColor : 0xFFF6E7C8);
            tint.setAlpha(Math.max(0, Math.min(255, (int) (255 * tintAlpha))));
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                tint.setBlendMode(android.graphics.BlendMode.SOFT_LIGHT);
            } else {
                tint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.OVERLAY));
            }
            canvas.drawRect(0, 0, width, height, tint);
        }

        if (filter.grain > 0f) {
            Paint grainPaint = new Paint();
            android.graphics.BitmapShader grainShader = new android.graphics.BitmapShader(noise(),
                    Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            // حجم الحبيبات يتحجّم مع الصورة — نفس قاعدة نسخة الويب (المعاينة = المحفوظة)
            float grainScale = Math.max(1f, Math.max(width, height) / 720f);
            android.graphics.Matrix grainMatrix = new android.graphics.Matrix();
            grainMatrix.setScale(grainScale, grainScale);
            grainShader.setLocalMatrix(grainMatrix);
            grainPaint.setShader(grainShader);
            grainPaint.setAlpha(Math.max(0, Math.min(255, (int) (255 * Math.min(0.8f, filter.grain * 0.55f)))));
            grainPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.OVERLAY));
            canvas.drawRect(0, 0, width, height, grainPaint);
        }

        if (filter.vignette > 0f) {
            float centerX = width / 2f;
            float centerY = height / 2f;
            float inner = Math.min(width, height) * 0.32f;
            float outer = Math.max(width, height) * 0.72f;
            int alpha = Math.max(0, Math.min(255, (int) (255 * 0.85f * filter.vignette)));
            RadialGradient gradient = new RadialGradient(centerX, centerY, outer,
                    new int[]{0x00000000, (alpha << 24)},
                    new float[]{Math.min(0.95f, inner / outer), 1f},
                    Shader.TileMode.CLAMP);
            Paint vignettePaint = new Paint();
            vignettePaint.setShader(gradient);
            canvas.drawRect(0, 0, width, height, vignettePaint);
        }

        return output;
    }
}

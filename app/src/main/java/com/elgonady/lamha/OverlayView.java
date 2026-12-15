package com.elgonady.lamha;

import android.content.Context;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** طبقة الرسم فوق المعاينة: الفلتر الحالي، شبكة التسهيل، ميزان الأفق، وحلقة التركيز. */
public class OverlayView extends View {

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint levelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint focusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tintPaint = new Paint();
    private final Paint grainPaint = new Paint();
    private final Paint vignettePaint = new Paint();

    private boolean gridOn = true;
    private boolean levelOn = true;
    private float roll = 0f;

    private float focusX = -1f;
    private float focusY = -1f;
    private long focusAt = 0L;

    private int tintColor = 0;
    private float tintAlpha = 0f;
    private float grainAmount = 0f;
    private float vignetteAmount = 0f;
    private Shader grainShader = null;

    public OverlayView(Context context) {
        super(context);
        init();
    }

    public OverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public OverlayView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        gridPaint.setColor(Color.argb(90, 255, 255, 255));
        gridPaint.setStrokeWidth(1.2f);
        gridPaint.setStyle(Paint.Style.STROKE);

        levelPaint.setStyle(Paint.Style.STROKE);
        levelPaint.setStrokeWidth(2.4f);

        focusPaint.setStyle(Paint.Style.STROKE);
        focusPaint.setStrokeWidth(2.4f);
        focusPaint.setColor(Color.argb(230, 240, 201, 122));
    }

    public void setGridOn(boolean on) {
        gridOn = on;
        invalidate();
    }

    public void setLevelOn(boolean on) {
        levelOn = on;
        invalidate();
    }

    public void setRoll(float degrees) {
        roll = degrees;
        if (levelOn) {
            invalidate();
        }
    }

    public void showFocus(float x, float y) {
        focusX = x;
        focusY = y;
        focusAt = System.currentTimeMillis();
        invalidate();
    }

    /** بيعرض طبقات الفلتر على المعاينة (لون + حبيبات + فينييت). */
    public void setFilter(int color, float alpha, float grain, float vignette, float fade) {
        tintColor = color;
        tintAlpha = Math.min(0.9f, alpha + fade);
        grainAmount = grain;
        vignetteAmount = vignette;
        if (grainAmount > 0f && grainShader == null) {
            grainShader = new BitmapShader(FilterRenderer.noise(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }

        if (tintAlpha > 0f) {
            tintPaint.setColor(tintColor != 0 ? tintColor : 0xFFF6E7C8);
            tintPaint.setAlpha(Math.max(0, Math.min(255, (int) (255 * tintAlpha))));
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                tintPaint.setBlendMode(android.graphics.BlendMode.SOFT_LIGHT);
            } else {
                tintPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.OVERLAY));
            }
            canvas.drawRect(0, 0, w, h, tintPaint);
        }

        if (grainAmount > 0f && grainShader != null) {
            grainPaint.setShader(grainShader);
            grainPaint.setAlpha(Math.max(0, Math.min(255, (int) (255 * Math.min(0.8f, grainAmount * 0.55f)))));
            grainPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.OVERLAY));
            canvas.drawRect(0, 0, w, h, grainPaint);
        }

        if (vignetteAmount > 0f) {
            float centerX = w / 2f;
            float centerY = h / 2f;
            float inner = Math.min(w, h) * 0.32f;
            float outer = Math.max(w, h) * 0.72f;
            int alpha = Math.max(0, Math.min(255, (int) (255 * 0.85f * vignetteAmount)));
            RadialGradient gradient = new RadialGradient(centerX, centerY, outer,
                    new int[]{0x00000000, (alpha << 24)},
                    new float[]{Math.min(0.95f, inner / outer), 1f},
                    Shader.TileMode.CLAMP);
            vignettePaint.setShader(gradient);
            canvas.drawRect(0, 0, w, h, vignettePaint);
        }

        if (gridOn) {
            float thirdW = w / 3f;
            float thirdH = h / 3f;
            canvas.drawLine(thirdW, 0, thirdW, h, gridPaint);
            canvas.drawLine(thirdW * 2, 0, thirdW * 2, h, gridPaint);
            canvas.drawLine(0, thirdH, w, thirdH, gridPaint);
            canvas.drawLine(0, thirdH * 2, w, thirdH * 2, gridPaint);
        }

        if (levelOn) {
            boolean level = Math.abs(roll) < 1.2f;
            levelPaint.setColor(level ? Color.rgb(120, 220, 140) : Color.argb(150, 255, 255, 255));
            float cx = w / 2f;
            float cy = h / 2f;
            float len = Math.min(w, h) * 0.16f;
            canvas.save();
            canvas.rotate(-roll, cx, cy);
            canvas.drawLine(cx - len, cy, cx + len, cy, levelPaint);
            canvas.drawLine(cx - len, cy - 6, cx - len, cy + 6, levelPaint);
            canvas.drawLine(cx + len, cy - 6, cx + len, cy + 6, levelPaint);
            canvas.restore();
        }

        if (focusX >= 0 && focusY >= 0) {
            long age = System.currentTimeMillis() - focusAt;
            if (age < 900) {
                float t = age / 900f;
                float radius = 34f + 18f * t;
                int alpha = (int) (230 * (1f - t));
                focusPaint.setAlpha(Math.max(0, alpha));
                canvas.drawCircle(focusX, focusY, radius, focusPaint);
                postInvalidateOnAnimation();
            } else {
                focusX = -1f;
                focusY = -1f;
            }
        }
    }
}

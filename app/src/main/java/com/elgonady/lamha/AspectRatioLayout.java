package com.elgonady.lamha;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.FrameLayout;

/** إطار بيثبت نفسه على نسبة أبعاد معيّنة (عرض/طول) جوه المساحة المتاحة. */
public class AspectRatioLayout extends FrameLayout {

    /** 0 = يملأ المساحة المتاحة (المعاينة full-bleed). */
    private float aspect = 0f;

    public AspectRatioLayout(Context context) {
        super(context);
    }

    public AspectRatioLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public AspectRatioLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    /** aspect = العرض ÷ الطول (٠.٧٥ لـ ٤:٣ بالطول، ٠.٥٦٢٥ لـ ١٦:٩، ١ لـ ١:١، ٠ = يملأ الشاشة). */
    public void setAspect(float aspect) {
        if (aspect >= 0 && Math.abs(aspect - this.aspect) > 0.0001f) {
            this.aspect = aspect;
            requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int availableWidth = MeasureSpec.getSize(widthMeasureSpec);
        int availableHeight = MeasureSpec.getSize(heightMeasureSpec);

        if (availableWidth > 0 && availableHeight > 0 && aspect > 0) {
            int width = availableWidth;
            int height = Math.round(width / aspect);
            if (height > availableHeight) {
                height = availableHeight;
                width = Math.round(height * aspect);
            }
            int widthSpec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
            int heightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}

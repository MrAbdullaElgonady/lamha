package com.elgonady.lamha;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** مساحة آمنة للشريط العلوي والسفلي: الأزرار مبتلزقش في شريط الحالة ولا شريط التنقّل. */
public final class SystemBars {

    private SystemBars() {
    }

    public static void apply(View root) {
        final View top = root.findViewById(R.id.topBar);
        final View bottom = root.findViewById(R.id.bottomBar);
        if (top == null || bottom == null) {
            return;
        }
        final int topBase = top.getPaddingTop();
        final int bottomBase = bottom.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(top, new OnApplyWindowInsetsListener() {
            @Override
            public WindowInsetsCompat onApplyWindowInsets(View v, WindowInsetsCompat insets) {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(v.getPaddingLeft(), topBase + bars.top, v.getPaddingRight(), v.getPaddingBottom());
                return insets;
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(bottom, new OnApplyWindowInsetsListener() {
            @Override
            public WindowInsetsCompat onApplyWindowInsets(View v, WindowInsetsCompat insets) {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bottomBase + bars.bottom);
                return insets;
            }
        });
        ViewCompat.requestApplyInsets(top);
        ViewCompat.requestApplyInsets(bottom);
    }
}

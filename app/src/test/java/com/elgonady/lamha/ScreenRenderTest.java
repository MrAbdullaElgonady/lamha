package com.elgonady.lamha;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/**
 * بيرسم شاشة الكاميرا فعليًا (Robolectric + Skia) عشان نتأكد إن المعاينة full-bleed
 * مفيش أشرطة سودة، والقياسات صح على مقاسات شاشات مختلفة.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-rEG-ldrtl-w360dp-h800dp-xhdpi")
public class ScreenRenderTest {

    private View render(int w, int h, String name, String filterName, String qualifiers) throws Exception {
        org.robolectric.RuntimeEnvironment.setQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(android.app.Activity.class).create().get();
        activity.setTheme(R.style.Theme_Lamha);
        View root = LayoutInflater.from(activity).inflate(R.layout.activity_main, null);
        AspectRatioLayout box = root.findViewById(R.id.previewBox);
        box.setAspect(0f);
        float d = activity.getResources().getDisplayMetrics().density;

        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);

        TextView fn = root.findViewById(R.id.filterName);
        if (fn != null && filterName != null) {
            fn.setText(filterName);
        }

        // نجهّز شكل الفلاتر زي ما التطبيق بيعمل
        android.widget.LinearLayout row = root.findViewById(R.id.filterRow);
        row.removeAllViews();
        for (int i = 0; i < Filters.ALL.length; i++) {
            TextView chip = new TextView(activity);
            chip.setText(Filters.ALL[i].name);
            chip.setTextSize(12f);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setPadding((int) (12 * d), 0, (int) (12 * d), 0);
            chip.setBackgroundResource(R.drawable.pill_selector);
            chip.setTextColor(androidx.core.content.ContextCompat.getColorStateList(activity, R.color.pill_text));
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, (int) (40 * d));
            lp.setMarginEnd((int) (8 * d));
            chip.setLayoutParams(lp);
            chip.setSelected(i == 4);
            row.addView(chip);
        }
        row.requestLayout();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);

        OverlayView ov = root.findViewById(R.id.overlay);
        if (ov != null) {
            ov.setGridOn(false);
            ov.setLevelOn(false);
        }
        View preview = root.findViewById(R.id.previewBox);
        View top = root.findViewById(R.id.topBar);
        View bottom = root.findViewById(R.id.bottomBar);
        System.out.println("RENDER " + name + " " + w + "x" + h
                + " preview=" + preview.getWidth() + "x" + preview.getHeight()
                + " top=" + top.getHeight() + " bottom=" + bottom.getHeight()
                + " previewBottom=" + preview.getBottom());

        TextView tTimer = root.findViewById(R.id.btnTimer);
        if (tTimer != null) tTimer.setText(activity.getString(R.string.timer_on, MainActivity.arNum(10)));
        TextView tZoom = root.findViewById(R.id.btnZoom);
        if (tZoom != null) tZoom.setText(MainActivity.arNum(String.format(java.util.Locale.US, "%.1f", 1.0f)) + "×");

        SystemBars.apply(root);
        // نحاكي شرائط النظام: ٢٤dp فوق و٢٤dp تحت (شريط تنقّل إيماءات)
        androidx.core.view.WindowInsetsCompat simInsets = new androidx.core.view.WindowInsetsCompat.Builder()
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars(),
                        androidx.core.graphics.Insets.of(0, (int) (24 * d), 0, (int) (24 * d)))
                .build();
        androidx.core.view.ViewCompat.dispatchApplyWindowInsets(root, simInsets);
        // لو الـdispatch مش بيوصل في بيئة الاختبار، بنحاكي نفس تأثير SystemBars.apply
        View tbSim = root.findViewById(R.id.topBar);
        View bbSim = root.findViewById(R.id.bottomBar);
        int insetPx = (int) (24 * d);
        tbSim.setPadding(tbSim.getPaddingLeft(), tbSim.getPaddingTop() + insetPx, tbSim.getPaddingRight(), tbSim.getPaddingBottom());
        bbSim.setPadding(bbSim.getPaddingLeft(), bbSim.getPaddingTop(), bbSim.getPaddingRight(), bbSim.getPaddingBottom() + insetPx);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        root.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        int[] pillIds = {R.id.btnRatio43, R.id.btnRatio169, R.id.btnRatio11, R.id.btnTimer, R.id.btnZoom, R.id.brand};
        for (int id : pillIds) {
            TextView tv = root.findViewById(id);
            if (tv != null) System.out.println("PILL " + id + " text=[" + tv.getText() + "] vis=" + tv.getVisibility() + " w=" + tv.getWidth());
        }
        android.widget.LinearLayout tb = root.findViewById(R.id.topBar);
        StringBuilder sb = new StringBuilder("TOPBAR w=" + tb.getWidth() + " pad=" + tb.getPaddingLeft() + "/" + tb.getPaddingRight() + " :");
        for (int i = 0; i < tb.getChildCount(); i++) {
            View c = tb.getChildAt(i);
            sb.append(" [").append(c.getClass().getSimpleName()).append(" ").append(c.getWidth()).append("]");
        }
        System.out.println(sb);
        int[] pillText = {R.id.btnMode, R.id.btnRatio43, R.id.btnRatio169, R.id.btnRatio11, R.id.btnTimer, R.id.btnZoom};
        for (int id : pillText) {
            TextView tv = root.findViewById(id);
            if (tv != null) {
                tv.setTextColor(0xFFF3F1EC);
                tv.setTypeface(android.graphics.Typeface.DEFAULT);
                tv.setSingleLine(false);
            }
        }
        for (int id : pillText) {
            TextView tv = root.findViewById(id);
            if (tv != null) System.out.println("PILLDIAG id=" + id + " t=[" + tv.getText() + "] size=" + tv.getTextSize()
                    + " color=" + Integer.toHexString(tv.getCurrentTextColor()) + " w=" + tv.getWidth()
                    + " tw=" + tv.getPaint().measureText(tv.getText().toString()) + " vis=" + tv.getVisibility());
        }
        TextView z = root.findViewById(R.id.btnZoom);
        if (z != null) System.out.println("ZOOM text=[" + z.getText() + "]");
        View pvView = root.findViewById(R.id.preview);
        if (pvView != null && pvView.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) pvView.getParent()).removeView(pvView);
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF101014);
        // صورة بديلة مكان الكاميرا (PreviewView مش بيترسم في الاختبار) — center-crop زي الكاميرا
        File photo = new File("/tmp/lw/photo.jpg");
        if (photo.exists()) {
            Bitmap src = android.graphics.BitmapFactory.decodeFile(photo.getAbsolutePath());
            if (src != null) {
                float sc = Math.max((float) preview.getWidth() / src.getWidth(),
                        (float) preview.getHeight() / src.getHeight());
                int dw = Math.round(src.getWidth() * sc), dh = Math.round(src.getHeight() * sc);
                android.graphics.Rect dst = new android.graphics.Rect(
                        (preview.getWidth() - dw) / 2, (preview.getHeight() - dh) / 2,
                        (preview.getWidth() - dw) / 2 + dw, (preview.getHeight() - dh) / 2 + dh);
                canvas.save();
                canvas.clipRect(0, 0, preview.getWidth(), preview.getHeight());
                canvas.drawBitmap(src, null, dst, new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
                canvas.restore();
            }
        }
        root.draw(canvas);

        File out = new File("/tmp/lamha-shots");
        out.mkdirs();
        File f = new File(out, name + ".png");
        FileOutputStream fos = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("WROTE " + f.getAbsolutePath());
        return root;
    }

    @Test
    public void previewIsFullBleed() throws Exception {
        Object[][] sizes = {
                {720, 1600, "ar-rEG-ldrtl-w360dp-h800dp-xhdpi"},
                {1080, 2400, "ar-rEG-ldrtl-w360dp-h800dp-xxxhdpi"},
                {1080, 1920, "ar-rEG-ldrtl-w360dp-h640dp-xxxhdpi"}
        };
        for (Object[] s : sizes) {
            int w = (Integer) s[0], h = (Integer) s[1];
            View root = render(w, h, "camera-" + w + "x" + h, "سينما", (String) s[2]);
            OverlayView ov = root.findViewById(R.id.overlay);
        if (ov != null) {
            ov.setGridOn(false);
            ov.setLevelOn(false);
        }
        View preview = root.findViewById(R.id.previewBox);
            assertTrue("المعاينة لازم تاخد العرض كله", preview.getWidth() == w);
            assertTrue("المعاينة لازم تاخد الارتفاع كله", preview.getHeight() == h);
        }
    }
}

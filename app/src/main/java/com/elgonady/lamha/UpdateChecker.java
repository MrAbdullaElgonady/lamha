package com.elgonady.lamha;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * فحص التحديث: بيتكلم مع elgonady.com مرة واحدة بعد ما التطبيق يفتح.
 * لو مفيش نت أو السيرفر رد بخطأ، بيرجع null وبيسكت خالص — مفيش رسالة خطأ للمستخدم.
 * مفيش أي تتبع ولا إحصائيات، الطلب ده هو كل حاجة.
 */
public class UpdateChecker {

    public interface Callback {
        void onResult(Info info);
    }

    public static class Info {
        public String version;
        public int build;
        public String minSupported;
        public String url;
        public String notes;
        public String digest;
    }

    // مصدر الحقيقة: إصدارات جيت هاب. بنختار أول إصدار تاجه بيبدأ بـ lamha-v
    private static final String RELEASES =
            "https://api.github.com/repos/MrAbdullaElgonady/lamha/releases?per_page=20";
    private static final String TAG_PREFIX = "lamha-v";
    private static final int TIMEOUT_MS = 6000;

    private static final ExecutorService io = Executors.newSingleThreadExecutor();
    private static final Handler ui = new Handler(Looper.getMainLooper());

    /** بينده الـcallback على الـmain thread دايمًا (بقيمة null لو مفيش رد). */
    public static void check(final Callback cb) {
        io.execute(new Runnable() {
            @Override
            public void run() {
                final Info info = fetch();
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(info);
                    }
                });
            }
        });
    }

    private static Info fetch() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(RELEASES);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.setUseCaches(false);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            if (conn.getResponseCode() != 200) {
                return null;
            }
            InputStream in = conn.getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
                if (sb.length() > 16384) break;
            }
            reader.close();
            JSONArray list = new JSONArray(sb.toString());
            for (int i = 0; i < list.length(); i++) {
                JSONObject rel = list.optJSONObject(i);
                if (rel == null) continue;
                String tag = rel.optString("tag_name", "");
                if (!tag.startsWith(TAG_PREFIX) || rel.optBoolean("draft", false)) continue;
                JSONArray assets = rel.optJSONArray("assets");
                if (assets == null || assets.length() == 0) continue;
                JSONObject asset = assets.optJSONObject(0);
                if (asset == null) continue;
                String link = asset.optString("browser_download_url", "");
                if (!allowedHost(link)) continue;
                Info info = new Info();
                info.version = tag.substring(TAG_PREFIX.length());
                info.url = link;
                info.notes = rel.optString("body", "");
                info.digest = asset.optString("digest", "");
                return info;
            }
            return null;
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** لينك التحميل لازم يكون من جيت هاب نفسه */
    private static boolean allowedHost(String link) {
        try {
            java.net.URI u = java.net.URI.create(link);
            if (!"https".equals(u.getScheme())) return false;
            String host = u.getHost();
            if (host == null) return false;
            host = host.toLowerCase();
            return host.equals("github.com") || host.equals("objects.githubusercontent.com")
                    || host.endsWith(".githubusercontent.com");
        } catch (Exception e) {
            return false;
        }
    }

    /** مقارنة إصدارات بالنقط: 1.10 أكبر من 1.9. */
    public static int compare(String a, String b) {
        String[] x = (a == null ? "0" : a).split("\\.");
        String[] y = (b == null ? "0" : b).split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int p = parseInt(x.length > i ? x[i] : "0");
            int q = parseInt(y.length > i ? y[i] : "0");
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}

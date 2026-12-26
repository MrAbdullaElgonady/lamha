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
    /** ملف إصدارات الموقع — بيتقرا الأول، والتحديث منه بس لو فيه بصمة sha256 ولينك من elgonady.com. */
    private static final String SITE = "https://elgonady.com/downloads/lamha-version.json";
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
        Info site = fetchSite();
        if (site != null) return site;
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

    /** ملف إصدارات الموقع الأول: بنقبله بس لو فيه بصمة sha256 ولينك من elgonady.com. */
    private static Info fetchSite() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(SITE + "?t=" + System.currentTimeMillis());
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.setUseCaches(false);
            conn.setRequestProperty("Cache-Control", "no-cache");
            if (conn.getResponseCode() != 200) return null;
            JSONObject root = new JSONObject(readAll(conn.getInputStream()));
            JSONObject android = root.optJSONObject("android");
            if (android == null) return null;
            String link = android.optString("url", "");
            String digest = normSha(android.optString("sha256", ""));
            String version = android.optString("versionName", android.optString("version", "")).trim();
            if (digest == null || version.isEmpty() || !siteHost(link)) return null;
            Info info = new Info();
            info.version = version;
            info.build = android.optInt("versionCode", 0);
            info.url = link;
            info.digest = digest;
            info.notes = "";
            return info;
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** بياخد "sha256:abc…" أو "abc…" وبيرجع ٦٤ حرف hex صغيرة، أو null لو مش صالحة. */
    private static String normSha(String v) {
        if (v == null) return null;
        String s = v.trim().toLowerCase(java.util.Locale.US);
        if (s.startsWith("sha256:")) s = s.substring(7);
        return s.matches("[0-9a-f]{64}") ? s : null;
    }

    private static String readAll(InputStream in) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line);
            if (sb.length() > 16384) break;
        }
        reader.close();
        return sb.toString();
    }

    /** لينك التحديث اللي جاي من ملف الموقع لازم يكون على elgonady.com نفسه — أي دومين تاني يترفض. */
    private static boolean siteHost(String link) {
        try {
            java.net.URI u = java.net.URI.create(link);
            if (!"https".equals(u.getScheme())) return false;
            String host = u.getHost();
            if (host == null) return false;
            host = host.toLowerCase();
            return host.equals("elgonady.com") || host.equals("www.elgonady.com");
        } catch (Exception e) {
            return false;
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
                    || host.endsWith(".githubusercontent.com")
                    || host.equals("elgonady.com") || host.equals("www.elgonady.com");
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

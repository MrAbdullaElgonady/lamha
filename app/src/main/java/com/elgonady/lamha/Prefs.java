package com.elgonady.lamha;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** إعدادات لمحة — محفوظة على الجهاز، مفيش أي اتصال بالشبكة. */
public class Prefs {

    private static final String FILE = "lamha_prefs";
    private static final String KEY_HIGH_RES = "high_res";
    private static final String KEY_DCIM = "save_dcim";
    private static final String KEY_QUALITY = "quality";
    private static final String KEY_SOUND = "shutter_sound";
    private static final String KEY_FAVS = "favorites";
    private static final String KEY_UPD_UNTIL = "upd_until";
    private static final String KEY_UPD_COUNT = "upd_count";

    public static final String ALBUM = "لمحة";

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean isHighRes() {
        return sp.getBoolean(KEY_HIGH_RES, true);
    }

    public void setHighRes(boolean value) {
        sp.edit().putBoolean(KEY_HIGH_RES, value).apply();
    }

    public boolean isDcim() {
        return sp.getBoolean(KEY_DCIM, false);
    }

    public void setDcim(boolean value) {
        sp.edit().putBoolean(KEY_DCIM, value).apply();
    }

    public int getQuality() {
        return sp.getInt(KEY_QUALITY, 95);
    }

    public void setQuality(int value) {
        sp.edit().putInt(KEY_QUALITY, value).apply();
    }

    public boolean isShutterSound() {
        return sp.getBoolean(KEY_SOUND, true);
    }

    public void setShutterSound(boolean value) {
        sp.edit().putBoolean(KEY_SOUND, value).apply();
    }

    /** لحد إمتى التحديث متأجل (ملي ثانية)، صفر = مش متأجل. */
    public long getUpdateDeferUntil() {
        return sp.getLong(KEY_UPD_UNTIL, 0L);
    }

    public void setUpdateDeferUntil(long value) {
        sp.edit().putLong(KEY_UPD_UNTIL, value).apply();
    }

    /** كام مرة المستخدم قال «بعدين» — بعد تلاتة بيظهر تاني مهما كان. */
    public int getUpdateDeferCount() {
        return sp.getInt(KEY_UPD_COUNT, 0);
    }

    public void setUpdateDeferCount(int value) {
        sp.edit().putInt(KEY_UPD_COUNT, value).apply();
    }

    public Set<String> getFavorites() {
        return new HashSet<>(sp.getStringSet(KEY_FAVS, new HashSet<String>()));
    }

    public boolean isFavorite(String id) {
        return sp.getStringSet(KEY_FAVS, new HashSet<String>()).contains(id);
    }

    public void toggleFavorite(String id) {
        Set<String> favs = new HashSet<>(sp.getStringSet(KEY_FAVS, new HashSet<String>()));
        if (!favs.remove(id)) {
            favs.add(id);
        }
        sp.edit().putStringSet(KEY_FAVS, favs).apply();
    }
}

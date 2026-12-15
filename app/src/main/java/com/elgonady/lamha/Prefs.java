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

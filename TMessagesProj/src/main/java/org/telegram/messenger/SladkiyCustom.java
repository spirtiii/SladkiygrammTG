package org.telegram.messenger;

import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.ui.ActionBar.Theme;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** SladkiyGram: мелкая кастомизация — шапка, поле ввода, время, удалённые, размер текста, живой фон. */
public class SladkiyCustom {

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", 0);
    }

    private static int idx(String key, int def, int max) {
        return Math.max(0, Math.min(max, prefs().getInt(key, def)));
    }

    public static void setInt(String key, int v) {
        prefs().edit().putInt(key, v).apply();
        cacheVersion++;
    }

    public static void setBool(String key, boolean v) {
        prefs().edit().putBoolean(key, v).apply();
        cacheVersion++;
    }

    public static void setString(String key, String v) {
        prefs().edit().putString(key, v == null ? "" : v).apply();
        cacheVersion++;
    }

    public static int cacheVersion;

    // ---- шапка ----
    public static final String[] LOGO_COLOR_NAMES = {"Как в теме", "🍭 Розово-фиолетовый", "🌅 Закат", "🌊 Море", "🌈 Радуга"};
    public static final int[][] LOGO_COLORS = {
            null,
            {0xFFFF7EB3, 0xFFB57BFF},
            {0xFFFFB347, 0xFFFF5E62},
            {0xFF43E8D8, 0xFF4A7BFF},
            {0xFFFF5E62, 0xFFFFD452, 0xFF4ADE80, 0xFF4A9BFF, 0xFFB57BFF},
    };

    public static String headerTitle() {
        String t = prefs().getString("headerTitle", "");
        return TextUtils.isEmpty(t) ? "SladkiyGram" : t;
    }

    public static int logoColor() {
        return idx("logoColor", 1, LOGO_COLOR_NAMES.length - 1);
    }

    // ---- поле ввода ----
    public static String inputHint(String original) {
        if (ApplicationLoader.applicationContext == null) return original;
        String t = prefs().getString("inputHint", "");
        return TextUtils.isEmpty(t) ? original : t;
    }

    // ---- время ----
    private static SimpleDateFormat secFormat;

    public static boolean timeSeconds() {
        return ApplicationLoader.applicationContext != null && prefs().getBoolean("timeSeconds", false);
    }

    public static String formatTime(long ms) {
        if (secFormat == null) secFormat = new SimpleDateFormat("HH:mm:ss", Locale.US);
        return secFormat.format(new Date(ms));
    }

    // ---- удалённые ----
    public static final String[] DELETED_ALPHA_NAMES = {"Едва видно (25%)", "Сильно (40%)", "Средне (55%)", "Слегка (75%)"};
    private static final float[] DELETED_ALPHA = {0.25f, 0.4f, 0.55f, 0.75f};
    public static final String[] DELETED_LABEL_NAMES = {"🗑 удалено", "удалено", "🗑", "❌ удалено"};

    public static float deletedAlpha() {
        return DELETED_ALPHA[idx("deletedAlpha", 1, 3)];
    }

    public static String deletedLabel() {
        return DELETED_LABEL_NAMES[idx("deletedLabel", 0, 3)] + " · ";
    }

    // ---- размер текста ----
    public static final int[] TEXT_SIZES = {12, 14, 16, 18, 20, 22, 24};
    public static final String[] TEXT_SIZE_NAMES = {"Крошечный (12)", "Маленький (14)", "Обычный (16)", "Средний (18)", "Большой (20)", "Огромный (22)", "Гигантский (24)"};

    public static int textSizeIndex() {
        int best = 2;
        for (int i = 0; i < TEXT_SIZES.length; i++) {
            if (Math.abs(TEXT_SIZES[i] - SharedConfig.fontSize) < Math.abs(TEXT_SIZES[best] - SharedConfig.fontSize)) best = i;
        }
        return best;
    }

    public static void setTextSize(int index) {
        SharedConfig.fontSize = TEXT_SIZES[index];
        SharedConfig.fontSizeIsDefault = false;
        ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", 0).edit()
                .putInt("fons_size", SharedConfig.fontSize).apply();
        Theme.createCommonMessageResources();
    }

    // ---- живой фон ----
    public static final String[] DENSITY_NAMES = {"Мало", "Средне", "Много", "Очень много"};
    private static final int[] DENSITY = {8, 18, 32, 50};
    public static final String[] PSPEED_NAMES = {"Медленно", "Обычно", "Быстро"};
    private static final float[] PSPEED = {0.5f, 1f, 1.8f};

    public static int particleCount() {
        return DENSITY[idx("pDensity", 1, 3)];
    }

    public static float particleSpeed() {
        return PSPEED[idx("pSpeed", 1, 2)];
    }

    public static int densityIndex() {
        return idx("pDensity", 1, 3);
    }

    public static int pspeedIndex() {
        return idx("pSpeed", 1, 2);
    }

    public static int deletedAlphaIndex() {
        return idx("deletedAlpha", 1, 3);
    }

    public static int deletedLabelIndex() {
        return idx("deletedLabel", 0, 3);
    }
}

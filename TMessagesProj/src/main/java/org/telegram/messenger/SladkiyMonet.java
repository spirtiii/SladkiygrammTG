package org.telegram.messenger;

import android.app.Activity;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseIntArray;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;

/**
 * SladkiyGram 6.3: тема Material You. Цвета берутся из палитры обоев телефона
 * (Android 12+: system_accent/system_neutral; Android 8.1–11: основной цвет обоев).
 * Светлая или тёмная — как в системе. Когда обои или режим системы меняются,
 * тема плавно переключается анимацией «раскрытия».
 */
public class SladkiyMonet {

    public static final int DAY_ID = 73, NIGHT_ID = 74;
    private static final String KEY_HASH = "monetHash";

    private static boolean listening;

    public static boolean isMonetId(int id) {
        return id == DAY_ID || id == NIGHT_ID;
    }

    public static boolean active() {
        return isMonetId(SladkiyThemes.currentId());
    }

    public static boolean supported() {
        return Build.VERSION.SDK_INT >= 27;
    }

    private static boolean systemDark(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Палитра: [accent, out, bg, bg1, bg2, bg3, header, in]. */
    static int[] palette(Context ctx, boolean night) {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                if (night) {
                    return new int[]{
                            c(ctx, android.R.color.system_accent1_200),
                            c(ctx, android.R.color.system_accent1_700),
                            c(ctx, android.R.color.system_neutral1_900),
                            c(ctx, android.R.color.system_accent2_900),
                            c(ctx, android.R.color.system_neutral2_900),
                            c(ctx, android.R.color.system_accent3_900),
                            c(ctx, android.R.color.system_neutral1_800),
                            c(ctx, android.R.color.system_neutral2_800),
                    };
                } else {
                    return new int[]{
                            c(ctx, android.R.color.system_accent1_600),
                            c(ctx, android.R.color.system_accent1_100),
                            c(ctx, android.R.color.system_neutral1_50),
                            c(ctx, android.R.color.system_accent2_50),
                            c(ctx, android.R.color.system_accent1_50),
                            c(ctx, android.R.color.system_accent3_50),
                            c(ctx, android.R.color.system_accent1_600),
                            c(ctx, android.R.color.system_neutral1_10),
                    };
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
        int seed = 0xFF8B5CF6;
        if (Build.VERSION.SDK_INT >= 27) {
            try {
                WallpaperColors wc = WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                if (wc != null) seed = wc.getPrimaryColor().toArgb() | 0xFF000000;
            } catch (Throwable ignore) {
            }
        }
        return fromSeed(seed, night);
    }

    private static int c(Context ctx, int res) {
        return ctx.getColor(res);
    }

    private static int hsv(float h, float s, float v) {
        return Color.HSVToColor(new float[]{h, Math.max(0, Math.min(1, s)), Math.max(0, Math.min(1, v))});
    }

    private static int[] fromSeed(int seed, boolean night) {
        float[] h = new float[3];
        Color.colorToHSV(seed, h);
        float hue = h[0], s = Math.max(0.35f, h[1]);
        if (night) {
            return new int[]{hsv(hue, s * 0.45f, 0.95f), hsv(hue, s * 0.7f, 0.45f), hsv(hue, 0.25f, 0.09f),
                    hsv(hue + 20, 0.35f, 0.14f), hsv(hue, 0.2f, 0.11f), hsv(hue - 20, 0.35f, 0.13f),
                    hsv(hue, 0.2f, 0.15f), hsv(hue, 0.15f, 0.2f)};
        }
        return new int[]{hsv(hue, s * 0.9f, 0.65f), hsv(hue, 0.18f, 1f), hsv(hue, 0.04f, 0.99f),
                hsv(hue + 20, 0.1f, 0.98f), hsv(hue, 0.08f, 0.97f), hsv(hue - 20, 0.1f, 0.98f),
                hsv(hue, s * 0.9f, 0.65f), 0xFFFFFFFF};
    }

    /** Добавить акценты Material You к встроенным Day/Night (из SladkiyThemes.addTo). */
    public static void addAccent(Theme.ThemeInfo info, boolean night) {
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null || !supported()) return;
        int[] p = palette(ctx, night);
        info.addSladkiyAccent(night ? NIGHT_ID : DAY_ID, p[0], p[1], p[1], p[1], p[1], p[2], p[3], p[4], p[5]);
    }

    /** Из Theme.ThemeAccent.fillAccentColors: шапка и входящие пузыри в цвет палитры. */
    public static void applyOverrides(int accentId, SparseIntArray colors) {
        if (!isMonetId(accentId)) return;
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) return;
        boolean night = accentId == NIGHT_ID;
        int[] p = palette(ctx, night);
        int header = p[6], in = p[7], out = p[1];
        int headerText = light(header) ? 0xFF1B1B1F : 0xFFFFFFFF;
        colors.put(Theme.key_actionBarDefault, header);
        colors.put(Theme.key_actionBarDefaultIcon, headerText);
        colors.put(Theme.key_actionBarDefaultTitle, headerText);
        colors.put(Theme.key_actionBarDefaultSubtitle, (headerText & 0x00FFFFFF) | 0xB0000000);
        colors.put(Theme.key_chat_inBubble, in);
        colors.put(Theme.key_chat_messageTextIn, light(in) ? 0xFF1B1B1F : 0xFFFFFFFF);
        colors.put(Theme.key_chat_messageTextOut, light(out) ? 0xFF1B1B1F : 0xFFFFFFFF);
    }

    private static boolean light(int c) {
        return (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000 > 150;
    }

    private static String hash(Context ctx, boolean night) {
        int[] p = palette(ctx, night);
        StringBuilder sb = new StringBuilder(night ? "n" : "d");
        for (int v : p) sb.append(Integer.toHexString(v));
        return sb.toString();
    }

    /** Включить тему Material You (из настроек). */
    public static void apply(View from) {
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) return;
        boolean night = systemDark(ctx);
        switchTo(ctx, night, from);
    }

    private static void switchTo(Context ctx, boolean night, View from) {
        Theme.ThemeInfo info = Theme.getTheme(night ? "Night" : "Day");
        if (info == null) return;
        int id = night ? NIGHT_ID : DAY_ID;
        Theme.ThemeAccent a = info.themeAccentsMap.get(id);
        if (a == null) {
            addAccent(info, night);
            a = info.themeAccentsMap.get(id);
            if (a == null) return;
        }
        int[] p = palette(ctx, night);
        a.accentColor = p[0];
        a.myMessagesAccentColor = p[1];
        a.myMessagesGradientAccentColor1 = p[1];
        a.myMessagesGradientAccentColor2 = p[1];
        a.myMessagesGradientAccentColor3 = p[1];
        a.backgroundOverrideColor = p[2];
        a.backgroundGradientOverrideColor1 = p[3];
        a.backgroundGradientOverrideColor2 = p[4];
        a.backgroundGradientOverrideColor3 = p[5];
        info.setCurrentAccentId(id);
        Theme.saveThemeAccents(info, true, false, true, false);
        Theme.switchThemeWithReveal(info, false, id, from);
        MessagesController.getGlobalMainSettings().edit().putInt("sladkiy_theme", id).apply();
        SladkiyFeatures.prefs().edit().putString(KEY_HASH, hash(ctx, night)).apply();
    }

    /** Из LaunchActivity.onResume: если обои или ночной режим поменялись — плавно обновить тему. */
    public static void onResume(Activity activity) {
        try {
            if (!active() || activity == null) return;
            listen(activity);
            AndroidUtilities.runOnUIThread(() -> refresh(activity), 350);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private static void refresh(Activity activity) {
        if (!active() || activity.isFinishing()) return;
        Context ctx = ApplicationLoader.applicationContext;
        boolean night = systemDark(activity);
        String h = hash(ctx, night);
        if (h.equals(SladkiyFeatures.prefs().getString(KEY_HASH, ""))) return;
        switchTo(ctx, night, null);
    }

    private static void listen(Activity activity) {
        if (listening || Build.VERSION.SDK_INT < 27) return;
        listening = true;
        try {
            WallpaperManager.getInstance(activity.getApplicationContext()).addOnColorsChangedListener(
                    (colors, which) -> {
                        if ((which & WallpaperManager.FLAG_SYSTEM) == 0) return;
                        // системе нужно чуть времени, чтобы обновить палитру
                        AndroidUtilities.runOnUIThread(() -> {
                            Activity a = org.telegram.ui.LaunchActivity.instance;
                            if (a != null) refresh(a);
                        }, 1500);
                    }, new Handler(Looper.getMainLooper()));
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }
}

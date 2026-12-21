package org.telegram.messenger;

import android.view.View;

import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram: набор сладких тем — только в SladkiyGram. */
public class SladkiyThemes {

    public static class Sweet {
        public final int id;
        public final String name;
        public final String emoji;
        public final boolean dark;
        final int accent, out1, out2, out3, out4, bg, bg1, bg2, bg3;

        Sweet(int id, String emoji, String name, boolean dark, int accent, int out1, int out2, int out3, int out4,
              int bg, int bg1, int bg2, int bg3) {
            this.id = id;
            this.emoji = emoji;
            this.name = name;
            this.dark = dark;
            this.accent = accent;
            this.out1 = out1;
            this.out2 = out2;
            this.out3 = out3;
            this.out4 = out4;
            this.bg = bg;
            this.bg1 = bg1;
            this.bg2 = bg2;
            this.bg3 = bg3;
        }

        public int previewColor() {
            return out2;
        }
    }

    public static final Sweet[] ALL = {
            // тёмные — как в старом SladkiyGram
            new Sweet(61, "🌌", "Космос", true, 0xFFD946EF, 0xFF7B2FF7, 0xFFD946EF, 0xFF9333EA, 0xFF6D28D9,
                    0xFF0F0C29, 0xFF302B63, 0xFF24243E, 0xFF1A1440),
            new Sweet(62, "🌇", "Закат", true, 0xFFFF7E5F, 0xFFFF5E62, 0xFFFF9966, 0xFFC2416B, 0xFF9A366B,
                    0xFF2A0F1C, 0xFF5A1F35, 0xFF3B1530, 0xFF1E0B16),
            new Sweet(63, "🖤", "Тёмная", true, 0xFF4FACFE, 0xFF2B5876, 0xFF4FACFE, 0xFF3A7BD5, 0xFF2B5876,
                    0xFF232526, 0xFF414345, 0xFF2C2E30, 0xFF1B1C1D),
            new Sweet(64, "🫐", "Черника", true, 0xFFA78BFA, 0xFF5B21B6, 0xFF7C3AED, 0xFF6D28D9, 0xFF4C1D95,
                    0xFF120A24, 0xFF1F1240, 0xFF160D2E, 0xFF0C0718),
            new Sweet(65, "💜", "Неон", true, 0xFF00F5D4, 0xFFF15BB5, 0xFF9B5DE5, 0xFF00BBF9, 0xFFF15BB5,
                    0xFF0B0B1A, 0xFF15112E, 0xFF0E1A2B, 0xFF08080F),
            // светлые
            new Sweet(66, "☁️", "Светлая", false, 0xFF007BFF, 0xFFCFE3FF, 0xFFB3D4FF, 0xFFD8E9FF, 0xFFC2DCFF,
                    0xFFE0EAFC, 0xFFCFDEF3, 0xFFE8F0FE, 0xFFD6E4F5),
            new Sweet(67, "🍬", "Конфетка", false, 0xFFFF4FA3, 0xFFFFD1E8, 0xFFFFB3D9, 0xFFFFC6E2, 0xFFFFBEDD,
                    0xFFFFE4F1, 0xFFFFD6E8, 0xFFFBE0FF, 0xFFFFEEF6),
            new Sweet(68, "🍮", "Карамель", false, 0xFFD4843E, 0xFFFFE0B8, 0xFFFFD199, 0xFFFFE6C4, 0xFFFFD9A8,
                    0xFFFFF1DC, 0xFFFFE2C2, 0xFFFFECD1, 0xFFFBE3C8),
            new Sweet(69, "🌿", "Мята", false, 0xFF1FBF8F, 0xFFC9F5E6, 0xFFB0EED9, 0xFFD3F7EB, 0xFFBDF0DF,
                    0xFFE3FBF3, 0xFFD1F5EA, 0xFFE9FFF7, 0xFFCDF0E3),
            new Sweet(70, "🍑", "Персик", false, 0xFFFF8A65, 0xFFFFD8C8, 0xFFFFC4AE, 0xFFFFDCCF, 0xFFFFCDB8,
                    0xFFFFF0E8, 0xFFFFE0D2, 0xFFFFF3EC, 0xFFFFE6DA),
    };

    /** Вызывается из Theme.java при создании встроенных тем Day и Night. */
    public static void addTo(Theme.ThemeInfo info) {
        if (info == null || info.assetName == null) return;
        boolean night = "night.attheme".equals(info.assetName);
        boolean day = "day.attheme".equals(info.assetName);
        if (!night && !day) return;
        for (Sweet s : ALL) {
            if (s.dark == night) {
                info.addSladkiyAccent(s.id, s.accent, s.out1, s.out2, s.out3, s.out4, s.bg, s.bg1, s.bg2, s.bg3);
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) materialAccent(info, night);
        SladkiyFeatures.addCustomAccent(info, night); // 🎨 «Своя» тема из конструктора
    }

    /** Включить тему с красивой анимацией «раскрытия» из точки нажатия. */
    private static void materialAccent(Theme.ThemeInfo info, boolean night) {
        android.content.Context c = ApplicationLoader.applicationContext;
        if (c == null || android.os.Build.VERSION.SDK_INT < 31) return;
        int id = night ? 74 : 73;
        int accent = c.getColor(night ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
        int out = c.getColor(night ? android.R.color.system_accent1_700 : android.R.color.system_accent1_100);
        int out2 = c.getColor(night ? android.R.color.system_accent2_700 : android.R.color.system_accent2_100);
        int bg = c.getColor(night ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_50);
        int bg2 = c.getColor(night ? android.R.color.system_neutral2_800 : android.R.color.system_neutral2_100);
        int bg3 = c.getColor(night ? android.R.color.system_accent2_900 : android.R.color.system_accent2_50);
        Theme.ThemeAccent a = info.themeAccentsMap.get(id);
        if (a == null) {
            info.addSladkiyAccent(id, accent, out, out2, out, out2, bg, bg2, bg3, bg);
        } else {
            a.accentColor = accent;
            a.myMessagesAccentColor = a.myMessagesGradientAccentColor2 = out;
            a.myMessagesGradientAccentColor1 = a.myMessagesGradientAccentColor3 = out2;
            a.backgroundOverrideColor = a.backgroundGradientOverrideColor3 = bg;
            a.backgroundGradientOverrideColor1 = bg2;
            a.backgroundGradientOverrideColor2 = bg3;
        }
    }

    public static boolean materialEnabled() {
        return android.os.Build.VERSION.SDK_INT >= 31 && (currentId() == 73 || currentId() == 74);
    }

    public static void toggleMaterial(View from) {
        if (materialEnabled()) {
            int previous = MessagesController.getGlobalMainSettings().getInt("sgBeforeMaterial", 0);
            if (previous == SladkiyFeatures.THEME_DAY_ID || previous == SladkiyFeatures.THEME_NIGHT_ID) {
                SladkiyFeatures.applyCustomTheme(from);
                return;
            }
            for (Sweet s : ALL) if (s.id == previous) { apply(s, from); return; }
            apply(Theme.isCurrentThemeDark() ? ALL[0] : ALL[5], from);
        } else {
            MessagesController.getGlobalMainSettings().edit().putInt("sgBeforeMaterial", currentId()).putInt("sladkiy_theme", 73).apply();
            refreshMaterial(from, true);
        }
    }

    public static void refreshMaterial(View view, boolean force) {
        if (!materialEnabled() || android.os.Build.VERSION.SDK_INT < 31) return;
        android.content.Context c = ApplicationLoader.applicationContext;
        boolean night = (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int id = night ? 74 : 73;
        Theme.ThemeInfo info = Theme.getTheme(night ? "Night" : "Day");
        if (info == null) return;
        int palette = java.util.Arrays.hashCode(new int[]{c.getColor(android.R.color.system_accent1_600),
                c.getColor(android.R.color.system_accent2_100), c.getColor(android.R.color.system_neutral1_900), id});
        android.content.SharedPreferences prefs = MessagesController.getGlobalMainSettings();
        if (!force && prefs.getInt("sgPalette", 0) == palette && info.currentAccentId == id && Theme.getActiveTheme() == info) return;
        materialAccent(info, night);
        info.setCurrentAccentId(id);
        prefs.edit().putInt("sgPalette", palette).putInt("sladkiy_theme", id).apply();
        Theme.saveThemeAccents(info, true, false, true, false);
        Theme.switchThemeWithReveal(info, false, id, view);
    }

    public static void apply(Sweet s, View from) {
        Theme.ThemeInfo info = Theme.getTheme(s.dark ? "Night" : "Day");
        if (info == null) return;
        info.setCurrentAccentId(s.id);
        Theme.saveThemeAccents(info, true, false, true, false);
        Theme.switchThemeWithReveal(info, false, s.id, from);
        MessagesController.getGlobalMainSettings().edit().putInt("sladkiy_theme", s.id).apply();
    }

    public static int currentId() {
        return MessagesController.getGlobalMainSettings().getInt("sladkiy_theme", 0);
    }

    /** Название включённой сладкой темы для подписи в настройках. */
    public static String currentName() {
        if (materialEnabled()) return "Material You";
        int id = currentId();
        if (id == SladkiyFeatures.THEME_DAY_ID || id == SladkiyFeatures.THEME_NIGHT_ID) return "своя тема";
        for (Sweet st : ALL) {
            if (st.id == id) return st.name;
        }
        return "темы, шрифт, аватарки";
    }
}

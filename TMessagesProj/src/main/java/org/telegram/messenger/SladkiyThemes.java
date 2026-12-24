package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.SparseIntArray;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.LaunchActivity;

import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.util.Set;

/**
 * SladkiyGram: сладкие темы. У каждой свой рисованный фон (assets/sladkiy_themes) и своя палитра для всего приложения.
 * Рисунки и цвета живут в sladkiy/art: themes.json — палитры, art.js и more.js — картины, check.py — проверка контраста.
 */
public class SladkiyThemes {

    public static class Sweet {
        public final int id;
        /** Имя файлов с рисунком. */
        public final String art;
        public final String name;
        public final boolean dark;
        /** Акцент для текста и линий; out1 и out2 — свои пузыри, out1 ещё и заливка кнопок под белым текстом. */
        public final int accent, out1, out2, outSub, in;
        final int bg, bar, hover, line, text, sub;

        Sweet(int id, String art, String name, boolean dark, int accent, int out1, int out2, int outSub, int in,
              int bg, int bar, int hover, int line, int text, int sub) {
            this.id = id;
            this.art = art;
            this.name = name;
            this.dark = dark;
            this.accent = accent;
            this.out1 = out1;
            this.out2 = out2;
            this.outSub = outSub;
            this.in = in;
            this.bg = bg;
            this.bar = bar;
            this.hover = hover;
            this.line = line;
            this.text = text;
            this.sub = sub;
        }
    }

    /** Сезонная тема: в выборе стоит отдельной широкой карточкой, при отправке летят мандарины и снежинки. */
    public static final Sweet NEW_YEAR = new Sweet(75, "newyear", "Новый год", true, 0xFFFFCB52, 0xFFCB3143, 0xFF961F38, 0xFFFFD6D3, 0xFF10363A,
            0xFF06181B, 0xFF0B2427, 0xFF16393D, 0xFF1C4246, 0xFFF0F8F4, 0xFF8FB0AB);

    public static final Sweet[] ALL = {
            NEW_YEAR,
            new Sweet(61, "space", "Космос", true, 0xFFB79BFF, 0xFF7C4FD0, 0xFF5A3BB8, 0xFFD9CBFF, 0xFF272054,
                    0xFF0F0C27, 0xFF171334, 0xFF241E4C, 0xFF2B2556, 0xFFF3EFFF, 0xFFA39BC9),
            new Sweet(62, "sunset", "Закат", true, 0xFFFF9D63, 0xFFC4503F, 0xFFA23A5C, 0xFFFFD9CC, 0xFF3B1A3A,
                    0xFF200E25, 0xFF2B1330, 0xFF45203F, 0xFF4A2446, 0xFFFFF1EA, 0xFFC49FB0),
            new Sweet(63, "dark", "Шоколад", true, 0xFFE6AB66, 0xFF99612F, 0xFF7D4A29, 0xFFF6DCC2, 0xFF1C100B,
                    0xFF1B110D, 0xFF271913, 0xFF422B20, 0xFF432D22, 0xFFF8EDE3, 0xFFB99C88),
            new Sweet(64, "blueberry", "Черника", true, 0xFF93ABFF, 0xFF4A66CC, 0xFF374DB0, 0xFFD2DBFF, 0xFF202C64,
                    0xFF0C1130, 0xFF131A42, 0xFF212D63, 0xFF25316A, 0xFFEEF2FF, 0xFF95A2D2),
            new Sweet(65, "neon", "Неон", true, 0xFF22DDD6, 0xFFC22277, 0xFF8A2BB0, 0xFFFFD3EC, 0xFF2F2449,
                    0xFF0E0A17, 0xFF181124, 0xFF2B2042, 0xFF30234A, 0xFFF5EFFC, 0xFFA295BA),
            new Sweet(66, "light", "Облака", false, 0xFF1F6FD0, 0xFF2974D2, 0xFF1B5FB8, 0xFFD6E8FF, 0xFFFFFFFF,
                    0xFFFFFFFF, 0xFFF0F7FF, 0xFFE4F0FD, 0xFFD5E5F5, 0xFF13293F, 0xFF58708A),
            new Sweet(67, "candy", "Конфетка", false, 0xFFCB2771, 0xFFD02D78, 0xFFB01F61, 0xFFFFD9E9, 0xFFFFFFFF,
                    0xFFFFFAFC, 0xFFFFF0F6, 0xFFFFE3EE, 0xFFF8D3E2, 0xFF3F1229, 0xFF8F5F77),
            new Sweet(68, "caramel", "Карамель", false, 0xFFA85A12, 0xFFAB5F17, 0xFF8F4D0E, 0xFFFFE8CB, 0xFFFFFFFF,
                    0xFFFFFCF6, 0xFFFFF4E2, 0xFFFFEBCD, 0xFFF3DFBD, 0xFF3E2510, 0xFF86694A),
            new Sweet(69, "mint", "Мята", false, 0xFF127A4E, 0xFF177F52, 0xFF0F6841, 0xFFCFF4E0, 0xFFFFFFFF,
                    0xFFFAFFFC, 0xFFECFAF1, 0xFFDAF4E4, 0xFFCDEADB, 0xFF12382A, 0xFF4F7562),
            new Sweet(70, "peach", "Персик", false, 0xFFC24425, 0xFFC84A2A, 0xFFA9381C, 0xFFFFDFD3, 0xFFFFFFFF,
                    0xFFFFFCFA, 0xFFFFF2EA, 0xFFFFE6D9, 0xFFF6D9CA, 0xFF44200F, 0xFF8A6554),
            new Sweet(76, "sakura", "Сакура", false, 0xFFA83A66, 0xFFB04A74, 0xFF8F3A68, 0xFFFFDCE9, 0xFFFFFFFF,
                    0xFFFFFBFD, 0xFFF8F1FA, 0xFFF1E4F4, 0xFFE6D6EA, 0xFF3A1F38, 0xFF7C6480),
            new Sweet(77, "ocean", "Океан", true, 0xFF5FDCEA, 0xFF0D7F98, 0xFF0F5F93, 0xFFC9F3FB, 0xFF0B3A55,
                    0xFF041A2B, 0xFF07263C, 0xFF0F3B56, 0xFF114460, 0xFFEBFAFF, 0xFF86B3C8),
            new Sweet(78, "halloween", "Хэллоуин", true, 0xFFFF9F45, 0xFFC2500F, 0xFF8A2F5A, 0xFFFFDCC2, 0xFF311A44,
                    0xFF130A1D, 0xFF1D102B, 0xFF321C46, 0xFF3A2350, 0xFFF8EFFC, 0xFFAE95BF),
            new Sweet(79, "aurora", "Северное сияние", true, 0xFF6FF0B6, 0xFF177C6C, 0xFF3B55A8, 0xFFD0F5EA, 0xFF12344A,
                    0xFF061423, 0xFF0A1E32, 0xFF15364E, 0xFF1A3F58, 0xFFECFAF8, 0xFF8BB0BD),
            new Sweet(80, "rain", "Дождливый город", true, 0xFFFFBE73, 0xFF45689A, 0xFF3D4F86, 0xFFDBE7FB, 0xFF24324A,
                    0xFF0E1522, 0xFF151F30, 0xFF263550, 0xFF2A3A56, 0xFFEFF4FC, 0xFF95A6C0),
            new Sweet(81, "strawberry", "Клубника", false, 0xFFC5202F, 0xFFCC2B3A, 0xFFA81D31, 0xFFFFDCDC, 0xFFFFFFFF,
                    0xFFFFFBFA, 0xFFFFF1F0, 0xFFFFE4E2, 0xFFF6D4D3, 0xFF41141A, 0xFF875C60),
            new Sweet(82, "autumn", "Осенний лес", false, 0xFFA2421A, 0xFFAB4A1C, 0xFF7F3A22, 0xFFFFE2CC, 0xFFFFFFFF,
                    0xFFFFFDF8, 0xFFFBF3E6, 0xFFF5E7D0, 0xFFE9D8BC, 0xFF38220F, 0xFF7D6449),
            new Sweet(83, "watermelon", "Арбуз", false, 0xFF14703C, 0xFFD23350, 0xFFAD1F42, 0xFFFFDFE3, 0xFFFFFFFF,
                    0xFFF8FEFB, 0xFFE9F8F2, 0xFFD6F1E6, 0xFFC6E6DA, 0xFF10352A, 0xFF4A7265),
            new Sweet(84, "lavender", "Лаванда", false, 0xFF6A3FB4, 0xFF7A52C2, 0xFF5F3BA3, 0xFFEBE0FF, 0xFFFFFFFF,
                    0xFFFDFBFF, 0xFFF5EFFD, 0xFFEBE0FA, 0xFFDFD0F2, 0xFF2A1B47, 0xFF6C5E8D),
            new Sweet(85, "cotton", "Сладкая вата", false, 0xFF3A5FC0, 0xFFC23A88, 0xFF8448BC, 0xFFFFE2F3, 0xFFFFFFFF,
                    0xFFFFFBFE, 0xFFFBF1FA, 0xFFF5E4F5, 0xFFEBD6EC, 0xFF371B40, 0xFF7A5F87),
            new Sweet(86, "matcha", "Матча", false, 0xFF546D18, 0xFF617D28, 0xFF48641F, 0xFFEFF7D5, 0xFFFFFFFF,
                    0xFFFEFDF6, 0xFFF6F4E2, 0xFFEBEBCC, 0xFFDFE0BB, 0xFF2B3212, 0xFF696E47),
            new Sweet(87, "tokyo", "Ночной Токио", true, 0xFFFF907B, 0xFFC23A56, 0xFF6A34A0, 0xFFFFE0E6, 0xFF2A1A4A,
                    0xFF0B0920, 0xFF140F2E, 0xFF2A1E50, 0xFF32265A, 0xFFF7EFFC, 0xFFAB9ECB),
            new Sweet(88, "desert", "Звёздная пустыня", true, 0xFFF4C27A, 0xFFA85A2E, 0xFF7C3F52, 0xFFFFE6CD, 0xFF2C2347,
                    0xFF0C0D22, 0xFF15152F, 0xFF2A2548, 0xFF332C52, 0xFFFAF2EA, 0xFFAEA3C0),
            new Sweet(89, "park", "Парк аттракционов", true, 0xFFFFCF5C, 0xFF2270B4, 0xFF8A3A9E, 0xFFDCECFF, 0xFF14304C,
                    0xFF07131F, 0xFF0D1E30, 0xFF1A3550, 0xFF1F3A56, 0xFFF2F7FC, 0xFF95ADC6),
            new Sweet(90, "jungle", "Джунгли", true, 0xFFC6E35A, 0xFF2A7A35, 0xFF0F6456, 0xFFE0F6CC, 0xFF143A28,
                    0xFF06170F, 0xFF0C2217, 0xFF1C402D, 0xFF214833, 0xFFF0FAEE, 0xFF9CC0A6),
            new Sweet(91, "cafe", "Кофейня", false, 0xFF7F4A28, 0xFF875334, 0xFF5E3A28, 0xFFFFEEDD, 0xFFFFFFFF,
                    0xFFFFFDFA, 0xFFF8F0E6, 0xFFEFE2D2, 0xFFE6D6C4, 0xFF33211A, 0xFF7A6152),
            new Sweet(92, "pixel", "Пиксельная игра", true, 0xFF9CF06A, 0xFFC0452F, 0xFFA02D68, 0xFFFFE3DA, 0xFF2A2358,
                    0xFF130F2C, 0xFF1B1640, 0xFF322A66, 0xFF372E6C, 0xFFF6F1FF, 0xFFABA2D2),
            new Sweet(93, "castle", "Замок в облаках", false, 0xFF3F55B8, 0xFF3F5BC4, 0xFF6A49B8, 0xFFE6EAFF, 0xFFFFFFFF,
                    0xFFFFFDF9, 0xFFFBF5EA, 0xFFF1E7D6, 0xFFE8DCC8, 0xFF262348, 0xFF69658A),
    };

    /** Вызывается из Theme.java при создании встроенных тем Day и Night. */
    public static void addTo(Theme.ThemeInfo info) {
        if (info == null || info.assetName == null) return;
        boolean night = "night.attheme".equals(info.assetName);
        boolean day = "day.attheme".equals(info.assetName);
        if (!night && !day) return;
        for (Sweet s : ALL) {
            if (s.dark == night) {
                info.addSladkiyAccent(s.id, s.accent, s.out1, s.out2, 0, 0, s.bg, s.hover, s.bar, s.line);
            }
        }
        SladkiyFeatures.addCustomAccent(info, night); // «Своя» тема из конструктора
        SladkiyMonet.addAccent(info, night); // Material You
    }

    /** Включить тему с красивой анимацией «раскрытия» из точки нажатия. */
    public static void apply(Sweet s, View from) {
        switchTo(s.id, from);
    }

    private static final String KEY = "sladkiy_theme", KEY_KEPT = "sladkiy_theme_kept", KEY_RETURN = "sladkiy_theme_return";
    private static final int FIRST = 61, LAST = 93; // 71–74 — своя тема и Material You

    /** Номер нашей темы, которая сейчас на экране, 0 — стандартная тема Telegram. */
    public static int currentId() {
        Theme.ThemeInfo now = Theme.getActiveTheme();
        return ours(now) ? now.currentAccentId : 0;
    }

    private static boolean ours(Theme.ThemeInfo info) {
        return info != null && ("day.attheme".equals(info.assetName) || "night.attheme".equals(info.assetName))
                && info.currentAccentId >= FIRST && info.currentAccentId <= LAST;
    }

    private static Theme.ThemeInfo home(int id) {
        Sweet s = byId(id);
        return Theme.getTheme(s != null ? s.dark ? "Night" : "Day" : id == SladkiyFeatures.THEME_NIGHT_ID || id == SladkiyMonet.NIGHT_ID ? "Night" : "Day");
    }

    /** Общий путь для сладких тем, своей и Material You. */
    static void switchTo(int id, View from) {
        Theme.ThemeInfo info = home(id);
        if (info == null) return;
        Theme.turnOffAutoNight(LaunchActivity.getLastFragment()); // сам скажет, если ночной режим был включён
        remember(info, id);
        Theme.switchThemeWithReveal(info, false, id, from);
    }

    /**
     * Закрепить выбор. По умолчанию в Telegram включён ночной режим «как в системе»: при запуске он ставил вместо выбранной
     * темы стандартную. Поэтому режим выключаем, а на случай, если его включат снова или нажмут «солнце и луну»,
     * готовим сладкую тему и для другого времени суток.
     */
    private static void remember(Theme.ThemeInfo info, int id) {
        info.setCurrentAccentId(id);
        Theme.saveThemeAccents(info, true, false, true, false);
        Theme.ThemeInfo day = Theme.getTheme("Day"), night = Theme.getTheme("Night"), other = info == day ? night : day;
        if (other != null && !ours(other)) {
            other.setCurrentAccentId(pair(id));
            Theme.saveThemeAccents(other, true, false, true, false);
        }
        Theme.selectedAutoNightType = Theme.AUTO_NIGHT_TYPE_NONE;
        Theme.setCurrentNightTheme(night);
        Theme.saveAutoNightThemeConfig();
        ApplicationLoader.applicationContext.getSharedPreferences("themeconfig", Context.MODE_PRIVATE).edit()
                .putString("lastDayTheme", "Day").putString("lastDarkTheme", "Night").apply();
        MessagesController.getGlobalMainSettings().edit()
                .putString("theme", info.getKey()).putInt(KEY, id).putBoolean(KEY_KEPT, true).remove(KEY_RETURN).apply();
    }

    /** Близкая по духу тема для другого времени суток. */
    private static int pair(int id) {
        switch (id) {
            case 61: case 64: return 66; // Космос, Черника → Облака
            case 62: return 70;          // Закат → Персик
            case 63: return 68;          // Шоколад → Карамель
            case 65: return 67;          // Неон → Конфетка
            case 75: return 69;          // Новый год → Мята
            case 66: return 64;
            case 67: return 65;
            case 68: return 63;
            case 69: return 75;
            case 70: return 62;
            case 76: return 79;          // Сакура → Северное сияние
            case 77: case 80: return 66; // Океан, Дождливый город → Облака
            case 78: return 82;          // Хэллоуин → Осенний лес
            case 79: return 76;
            case 81: return 65;          // Клубника → Неон
            case 82: return 78;
            case 83: return 77;          // Арбуз → Океан
            case 84: return 79;          // Лаванда → Северное сияние
            case 85: return 87;          // Сладкая вата → Ночной Токио
            case 86: return 80;          // Матча → Дождливый город
            case 87: return 85;
            case 88: return 82;          // Звёздная пустыня → Осенний лес
            case 89: return 85;          // Парк аттракционов → Сладкая вата
            case 90: return 69;          // Джунгли → Мята
            case 91: return 63;          // Кофейня → Шоколад
            case 92: return 93;          // Пиксельная игра → Замок в облаках
            case 93: return 92;
            case SladkiyFeatures.THEME_DAY_ID: case SladkiyMonet.DAY_ID: return 61;
            default: return 66;
        }
    }

    /**
     * При запуске, до того как тема применена. Раньше ночной режим сбивал выбранную тему: возвращаем её один раз.
     * После резервной копии ставим тему из неё. {@code day} — тема из настроек.
     */
    public static Theme.ThemeInfo onLoad(Theme.ThemeInfo day) {
        SharedPreferences main = MessagesController.getGlobalMainSettings();
        int id = main.getInt(KEY, 0);
        boolean restored = main.getBoolean(KEY_RETURN, false);
        if (id == 0 || !restored && main.getBoolean(KEY_KEPT, false)) return day;
        Theme.ThemeInfo info = home(id);
        boolean known = info != null && info.themeAccentsMap.get(id) != null;
        boolean changed = day != info || info != null && info.currentAccentId != id; // после сладкой темы сами выбрали другую
        boolean own = Theme.selectedAutoNightType != Theme.AUTO_NIGHT_TYPE_SYSTEM; // ночной режим настроен по-своему, не трогаем
        if (!known || !restored && (changed || own)) {
            main.edit().putBoolean(KEY_KEPT, true).remove(KEY_RETURN).apply();
            return day;
        }
        remember(info, id);
        return info;
    }

    /** Тема из резервной копии встанет при следующем запуске. */
    static void returnLater(SharedPreferences.Editor main, int id) {
        if (id != 0) main.putInt(KEY, id).putBoolean(KEY_RETURN, true);
    }

    /** Днём, если выбрана тёмная тема: Telegram поставил бы свою стандартную. */
    public static Theme.ThemeInfo dayTheme(Theme.ThemeInfo standard) {
        Theme.ThemeInfo day = Theme.getTheme("Day");
        return ours(day) && ours(Theme.getTheme("Night")) ? day : standard;
    }

    public static boolean isNewYear() {
        return currentId() == NEW_YEAR.id;
    }

    /** Название включённой сладкой темы для подписи в настройках. */
    public static String currentName() {
        int id = currentId();
        if (id == SladkiyFeatures.THEME_DAY_ID || id == SladkiyFeatures.THEME_NIGHT_ID) return "своя тема";
        if (SladkiyMonet.isMonetId(id)) return "Material You";
        Sweet s = byId(id);
        return s != null ? s.name : "темы, шрифт, аватарки";
    }

    static boolean exists(int id) {
        return byId(id) != null;
    }

    /** Название темы по номеру, null — такой темы нет. */
    public static String name(int id) {
        Sweet s = byId(id);
        return s == null ? null : s.name;
    }

    public static void applyById(int id, View from) {
        Sweet s = byId(id);
        if (s != null) apply(s, from);
    }

    /** Сладкая тема, которая сейчас на экране, или null. */
    static Sweet current() {
        return byId(currentId());
    }

    /** У темы есть рисунок и украшения. */
    public static boolean hasArt() {
        return current() != null;
    }

    private static Sweet byId(int id) {
        for (Sweet s : ALL) {
            if (s.id == id) return s;
        }
        return null;
    }

    // ---------- рисованный фон ----------

    /** Рисунок темы. По нему SladkiyLive узнаёт, что оживлять. */
    public static class Art extends BitmapDrawable {
        final Sweet theme;

        @SuppressWarnings("deprecation")
        Art(Sweet theme, Bitmap bitmap) {
            super(bitmap);
            this.theme = theme;
        }
    }

    private static int cachedId;
    private static SoftReference<Bitmap> cached;

    /**
     * Фон чата, если в таблице цвета сладкой темы, иначе null. Узнаём по цветам фона, а не по номеру:
     * кто поменял фон темы в редакторе, увидит свой, а не наш.
     */
    public static Drawable wallpaper(SparseIntArray colors, boolean thumb) {
        int bg = colors.get(Theme.key_chat_wallpaper), to = colors.get(Theme.key_chat_wallpaper_gradient_to1);
        for (Sweet s : ALL) {
            if (s.bg != bg || s.hover != to) continue;
            Bitmap b = thumb ? load(s.art, 4) : full(s);
            return b != null ? new Art(s, b) : null;
        }
        return null;
    }

    static synchronized Bitmap full(Sweet s) {
        Bitmap b = cachedId == s.id && cached != null ? cached.get() : null;
        if (b == null || b.isRecycled()) {
            b = load(s.art, 1);
            cachedId = s.id;
            cached = b != null ? new SoftReference<>(b) : null;
        }
        return b;
    }

    /** Рисунок темы для главного экрана. Вызывать не из главного потока. */
    static Drawable picture(Sweet s) {
        Bitmap b = full(s);
        return b != null ? new Art(s, b) : null;
    }

    /** Украшения у чатов: четыре квадрата в ряд. */
    static Bitmap stickers(Sweet s) {
        return load(s.art + "-home", 1);
    }

    /** Маленькая картинка для выбора темы. Вызывать не из главного потока. */
    public static Bitmap card(Sweet s) {
        return load(s.art + (s == NEW_YEAR ? "-banner" : "-card"), 1);
    }

    static Bitmap load(String name, int sample) {
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("sladkiy_themes/" + name + ".webp")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            return BitmapFactory.decodeStream(in, null, o);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    // ---------- палитра ----------

    /** Серый шаг стандартной темы → цвет палитры: {светлота, цвет, светлота, цвет, …}. */
    private static int[] ramp(Sweet s) {
        if (s.dark) {
            return new int[]{0, mix(s.bg, Color.BLACK, 0.35f), 0x18, s.bg, 0x23, s.bar, 0x2E, s.hover, 0x45, mix(s.line, s.sub, 0.2f),
                    0x7D, s.sub, 0xC8, mix(s.sub, s.text, 0.6f), 0xF0, s.text, 0xFF, s.text};
        }
        return new int[]{0, s.text, 0x44, s.text, 0x75, s.sub, 0x99, mix(s.sub, s.line, 0.15f), 0xB4, mix(s.sub, s.line, 0.45f),
                0xDC, s.line, 0xF0, s.hover, 0xF8, s.bar, 0xFE, s.bar, 0xFF, Color.WHITE};
    }

    private static int onRamp(int[] ramp, int color) {
        int l = (Color.red(color) + Color.green(color) + Color.blue(color)) / 3;
        for (int i = 2; i < ramp.length; i += 2) {
            if (l <= ramp[i]) {
                return mix(ramp[i - 1], ramp[i + 1], (l - ramp[i - 2]) / (float) (ramp[i] - ramp[i - 2]));
            }
        }
        return ramp[ramp.length - 1];
    }

    private static int mix(int a, int b, float k) {
        return ColorUtils.blendARGB(a, b, k);
    }

    private static boolean gray(int c) {
        int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
        return Color.alpha(c) == 0xFF && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 26;
    }

    private static void put(SparseIntArray colors, int color, int... keys) {
        for (int key : keys) colors.put(key, color);
    }

    /**
     * Из Theme.ThemeAccent.fillAccentColors. Стандартные темы построены на сером, поэтому акцент красит только кнопки и ссылки,
     * а экраны остаются как в обычном Telegram. Здесь все серые переходят на палитру темы.
     *
     * @param base цвета темы до акцента, keep — ключи, которые Telegram сам не перекрашивает (звонки, аватарки, графики)
     */
    public static void applyOverrides(int accentId, SparseIntArray base, SparseIntArray colors, Set<Integer> keep) {
        Sweet s = byId(accentId);
        if (s == null) return;
        int[] ramp = ramp(s);
        SparseIntArray fallback = Theme.getFallbackKeys();
        for (int key = 0; key < Theme.colorsCount; key++) {
            // фон чата уже задан темой: по его цветам её узнаёт wallpaper()
            if (keep.contains(key) || key == Theme.key_wallpaperFileOffset || key >= Theme.key_chat_wallpaper && key <= Theme.key_chat_wallpaper_gradient_rotation
                    || key >= Theme.myMessagesStartIndex && key < Theme.myMessagesEndIndex
                    || key >= Theme.myMessagesBubblesStartIndex && key < Theme.myMessagesBubblesEndIndex) continue;
            int c;
            if (base.indexOfKey(key) >= 0) {
                c = base.get(key);
            } else {
                int from = fallback.get(key, -1);
                if (s.dark || from >= 0 && base.indexOfKey(from) >= 0) continue;
                c = Theme.getDefaultColor(key);
            }
            if (gray(c)) colors.put(key, onRamp(ramp, c));
        }

        // экраны
        int gray = s.dark ? mix(s.bg, Color.BLACK, 0.35f) : mix(s.bar, s.hover, 0.5f);
        put(colors, s.bg, Theme.key_windowBackgroundWhite, Theme.key_chat_compact_fadeEdge);
        put(colors, gray, Theme.key_windowBackgroundGray);
        put(colors, s.bar, Theme.key_actionBarDefault, Theme.key_actionBarDefaultArchived, Theme.key_actionBarActionModeDefault, Theme.key_avatar_backgroundActionBarBlue,
                Theme.key_chat_messagePanelBackground, Theme.key_chat_topPanelBackground, Theme.key_chat_emojiPanelBackground, Theme.key_player_background);
        put(colors, s.dark ? s.bar : s.bg, Theme.key_dialogBackground, Theme.key_chat_goDownButton, Theme.key_glass_targetMainTabs, Theme.key_glass_targetMainTopPanel);
        put(colors, s.dark ? s.hover : s.bg, Theme.key_actionBarDefaultSubmenuBackground);
        put(colors, s.line, Theme.key_divider);
        put(colors, s.text, Theme.key_windowBackgroundWhiteBlackText, Theme.key_actionBarDefaultTitle, Theme.key_actionBarDefaultIcon, Theme.key_profile_title,
                Theme.key_chats_name, Theme.key_dialogTextBlack, Theme.key_chat_messagePanelText, Theme.key_actionBarDefaultSubmenuItem, Theme.key_glass_tabUnselected);
        put(colors, s.sub, Theme.key_actionBarDefaultSubtitle, Theme.key_actionBarDefaultSubmenuItemIcon, Theme.key_windowBackgroundWhiteGrayText, Theme.key_windowBackgroundWhiteGrayText2,
                Theme.key_chats_message, Theme.key_chats_message_threeLines, Theme.key_chats_date, Theme.key_chat_messagePanelHint, Theme.key_chat_messagePanelIcons, Theme.key_avatar_subtitleInProfileBlue);

        // акцент: текст, ссылки, линии
        put(colors, s.accent, Theme.key_windowBackgroundWhiteBlueText, Theme.key_windowBackgroundWhiteBlueText2, Theme.key_windowBackgroundWhiteBlueText3, Theme.key_windowBackgroundWhiteBlueText4,
                Theme.key_windowBackgroundWhiteBlueText5, Theme.key_windowBackgroundWhiteBlueText6, Theme.key_windowBackgroundWhiteBlueText7, Theme.key_windowBackgroundWhiteBlueHeader,
                Theme.key_windowBackgroundWhiteBlueIcon, Theme.key_windowBackgroundWhiteLinkText, Theme.key_windowBackgroundWhiteValueText, Theme.key_windowBackgroundWhiteInputFieldActivated,
                Theme.key_dialogTextLink, Theme.key_dialogTextBlue, Theme.key_dialogTextBlue2, Theme.key_dialogTextBlue4, Theme.key_dialogButton, Theme.key_dialogInputFieldActivated,
                Theme.key_actionBarTabActiveText, Theme.key_actionBarTabLine, Theme.key_profile_tabSelectedText, Theme.key_profile_tabSelectedLine, Theme.key_profile_status,
                Theme.key_chats_actionMessage, Theme.key_chats_attachMessage, Theme.key_chats_sentCheck, Theme.key_chats_sentReadCheck, Theme.key_chats_onlineCircle,
                Theme.key_glass_tabSelected, Theme.key_glass_tabSelectedText, Theme.key_telegram_color_text, Theme.key_telegram_color_dialogsLogo,
                Theme.key_chat_messagePanelCursor, Theme.key_chat_topPanelLine, Theme.key_chat_topPanelTitle, Theme.key_chat_emojiPanelIconSelected, Theme.key_chat_emojiPanelStickerPackSelectorLine,
                Theme.key_chat_messageLinkIn, Theme.key_chat_inReplyLine, Theme.key_chat_inReplyNameText, Theme.key_chat_inPreviewLine, Theme.key_chat_inSiteNameText,
                Theme.key_chat_inForwardedNameText, Theme.key_chat_inViaBotNameText, Theme.key_chat_inInstant, Theme.key_chat_inPreviewInstantText,
                Theme.key_chat_inVoiceSeekbarFill, Theme.key_chat_inAudioSeekbarFill, Theme.key_progressCircle, Theme.key_picker_enabledButton, Theme.key_groupcreate_cursor);

        // заливка: на ней всегда белые значки и текст, поэтому берём тёмный оттенок своих пузырей
        put(colors, s.out1, Theme.key_featuredStickers_addButton, Theme.key_featuredStickers_addButton2, Theme.key_chats_actionBackground, Theme.key_chats_unreadCounter, Theme.key_chats_archiveBackground,
                Theme.key_chats_tabUnreadActiveBackground, Theme.key_topics_unreadCounter, Theme.key_telegram_color, Theme.key_dialogRoundCheckBox, Theme.key_dialogCheckboxSquareBackground,
                Theme.key_dialogFloatingButton, Theme.key_checkboxSquareBackground, Theme.key_switchTrackChecked, Theme.key_switch2TrackChecked, Theme.key_windowBackgroundWhiteBlueButton,
                Theme.key_profile_actionBackground, Theme.key_picker_badge, Theme.key_files_folderIconBackground, Theme.key_returnToCallBackground, Theme.key_location_sendLocationBackground,
                Theme.key_location_placeLocationBackground, Theme.key_chat_inLoader, Theme.key_chat_inContactBackground, Theme.key_chat_messagePanelSend, Theme.key_chat_messagePanelVoiceBackground,
                Theme.key_chat_recordedVoiceBackground, Theme.key_chat_goDownButtonCounterBackground, Theme.key_chat_attachCheckBoxBackground);
        put(colors, s.out2, Theme.key_featuredStickers_addButtonPressed, Theme.key_chats_actionPressedBackground, Theme.key_chat_inLoaderSelected);
        put(colors, s.dark ? mix(s.line, s.sub, 0.35f) : mix(s.sub, s.line, 0.15f), Theme.key_chats_unreadCounterMuted);
        put(colors, Color.WHITE, Theme.key_chats_actionIcon, Theme.key_chats_unreadCounterText, Theme.key_featuredStickers_buttonText, Theme.key_profile_actionIcon, Theme.key_chat_inMediaIcon,
                Theme.key_chat_inFileProgress, Theme.key_chat_inAudioProgress, Theme.key_chat_inContactIcon, Theme.key_picker_badgeText);

        // пузыри
        put(colors, s.in, Theme.key_chat_inBubble);
        put(colors, mix(s.in, s.accent, 0.16f), Theme.key_chat_inBubbleSelected);
        put(colors, s.text, Theme.key_chat_messageTextIn, Theme.key_chat_inFileNameText, Theme.key_chat_inAudioTitleText);
        put(colors, s.outSub, Theme.key_chat_outTimeText, Theme.key_chat_outTimeSelectedText, Theme.key_chat_outViews, Theme.key_chat_outViewsSelected, Theme.key_chat_outFileInfoText,
                Theme.key_chat_outAudioDurationText, Theme.key_chat_outAudioPerformerText, Theme.key_chat_outContactPhoneText, Theme.key_chat_outVenueInfoText, Theme.key_chat_outReplyMediaMessageText);
        put(colors, Color.WHITE, Theme.key_chat_messageTextOut, Theme.key_chat_outSentCheck, Theme.key_chat_outSentCheckRead);
        if (s.dark) put(colors, ColorUtils.setAlphaComponent(s.bar, 0xB4), Theme.key_chat_serviceBackground);
    }
}

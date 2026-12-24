package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;

import org.telegram.ui.ActionBar.Theme;

/**
 * SladkiyGram: загрузка в цвет темы. Системную заставку Android 12+ рисует сам телефон до запуска приложения,
 * поэтому цвета для неё лежат готовыми стилями (res/values-v31/sg_splash.xml), а здесь мы говорим системе, какой взять
 * в следующий раз. Таблицу и стили пишет sladkiy/art/splash.py.
 */
public final class SladkiySplashColors {

    private static final String KEY = "sladkiy_splash";
    private static final int VIOLET = 0xFF8A4CE8, MONET = 1;

    /** Стиль, цвет темы, по которому его выбираем, фон, полоски конфеты. */
    private static final int[][] ALL = {
            {R.style.SgSplash_Newyear, 0xFFCB3143, 0xFF4C1118, 0xFFD73144},
            {R.style.SgSplash_Violet, 0xFF8A4CE8, 0xFF241442, 0xFF8A4CE8},
            {R.style.SgSplash_Sunset, 0xFFC4503F, 0xFF4C1E18, 0xFFD05240},
            {R.style.SgSplash_Dark, 0xFF99612F, 0xFF4C3016, 0xFFA26630},
            {R.style.SgSplash_Blueberry, 0xFF4A66CC, 0xFF1B254C, 0xFF4C6AD8},
            {R.style.SgSplash_Neon, 0xFFC22277, 0xFF4C0C2E, 0xFFCE217D},
            {R.style.SgSplash_Light, 0xFF2974D2, 0xFF154075, 0xFF2777DB},
            {R.style.SgSplash_Candy, 0xFFD02D78, 0xFF751843, 0xFFDB2C7D},
            {R.style.SgSplash_Caramel, 0xFFAB5F17, 0xFF75400E, 0xFFB56315},
            {R.style.SgSplash_Mint, 0xFF177F52, 0xFF127048, 0xFF168756},
            {R.style.SgSplash_Peach, 0xFFC84A2A, 0xFF752A17, 0xFFD44C29},
            {R.style.SgSplash_Sakura, 0xFFB04A74, 0xFF75304D, 0xFFBB4C7A},
            {R.style.SgSplash_Ocean, 0xFF0D7F98, 0xFF05404C, 0xFF0B86A1},
            {R.style.SgSplash_Halloween, 0xFFC2500F, 0xFF4C1F05, 0xFFCE520C},
            {R.style.SgSplash_Aurora, 0xFF177C6C, 0xFF0D4C42, 0xFF168372},
            {R.style.SgSplash_Rain, 0xFF45689A, 0xFF21334C, 0xFF476DA3},
            {R.style.SgSplash_Strawberry, 0xFFCC2B3A, 0xFF751720, 0xFFD82A3A},
            {R.style.SgSplash_Autumn, 0xFFAB4A1C, 0xFF753111, 0xFFB54C1B},
            {R.style.SgSplash_Watermelon, 0xFFD23350, 0xFF751B2B, 0xFFDB3251},
            {R.style.SgSplash_Lavender, 0xFF7A52C2, 0xFF493075, 0xFF8055CE},
            {R.style.SgSplash_Cotton, 0xFFC23A88, 0xFF752152, 0xFFCE3B8F},
            {R.style.SgSplash_Matcha, 0xFF617D28, 0xFF536B21, 0xFF668429},
            {R.style.SgSplash_Tokyo, 0xFFC23A56, 0xFF4C1621, 0xFFCE3B59},
            {R.style.SgSplash_Desert, 0xFFA85A2E, 0xFF4C2814, 0xFFB25E2E},
            {R.style.SgSplash_Park, 0xFF2270B4, 0xFF0D2F4C, 0xFF2175BF},
            {R.style.SgSplash_Jungle, 0xFF2A7A35, 0xFF194C20, 0xFF2B8137},
            {R.style.SgSplash_Cafe, 0xFF875334, 0xFF75472C, 0xFF8F5735},
            {R.style.SgSplash_Pixel, 0xFFC0452F, 0xFF4C1B12, 0xFFCC472F},
            {R.style.SgSplash_Castle, 0xFF3F5BC4, 0xFF243575, 0xFF405ED0},
            {R.style.SgSplash_Teal, 0xFF1B8F8A, 0xFF136E6A, 0xFF1A9892},
            {R.style.SgSplash_Grey, 0xFF66707C, 0xFF5A636E, 0xFF6C7683},
        };

    /** Цвет, под который настроена системная заставка. Храним цвет, а не номер строки: таблица может поменяться. */
    private static int saved() {
        return MessagesController.getGlobalMainSettings().getInt(KEY, VIOLET);
    }

    /** Фон и полоски, с которыми приложение запустилось. На старом Android системной заставки нет: сразу цвета темы. */
    public static int[] shown(Context context) {
        int color = Build.VERSION.SDK_INT >= 31 ? saved() : pick();
        if (color == MONET && Build.VERSION.SDK_INT >= 31) {
            return new int[]{context.getColor(android.R.color.system_accent1_800), context.getColor(android.R.color.system_accent1_600)};
        }
        int[] row = nearest(color == MONET ? VIOLET : color);
        return new int[]{row[2], row[3]};
    }

    /** Запомнить цвета темы для следующего запуска. Система хранит выбор сама. */
    public static void update(Activity activity) {
        if (Build.VERSION.SDK_INT < 31 || activity == null) return;
        try {
            int color = pick();
            if (color == saved()) return;
            activity.getSplashScreen().setSplashScreenTheme(color == MONET ? R.style.SgSplash_Monet : nearest(color)[0]);
            MessagesController.getGlobalMainSettings().edit().putInt(KEY, color).apply();
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private static int pick() {
        return Build.VERSION.SDK_INT >= 31 && SladkiyMonet.active() ? MONET : nearest(Theme.getColor(Theme.key_featuredStickers_addButton))[1];
    }

    /** Самый похожий цвет: у сладких тем совпадает точно, у остальных решает оттенок. */
    static int[] nearest(int color) {
        float[] a = new float[3], b = new float[3];
        Color.colorToHSV(color, a);
        int[] best = ALL[0];
        double min = Double.MAX_VALUE;
        for (int[] row : ALL) {
            Color.colorToHSV(row[1], b);
            // точка на цветовом круге: у серых оттенок почти не важен
            double x = a[1] * Math.cos(Math.toRadians(a[0])) - b[1] * Math.cos(Math.toRadians(b[0]));
            double y = a[1] * Math.sin(Math.toRadians(a[0])) - b[1] * Math.sin(Math.toRadians(b[0]));
            double z = (a[2] - b[2]) * 0.35;
            double d = x * x + y * y + z * z;
            if (d < min) {
                min = d;
                best = row;
            }
        }
        return best;
    }
}

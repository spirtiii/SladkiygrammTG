package org.telegram.messenger;

import android.content.SharedPreferences;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

/** SladkiyGram: анимации переходов между экранами — размытие в движении, скорость и стиль. */
public class SladkiyMotion {

    public static final String[] BLUR_NAMES = {"Выключено", "Слабое", "Сильное"};
    private static final float[] BLUR_RADIUS = {0, 10, 24};
    public static final String[] SPEED_NAMES = {"Медленно", "Обычно", "Быстро"};
    private static final float[] SPEED_MUL = {1.7f, 1f, 0.7f};
    public static final String[] STYLE_NAMES = {"Сдвиг (как в Telegram)", "Приближение", "Выезд снизу"};

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", 0);
    }

    private static int blur = -1, speed = -1, style = -1;

    public static int blurIndex() {
        if (blur < 0) blur = clamp(prefs().getInt("motionBlur", 1), 2);
        return blur;
    }

    public static int speedIndex() {
        if (speed < 0) speed = clamp(prefs().getInt("animSpeed", 1), 2);
        return speed;
    }

    public static int styleIndex() {
        if (style < 0) style = clamp(prefs().getInt("animStyle", 0), 2);
        return style;
    }

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }

    public static void set(String key, int value) {
        prefs().edit().putInt(key, value).apply();
        blur = speed = style = -1;
    }

    public static float durationMul() {
        return ApplicationLoader.applicationContext == null ? 1f : SPEED_MUL[speedIndex()];
    }

    /** Каждый кадр перехода: размытие сильнее в середине движения + выбранный стиль. */
    public static void onFrame(View moving, boolean open, float interpolated) {
        if (moving == null || ApplicationLoader.applicationContext == null) return;
        float t = Math.max(0, Math.min(1, interpolated));
        if (Build.VERSION.SDK_INT >= 31) {
            float r = BLUR_RADIUS[blurIndex()] * (float) Math.sin(Math.PI * t);
            if (r > 0.5f) {
                moving.setRenderEffect(RenderEffect.createBlurEffect(r, r * 0.15f + 0.01f, Shader.TileMode.CLAMP));
            } else {
                moving.setRenderEffect(null);
            }
        }
        float shown = open ? t : 1f - t;
        switch (styleIndex()) {
            case 1:
                moving.setScaleX(0.9f + 0.1f * shown);
                moving.setScaleY(0.9f + 0.1f * shown);
                break;
            case 2:
                moving.setTranslationX(0);
                moving.setTranslationY(AndroidUtilities.dp(90) * (1f - shown));
                break;
        }
    }

    public static void reset(View... views) {
        for (View v : views) {
            if (v == null) continue;
            if (Build.VERSION.SDK_INT >= 31) v.setRenderEffect(null);
            if (styleIndex() != 0) {
                v.setScaleX(1f);
                v.setScaleY(1f);
                v.setTranslationY(0);
            }
        }
    }
}

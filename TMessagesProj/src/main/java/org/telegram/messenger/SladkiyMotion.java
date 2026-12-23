package org.telegram.messenger;

import android.content.SharedPreferences;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

/** SladkiyGram: анимации переходов между экранами — размытие в движении, скорость и стиль. */
public class SladkiyMotion {

    public static final String[] BLUR_NAMES = {"Выключено", "Слабое", "Сильное"};
    private static final float[] BLUR_RADIUS = {0, 14, 32}; // в dp
    public static final String[] SPEED_NAMES = {"Медленно", "Обычно", "Быстро"};
    private static final float[] SPEED_MUL = {2.4f, 1.5f, 1f};
    public static final String[] STYLE_NAMES = {"Сдвиг (как в Telegram)", "Приближение", "Выезд снизу",
            "Параллакс", "Растворение", "Дверь"};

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
        if (style < 0) style = clamp(prefs().getInt("animStyle", 0), STYLE_NAMES.length - 1);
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

    private static final java.util.WeakHashMap<View, Float> applied = new java.util.WeakHashMap<>();

    /** Размыть экран: amount 0 — чётко, 1 — максимально. Ставит эффект только если он заметно изменился. */
    public static void blur(View v, float amount) {
        if (v == null || Build.VERSION.SDK_INT < 31 || ApplicationLoader.applicationContext == null) return;
        float r = LiteMode.isPowerSaverApplied() ? 0 : AndroidUtilities.dp(BLUR_RADIUS[blurIndex()]) * Math.max(0, Math.min(1, amount));
        Float last = applied.get(v);
        float prev = last == null ? 0 : last;
        if (Math.abs(prev - r) < 0.75f && !(r == 0 && prev != 0)) return;
        applied.put(v, r);
        if (r < 0.75f) {
            v.setRenderEffect(null);
        } else {
            v.setRenderEffect(RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP));
        }
    }

    /** Кадр анимации открытия/закрытия экрана. top — экран сверху (новый или закрывающийся), under — тот, что под ним. */
    public static void onFrame(View top, View under, boolean open, float interpolated) {
        if (top == null || ApplicationLoader.applicationContext == null) return;
        float t = Math.max(0, Math.min(1, interpolated));
        if (open) {
            blur(top, 1f - t);          // новый экран въезжает размытым и становится чётким
            blur(under, t * 0.6f);      // старый уходит в размытие
        } else {
            blur(top, t);               // закрывающийся экран размывается
            blur(under, (1f - t) * 0.6f); // нижний проясняется
        }
        float shown = open ? t : 1f - t;
        switch (styleIndex()) {
            case 1:
                top.setScaleX(0.88f + 0.12f * shown);
                top.setScaleY(0.88f + 0.12f * shown);
                break;
            case 2:
                top.setTranslationX(0);
                top.setTranslationY(AndroidUtilities.dp(120) * (1f - shown));
                break;
            case PARALLAX: // новый экран едет целиком, старый медленнее уходит под него
                top.setAlpha(1f);
                shift(top, top.getWidth() * (1f - shown));
                shift(under, -under(under) * shown);
                break;
            case 4:
                top.setTranslationX(0);
                break;
            case 5: // открывается, как дверь на правой петле
                top.setTranslationX(0);
                top.setCameraDistance(9000 * AndroidUtilities.density);
                top.setPivotX(top.getWidth());
                top.setPivotY(top.getHeight() / 2f);
                top.setRotationY(-50f * (1f - shown));
                break;
        }
    }

    /** Свайп «назад»: progress 0..1 — насколько текущий экран уехал. */
    public static void onSwipe(View top, View under, float progress) {
        if (progress <= 0.001f) {
            blur(top, 0);
            blur(under, 0);
        } else {
            blur(top, progress);
            blur(under, (1f - progress) * 0.6f);
        }
        if (styleIndex() == PARALLAX) {
            shift(under, progress <= 0.001f ? 0 : -under(under) * (1f - Math.min(1f, progress)));
        }
    }

    private static final int PARALLAX = 3;
    private static final java.util.WeakHashMap<View, Boolean> shifted = new java.util.WeakHashMap<>();

    private static float under(View v) {
        return v == null ? 0 : v.getWidth() * 0.28f;
    }

    private static void shift(View v, float x) {
        if (v == null) return;
        if (x == 0) shifted.remove(v);
        else shifted.put(v, true);
        v.setTranslationX(x);
    }

    /** Строки списка всплывают одна за другой при первом показе. Вызывать перед отрисовкой детей. */
    public static void cascade(android.view.ViewGroup list) {
        if (!SladkiyFeatures.cascade() || !SladkiyBurst.allowed()) return;
        android.view.animation.AnimationSet set = new android.view.animation.AnimationSet(true);
        set.addAnimation(new android.view.animation.AlphaAnimation(0f, 1f));
        set.addAnimation(new android.view.animation.TranslateAnimation(0, 0, AndroidUtilities.dp(26), 0));
        set.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f));
        set.setDuration(300);
        // задержка между строками — доля длительности: около 30 мс
        list.setLayoutAnimation(new android.view.animation.LayoutAnimationController(set, 0.1f));
    }

    public static void reset(View... views) {
        for (View v : views) {
            if (v == null) continue;
            blur(v, 0);
            if (shifted.remove(v) != null) v.setTranslationX(0);
            if (styleIndex() != 0) {
                v.setScaleX(1f);
                v.setScaleY(1f);
                v.setTranslationY(0);
                if (v.getRotationY() != 0) v.setRotationY(0);
                if (styleIndex() == 5 && Build.VERSION.SDK_INT >= 28) v.resetPivot();
            }
        }
    }
}

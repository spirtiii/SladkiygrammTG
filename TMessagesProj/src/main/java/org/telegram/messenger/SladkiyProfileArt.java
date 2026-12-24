package org.telegram.messenger;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

/**
 * SladkiyGram: живой рисунок темы за аватаркой в профиле. Виден только тебе, у собеседника ничего не меняется.
 * К имени рисунок растворяется, чтобы текст читался. Какой кусок рисунка показать, записано в {@link #window}, в вебе те же числа в themes.ts.
 */
public class SladkiyProfileArt extends View {

    public static final String KEY = "themeProfile";

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true);
    }

    private final SladkiyLive live = new SladkiyLive();
    private final Paint mask = new Paint();
    private Drawable picture;
    private SladkiyThemes.Sweet theme, loading;
    private long shownAt;
    private int bottom, full, masked;
    private float strength;

    public SladkiyProfileArt(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    /**
     * Где сейчас шапка: {@code bottom} — её нижний край, {@code full} — край, когда она раскрыта.
     * {@code colored} — человек выбрал себе цвет профиля: рисунок становится прозрачнее, цвет остаётся главным.
     */
    public void place(int bottom, int full, float alpha, boolean colored) {
        float s = Math.max(0, Math.min(1, alpha)) * (colored ? 0.42f : 0.85f);
        if (this.bottom == bottom && this.full == full && strength == s) return;
        this.bottom = bottom;
        this.full = full;
        strength = s;
        invalidate();
    }

    /** Верхний край куска, где у темы больше всего предметов, долей высоты рисунка. */
    static float window(String art) {
        switch (art) {
            case "newyear": case "aurora": return 0.64f;
            case "space": return 0.6f;
            case "sunset": return 0.41f;
            case "neon": return 0.3f;
            case "light": return 0.18f;
            case "caramel": return 0.62f;
            case "mint": return 0.29f;
            case "halloween": return 0.1f;
            case "lavender": return 0.36f;
            case "cotton": return 0.48f;
            case "tokyo": return 0.34f;
            case "desert": return 0.55f;
            case "park": return 0.46f;
            case "jungle": return 0.64f;
            case "cafe": return 0.1f;
            case "pixel": return 0.5f;
            case "castle": return 0.28f;
            case "blueberry": case "candy": case "ocean": case "rain": return 0.65f;
            default: return 0;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (bottom <= 0 || strength <= 0 || !prepare()) return;
        int w = getWidth(), pw = picture.getIntrinsicWidth(), ph = picture.getIntrinsicHeight();
        int nh = Math.round(ph * (w / (float) pw));
        // сворачивается вдвое медленнее шапки: рисунок остаётся позади
        int top = -Math.round(nh * window(theme.art) + (full - Math.min(bottom, full)) * 0.5f);
        top = Math.max(top, bottom - nh); // шапку оттянули вниз
        picture.setBounds(0, top, w, top + nh);
        if (masked != bottom) {
            masked = bottom;
            mask.setShader(new LinearGradient(0, 0, 0, bottom, new int[]{0xE0000000, 0xFF000000, 0x99000000, 0x24000000, 0}, new float[]{0, 0.25f, 0.6f, 0.82f, 1}, Shader.TileMode.CLAMP));
        }
        long age = SystemClock.uptimeMillis() - shownAt;
        int layer = canvas.saveLayerAlpha(0, 0, w, bottom, (int) (255 * strength * Math.min(1, age / 240f)));
        picture.draw(canvas);
        live.drawBehind(this, canvas, picture, 0);
        canvas.drawRect(0, 0, w, bottom, mask);
        canvas.restoreToCount(layer);
        if (age < 240) postInvalidateOnAnimation();
    }

    private boolean prepare() {
        SladkiyThemes.Sweet now = enabled() ? SladkiyThemes.current() : null;
        if (now == null) {
            picture = null;
            theme = loading = null;
            return false;
        }
        if (now == theme && picture != null) return true;
        if (now != loading) {
            loading = now;
            Utilities.globalQueue.postRunnable(() -> {
                Drawable d = SladkiyThemes.picture(now);
                AndroidUtilities.runOnUIThread(() -> {
                    if (loading != now || d == null) return;
                    picture = d;
                    theme = now;
                    shownAt = SystemClock.uptimeMillis();
                    invalidate();
                });
            });
        }
        return false;
    }
}

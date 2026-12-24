package org.telegram.messenger;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * SladkiyGram: главный экран в духе темы. За списком чатов её рисунок, приглушённый до читаемости и живой, а у каждого чата
 * своё украшение: шоколадка, облачко, мандарин. Включается в «Внешнем виде», обои и украшения отдельно.
 * Украшения нарисованы в sladkiy/art (stickers в art.js), насколько прикрыть рисунок — считает veil.py.
 */
public class SladkiyHome extends View {

    public static final String KEY_ART = "homeArt", KEY_DECOR = "homeDecor";
    public static final String[] ART_NAMES = {"Выключены", "Нежные", "Яркие"};
    public static final String[] DECOR_NAMES = {"Выключены", "Наклейка на аватарке", "Рисунок в строке"};
    private static final int STICKERS = 4;

    public static int art() {
        return SladkiyFeatures.integer(KEY_ART, 0);
    }

    public static int decor() {
        return SladkiyFeatures.integer(KEY_DECOR, 0);
    }

    public static void set(String key, int value) {
        SladkiyFeatures.put(key, value);
        for (View v : views) redraw(v.getParent() instanceof View ? (View) v.getParent() : v);
    }

    /** Строки чатов хранят готовую картинку, поэтому перерисовать надо каждую. */
    private static void redraw(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) redraw(((ViewGroup) v).getChildAt(i));
        }
    }

    // ---------- обои ----------

    /** Сколько цвета фона поверх рисунка, чтобы имена и сообщения читались. */
    private static float veil(SladkiyThemes.Sweet s, int art) {
        float v;
        switch (s.art) {
            case "dark": v = 0.46f; break;
            case "cotton": v = 0.56f; break;
            case "blueberry": v = 0.6f; break;
            case "desert": v = 0.64f; break;
            case "space": case "light": case "rain": v = 0.7f; break;
            case "sakura": case "jungle": v = 0.72f; break;
            case "neon": v = 0.72f; break;
            case "tokyo": v = 0.74f; break;
            case "peach": case "lavender": case "cafe": case "castle": v = 0.78f; break;
            case "candy": case "autumn": v = 0.8f; break;
            case "strawberry": v = 0.82f; break;
            case "caramel": case "watermelon": case "matcha": v = 0.84f; break;
            default: v = 0.76f;
        }
        return art == 2 ? v - 0.13f : v;
    }

    private static final Set<View> views = Collections.newSetFromMap(new WeakHashMap<>());

    private final SladkiyLive live = new SladkiyLive();
    private Drawable picture;
    private SladkiyThemes.Sweet theme, loading;
    private PorterDuffColorFilter filter;
    private int covered;
    private long shownAt;

    private final boolean always;

    public SladkiyHome(Context context) {
        this(context, false);
    }

    /** always — рисунок виден, даже если на главном экране обои выключены: так он стоит за плеером. */
    public SladkiyHome(Context context, boolean always) {
        super(context);
        this.always = always;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        views.add(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        views.remove(this);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!prepare()) return;
        float veil = place();
        long age = SystemClock.uptimeMillis() - shownAt;
        picture.setAlpha((int) Math.min(255, age * 255 / 240)); // проявляется, когда загрузился
        picture.draw(canvas);
        if (age < 240) postInvalidateOnAnimation();
        live.drawBehind(this, canvas, picture, veil);
    }

    /** Тот же рисунок без движения: для матового стекла панелей. */
    public void still(Canvas canvas, RectF clip) {
        if (picture == null || getAlpha() == 0 || getWidth() == 0 || art() == 0) return;
        canvas.save();
        canvas.clipRect(clip);
        place();
        picture.setAlpha((int) (255 * getAlpha()));
        picture.draw(canvas);
        canvas.restore();
    }

    /** @return рисунок готов */
    private boolean prepare() {
        SladkiyThemes.Sweet now = !always && art() == 0 ? null : SladkiyThemes.current();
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

    /** Рисунок закрывает экран целиком, как в чате. */
    private float place() {
        int w = getWidth(), h = getHeight(), pw = picture.getIntrinsicWidth(), ph = picture.getIntrinsicHeight();
        float k = Math.max(w / (float) pw, h / (float) ph), veil = veil(theme, always ? 1 : art());
        int nw = (int) Math.ceil(pw * k), nh = (int) Math.ceil(ph * k);
        picture.setBounds((w - nw) / 2, (h - nh) / 2, (w - nw) / 2 + nw, (h - nh) / 2 + nh);
        int cover = ColorUtils.setAlphaComponent(Theme.getColor(Theme.key_windowBackgroundWhite), (int) (255 * veil));
        if (filter == null || cover != covered) filter = new PorterDuffColorFilter(covered = cover, PorterDuff.Mode.SRC_ATOP);
        picture.setColorFilter(filter);
        return veil;
    }

    // ---------- украшения у чатов ----------

    private static Bitmap strip;
    private static SladkiyThemes.Sweet stripOf;
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Rect from = new Rect();
    private static final RectF to = new RectF();

    private static boolean ready() {
        SladkiyThemes.Sweet now = SladkiyThemes.current();
        if (now == null) return false;
        if (now != stripOf) {
            stripOf = now;
            strip = SladkiyThemes.stickers(now);
        }
        return strip != null;
    }

    /** Чат всегда со своим украшением и своим наклоном. */
    private static void one(Canvas canvas, long dialogId, float x, float y, float size, float alpha) {
        int n = (int) ((dialogId * 0x9E3779B97F4A7C15L) >>> 40), side = strip.getHeight(), cell = n % STICKERS;
        from.set(cell * side, 0, (cell + 1) * side, side);
        to.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
        paint.setAlpha((int) (255 * alpha));
        canvas.save();
        canvas.rotate((n >> 4) % 25 - 12, x, y);
        canvas.drawBitmap(strip, from, to, paint);
        canvas.restore();
    }

    /** Наклейка на верхнем краю аватарки. {@code top} — выше строка обрезана. */
    public static void sticker(Canvas canvas, RectF avatar, long dialogId, boolean rtl, float top) {
        if (!ready()) return;
        float size = avatar.width() * 0.52f, in = avatar.width() * 0.13f;
        one(canvas, dialogId, rtl ? avatar.right - in : avatar.left + in, Math.max(top + size * 0.46f, avatar.top + in), size, 1);
    }

    /** Большой полупрозрачный рисунок у края строки, под текстом. */
    public static void behind(Canvas canvas, float width, float height, long dialogId, boolean rtl) {
        if (!ready()) return;
        float size = height * 0.74f, x = width - size * 0.7f;
        one(canvas, dialogId, rtl ? width - x : x, height * 0.65f, size, stripOf.dark ? 0.5f : 0.6f); // ниже времени
    }
}

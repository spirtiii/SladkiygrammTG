package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/**
 * SladkiyGram: значки, круглые кнопки и «печатает…» из материала темы: карамель, лёд, шоколад, неон.
 * Нарисованы в sladkiy/art/icons.js, `node render.js icons` складывает их в ленту «имя-icons» (шестнадцать значков и три украшения)
 * и кнопку «имя-disc». Порядок в ленте тот же, что у номеров ниже. Не сладкая тема или выключено — рисует сам Telegram.
 */
public final class SladkiyIcons {

    public static final String KEY = "themeIcons", KEY_TYPING = "themeTyping";
    public static final int CHATS = 0, CONTACTS = 1, SETTINGS = 2, CALLS = 3, SAVED = 4, FIND = 5, MUSIC = 6, SLADKIY = 7, NEWS = 8,
            ATTACH = 9, EMOJI = 10, KEYBOARD = 11, STICKER = 12, MIC = 13, VIDEO = 14, SEND = 15;
    private static final int BITS = 16;

    private static Bitmap strip, disc;
    private static SladkiyThemes.Sweet stripOf, discOf;
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Rect from = new Rect();
    private static final RectF to = new RectF();
    private static final ColorFilter[] calms = new ColorFilter[9];

    private static boolean ready() {
        SladkiyThemes.Sweet now = SladkiyThemes.current();
        if (now == null) return false;
        if (now != stripOf) {
            stripOf = now;
            strip = SladkiyThemes.load(now.art + "-icons", 1);
        }
        return strip != null;
    }

    /** Значки под тему включены и для этой темы есть. */
    public static boolean on() {
        return SladkiyFeatures.bool(KEY, true) && ready();
    }

    public static boolean typing() {
        return SladkiyFeatures.bool(KEY_TYPING, true) && ready();
    }

    /**
     * Значок с центром в точке. {@code calm} от 0 до 1 — насколько он невыбранный: бледнее и спокойнее.
     * @return false — рисуй обычный
     */
    public static boolean draw(Canvas canvas, int icon, float cx, float cy, float size, float alpha, float calm) {
        if (!on()) return false;
        paint.setColorFilter(calm(calm));
        cell(canvas, icon, cx, cy, size, alpha * (1 - 0.28f * calm));
        paint.setColorFilter(null);
        return true;
    }

    public static boolean draw(Canvas canvas, int icon, float cx, float cy, float size) {
        return draw(canvas, icon, cx, cy, size, 1, 0);
    }

    /** Одно из трёх украшений темы. */
    static void bit(Canvas canvas, int index, float cx, float cy, float size, float degrees, float alpha) {
        if (!ready()) return;
        canvas.save();
        canvas.rotate(degrees, cx, cy);
        cell(canvas, BITS + index % 3, cx, cy, size, alpha);
        canvas.restore();
    }

    private static void cell(Canvas canvas, int index, float cx, float cy, float size, float alpha) {
        int side = strip.getHeight();
        from.set(index * side, 0, (index + 1) * side, side);
        to.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
        paint.setAlpha((int) (255 * Math.max(0, Math.min(1, alpha))));
        canvas.drawBitmap(strip, from, to, paint);
    }

    private static ColorFilter calm(float amount) {
        int i = Math.round(Math.max(0, Math.min(1, amount)) * (calms.length - 1));
        if (i > 0 && calms[i] == null) {
            ColorMatrix m = new ColorMatrix();
            m.setSaturation(1 - 0.3f * i / (calms.length - 1));
            calms[i] = new ColorMatrixColorFilter(m);
        }
        return calms[i];
    }

    /** Круглая кнопка темы, белое на ней читается. {@code r} — радиус самой кнопки. */
    static boolean button(Canvas canvas, float cx, float cy, float r, float alpha) {
        SladkiyThemes.Sweet now = SladkiyThemes.current();
        if (now == null) return false;
        if (now != discOf) {
            discOf = now;
            disc = SladkiyThemes.load(now.art + "-disc", 1);
        }
        if (disc == null) return false;
        float q = r / 0.96f; // вокруг кнопки в файле узкое поле
        to.set(cx - q, cy - q, cx + q, cy + q);
        paint.setAlpha((int) (255 * Math.max(0, Math.min(1, alpha))));
        canvas.drawBitmap(disc, null, to, paint);
        return true;
    }

    /** Кнопка отправки из материала темы. */
    public static boolean send(Canvas canvas, float cx, float cy, float r, float alpha) {
        return on() && button(canvas, cx, cy, r, alpha);
    }

    // ---------- «печатает…» ----------

    private static final int HOP = 900, WAIT = 150;

    /** Ширина трёх прыгающих украшений. */
    public static int typingWidth() {
        return AndroidUtilities.dp(27);
    }

    /** Украшения подпрыгивают по очереди. {@code y} — середина строки. */
    public static void type(Canvas canvas, float x, float y, float alpha, long time) {
        for (int i = 0; i < 3; i++) {
            float t = ((time - i * WAIT) % HOP + HOP) % HOP / (float) HOP, up = t < 0.5f ? (float) Math.sin(t * 2 * Math.PI) : 0;
            float land = t >= 0.5f && t < 0.68f ? (float) Math.sin((t - 0.5f) / 0.18f * Math.PI) : 0; // приземлился и чуть сплющился
            float cx = x + AndroidUtilities.dpf2(4.5f + 9 * i), cy = y + AndroidUtilities.dpf2(1.2f - 4.2f * up + 0.7f * land);
            canvas.save();
            canvas.scale(1 + 0.12f * land - 0.05f * up, 1 - 0.14f * land + 0.05f * up, cx, cy);
            bit(canvas, i, cx, cy, AndroidUtilities.dpf2(10), (i - 1) * 10 * up, alpha);
            canvas.restore();
        }
    }
}

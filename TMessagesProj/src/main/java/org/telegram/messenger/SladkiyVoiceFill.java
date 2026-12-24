package org.telegram.messenger;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.Random;

/**
 * SladkiyGram: прослушанная часть голосового наполняется материалом темы: глазурью, водой, светом или из-под неё летят лепестки.
 * Сами полоски остаются как были. Рисует {@link org.telegram.ui.Components.SeekBarWaveform}, близнец в вебе — voiceFill.ts.
 */
public final class SladkiyVoiceFill {

    public static final String KEY = "sweetWave";
    private static final int SYRUP = 0, WATER = 1, GLOW = 2, FLY = 3, MOST_BITS = 26;

    public static boolean on() {
        return SladkiyFeatures.bool(KEY, true) && SladkiyThemes.hasArt();
    }

    /** Из чего сделана тема. */
    private static int kind(String art) {
        switch (art) {
            case "ocean": case "rain": case "mint": case "watermelon": case "matcha": case "jungle":
                return WATER;
            case "neon": case "tokyo": case "space": case "aurora": case "desert": case "sunset": case "castle":
                return GLOW;
            case "sakura": case "autumn": case "lavender": case "newyear": case "halloween": case "light": case "cotton":
            case "park": case "pixel":
                return FLY;
            default: // шоколад, карамель, конфетка, ягоды, кофе
                return SYRUP;
        }
    }

    private static class Bit {
        float x, y, vx, vy, size, turn, spin, age, life;
        int piece;
    }

    private final SladkiyLive brush = new SladkiyLive();
    private final ArrayList<Bit> bits = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random random = new Random();
    private long last;
    private float time, since;
    private int kind;

    /**
     * Под полосками. Высоты полосок в dp, половинные; {@code front} — докуда дослушано, в пикселях.
     */
    public void behind(Canvas canvas, View parent, float[] heights, boolean reverse, float scale, float front, float cy, int color, float alpha, boolean playing) {
        SladkiyThemes.Sweet theme = SladkiyThemes.current();
        if (theme == null) return;
        kind = kind(theme.art);
        boolean calm = !SladkiyBurst.allowed();
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        if (playing && !calm) time += dt;
        brush.ready(parent);
        if (front > dpf2(1.5f)) {
            if (kind == GLOW) glow(canvas, heights, reverse, scale, front, cy, color, alpha);
            else body(canvas, heights, reverse, scale, front, cy, color, alpha);
        }
        if (playing && !calm) emit(dt, heights, reverse, scale, front, cy);
        for (int i = bits.size() - 1; i >= 0; i--) {
            Bit b = bits.get(i);
            b.age += dt;
            if (b.age >= b.life) {
                bits.remove(i);
                continue;
            }
            b.x += (b.vx + (float) Math.sin(b.age * 5 + b.turn) * dpf2(5)) * dt;
            b.y += b.vy * dt;
            b.turn += b.spin * dt;
        }
        if (parent != null && (playing && !calm || !bits.isEmpty())) parent.invalidate();
    }

    /** Поверх полосок: капля на краю и всё, что летит. */
    public void front(Canvas canvas, float front, float cy, int color, float alpha, boolean playing) {
        for (Bit b : bits) {
            float a = alpha * Math.min(1, (b.life - b.age) * 3) * Math.min(1, b.age * 8);
            if (kind == WATER) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dpf2(0.9f));
                paint.setColor(ColorUtils.setAlphaComponent(color, (int) (200 * a)));
                canvas.drawCircle(b.x, b.y, b.size * 0.22f, paint);
                paint.setStyle(Paint.Style.FILL);
            } else if (kind != FLY || !brush.drop(canvas, b.piece, b.x, b.y, b.size, b.turn, a)) {
                brush.light(canvas, color, b.x, b.y, b.size * 0.5f, a);
            }
        }
        if (front <= dpf2(1.5f)) return;
        float beat = playing ? 0.5f + 0.5f * (float) Math.sin(time * 6) : 0;
        paint.setStyle(Paint.Style.FILL);
        if (kind == GLOW) {
            brush.light(canvas, color, front, cy, dpf2(8 + 3 * beat), alpha * 0.8f);
            brush.light(canvas, Color.WHITE, front, cy, dpf2(3), alpha);
        } else if (kind != FLY) {
            float r = dpf2(3.1f + 0.5f * beat);
            paint.setColor(ColorUtils.setAlphaComponent(color, (int) (255 * alpha)));
            canvas.drawCircle(front, cy, r, paint);
            paint.setColor(ColorUtils.setAlphaComponent(Color.WHITE, (int) (150 * alpha))); // блик
            canvas.drawCircle(front - r * 0.3f, cy - r * 0.35f, r * 0.26f, paint);
        }
    }

    private static float height(float[] heights, int i, boolean reverse, float scale) {
        int n = reverse ? heights.length - 1 - i : i;
        return dpf2(n >= 0 && n < heights.length ? heights[n] : 0) * scale + dpf2(1);
    }

    /** Плавный силуэт вокруг полосок, у глазури снизу висят капли. */
    private void body(Canvas canvas, float[] heights, boolean reverse, float scale, float front, float cy, int color, float alpha) {
        float step = dpf2(3), pad = dpf2(kind == FLY ? 1.4f : 2), end = dpf2(3);
        int count = Math.min(heights.length, (int) Math.ceil(front / step) + 1);
        path.rewind();
        float px = -dpf2(1), py = cy - height(heights, 0, reverse, scale) - pad;
        path.moveTo(px, cy);
        path.lineTo(px, py);
        for (int i = 0; i < count; i++) {
            float x = Math.min(front, i * step + dpf2(1)), y = cy - edge(heights, i, reverse, scale, pad, end, front, x) + ripple(x, true);
            path.quadTo(px, py, (px + x) / 2, (py + y) / 2);
            px = x;
            py = y;
        }
        path.quadTo(px, py, front, cy - end);
        path.quadTo(front + end, cy, front, cy + end);
        px = front;
        py = cy + end;
        for (int i = count - 1; i >= 0; i--) {
            float x = Math.min(front, i * step + dpf2(1)), y = cy + edge(heights, i, reverse, scale, pad, end, front, x) + ripple(x, false);
            path.quadTo(px, py, (px + x) / 2, (py + y) / 2);
            px = x;
            py = y;
        }
        path.lineTo(-dpf2(1), py);
        path.close();
        if (kind == SYRUP) {
            for (int i = 2; i < count; i += 3 + i * 7 % 4) {
                float x = i * step + dpf2(1), grown = Math.min(1, (front - x) / dpf2(26));
                if (grown <= 0) break;
                float from = cy + height(heights, i, reverse, scale) * 0.6f, w = dpf2(1.5f + i * 5 % 3 * 0.35f);
                float to = cy + height(heights, i, reverse, scale) + pad + grown * dpf2(2.2f + i * 11 % 4) + (float) Math.sin(time * 1.7f + i) * dpf2(0.7f) * grown;
                path.addRoundRect(x - w, from, x + w, to, w, w, Path.Direction.CCW);
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ColorUtils.setAlphaComponent(color, (int) ((kind == FLY ? 44 : 76) * alpha)));
        canvas.drawPath(path, paint);
    }

    private float edge(float[] heights, int i, boolean reverse, float scale, float pad, float end, float front, float x) {
        float near = Math.min(1, (front - x) / dpf2(9)); // к краю сходится в каплю
        return end + (height(heights, i, reverse, scale) + pad - end) * near;
    }

    private float ripple(float x, boolean top) {
        return kind != WATER ? 0 : (float) Math.sin(x / dpf2(5.5f) - time * 5 + (top ? 0 : 2)) * dpf2(top ? 1.1f : 0.5f);
    }

    /** Полоски светятся, ярче всего там, где сейчас голос. */
    private void glow(Canvas canvas, float[] heights, boolean reverse, float scale, float front, float cy, int color, float alpha) {
        float step = dpf2(3);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int pass = 0; pass < 2; pass++) {
            paint.setStrokeWidth(dpf2(pass == 0 ? 7.5f : 4.4f));
            for (int i = 0; i < heights.length; i++) {
                float x = i * step + dpf2(1);
                if (x > front) break;
                float hot = Math.max(0, 1 - (front - x) / dpf2(34)), wave = 0.5f + 0.5f * (float) Math.sin(time * 3 - i * 0.45f);
                paint.setColor(ColorUtils.setAlphaComponent(color, (int) ((22 + 44 * hot + 12 * wave) * alpha)));
                float h = height(heights, i, reverse, scale);
                canvas.drawLine(x, cy - h, x, cy + h, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void emit(float dt, float[] heights, boolean reverse, float scale, float front, float cy) {
        since += dt;
        float every = kind == WATER ? 0.2f : kind == FLY ? 0.24f : 0.16f;
        if (kind == SYRUP || since < every || bits.size() >= MOST_BITS) return;
        since = 0;
        Bit b = new Bit();
        b.life = 0.8f + 0.6f * random.nextFloat();
        b.piece = random.nextInt(64);
        b.turn = 360 * random.nextFloat();
        b.spin = 200 * (random.nextFloat() - 0.5f);
        if (kind == WATER) { // пузырёк изнутри
            b.x = front * random.nextFloat();
            b.y = cy + dpf2(3);
            b.vy = -dpf2(9 + 7 * random.nextFloat());
            b.size = dpf2(4 + 5 * random.nextFloat());
            b.life = 0.7f + 0.4f * random.nextFloat();
        } else {
            float h = height(heights, (int) (front / dpf2(3)), reverse, scale);
            b.x = front;
            b.y = cy + h * (random.nextFloat() * 2 - 1);
            b.vx = -dpf2(6 + 18 * random.nextFloat());
            b.vy = dpf2(kind == FLY ? -9 + 22 * random.nextFloat() : -12 + 24 * random.nextFloat());
            b.size = dpf2(kind == FLY ? 7 + 4 * random.nextFloat() : 3 + 3 * random.nextFloat());
        }
        bits.add(b);
    }
}

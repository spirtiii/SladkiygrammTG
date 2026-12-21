package org.telegram.messenger;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import androidx.core.graphics.ColorUtils;

/**
 * SladkiyGram: конфета с иконки, нарисованная кодом, и её движения: собраться, прыгнуть с оборотом.
 * Все размеры — в радиусах шарика. Те же пропорции в res/drawable/sg_splash_icon.xml.
 */
public class SladkiyCandy {

    public static final int DARK = 0xFF241442;
    private static final int LIGHT = 0xFFC17BFF, DEEP = 0xFF6A2FD9, STRIPE = 0xFF8A4CE8;

    /** Наклон на иконке. */
    public static final float REST = -25.6f;
    private static final float STRIPE_STEP = 0.45f;
    private static final float STRIPE_COS = (float) Math.cos(Math.toRadians(68.3)), STRIPE_SIN = (float) Math.sin(Math.toRadians(68.3));

    /** Сколько длится сборка и когда в прыжке конфета касается земли, мс. */
    public static final int ASSEMBLE = 480, LAND = 380, JUMP = 760;

    /** Цвет полосок, обычно как на иконке. */
    public int stripe = STRIPE;

    // состояние кадра
    private float rotation, ball, wings, twist, roll, stripes, scaleX, scaleY;
    /** Высота прыжка: 0 — на земле, 1 — верхняя точка. */
    public float height;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG), shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wing = new Path();
    private final RectF rect = new RectF();

    public SladkiyCandy() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        wing.moveTo(0.8f, -0.19f);
        wing.lineTo(1.68f, -0.607f);
        wing.quadTo(1.86f, 0, 1.68f, 0.607f);
        wing.lineTo(0.8f, 0.19f);
        wing.close();
        rest();
    }

    public static Shader gradient(float width, float height) {
        return gradient(width, height, LIGHT, DEEP);
    }

    public static Shader gradient(float width, float height, int light, int deep) {
        return new LinearGradient(0, 0, width, height, light, deep, Shader.TileMode.CLAMP);
    }

    /** Цвета под тему: светлый и тёмный край фона, полоски. Для фиолетовых тем — родные, как на иконке. */
    public static int[] palette(int accent) {
        float[] hsv = new float[3];
        Color.colorToHSV(accent, hsv);
        float h = hsv[0], s = hsv[1], v = hsv[2];
        if (h >= 250 && h <= 285 && s > 0.35f) return new int[]{LIGHT, DEEP, STRIPE};
        return new int[]{
                readable(h + 8, s * 0.75f, Math.max(v, 0.92f), 2.2),
                readable(h - 4, Math.min(1f, s * 1.1f), v * 0.85f, 4),
                readable(h, s, v, 3)};
    }

    /** Конфета и название белые: делаем цвет сочнее, потом темнее, пока белое на нём не станет хорошо видно. */
    private static int readable(float h, float s, float v, double contrast) {
        float[] hsv = {(h + 360) % 360, s, v};
        int color = Color.HSVToColor(hsv);
        while (hsv[2] > 0.1f && ColorUtils.calculateContrast(0xFFFFFFFF, color) < contrast) {
            if (hsv[1] > 0.12f && hsv[1] < 0.8f) hsv[1] += 0.03f;
            else hsv[2] -= 0.02f;
            color = Color.HSVToColor(hsv);
        }
        return color;
    }

    // ---------- движения ----------

    public void rest() {
        rotation = REST;
        ball = wings = twist = stripes = scaleX = scaleY = 1f;
        roll = height = 0f;
    }

    /** Лёгкое покачивание на месте: phase в радианах, amount 0..1. */
    public void sway(double phase, float amount) {
        rest();
        rotation += (float) Math.sin(phase) * 6f * amount;
        height = (float) (1 - Math.cos(phase * 2)) * 0.06f * amount;
    }

    /** Шарик выскакивает и крутится, потом раскрываются фантик и полоски. */
    public void assemble(float ms) {
        rest();
        float p = part(ms, 0, 300), w = part(ms, 200, ASSEMBLE);
        ball = p <= 0 ? 0 : overshoot(p, 1.9f);
        rotation = REST - 200f * (1f - easeOut(part(ms, 0, 460)));
        wings = w <= 0 ? 0 : overshoot(w, 3f);
        stripes = easeOut(part(ms, 160, 420));
    }

    /** Присела, прыгнула с полным оборотом, приземлилась и спружинила. */
    public void jump(float ms) {
        rest();
        float crouch = (float) Math.sin(Math.PI * part(ms, 0, 90)) * 0.14f;
        scaleX = 1f + crouch;
        scaleY = 1f - crouch;
        if (ms > LAND) {
            float after = ms - LAND;
            float spring = (float) (Math.exp(-after / 85f) * Math.cos(after / 38f)) * 0.2f;
            scaleX = 1f + spring;
            scaleY = 1f - spring;
        } else if (ms > 90) {
            float air = part(ms, 90, LAND), turn = easeInOut(air);
            height = (float) Math.sin(Math.PI * air);
            rotation = REST + 360f * turn;
            roll = 2f * turn;
            twist = 0.55f + 0.45f * (float) Math.cos(air * Math.PI * 4);
            scaleX = 1f - height * 0.08f;
            scaleY = 1f + height * 0.08f;
        }
    }

    // ---------- рисование ----------

    /** @param r радиус шарика, вся конфета шире в 3,6 раза; jump — высота прыжка в пикселях. */
    public void draw(Canvas canvas, float cx, float cy, float r, float jump) {
        if (ball <= 0) return;
        float k = 1f - height * 0.45f;
        shadow.setColor((int) (255 * 0.28f * k * Math.min(1f, ball)) << 24 | 0x140830);
        rect.set(cx - r * 1.05f * k * scaleX, cy + r * (1.55f - 0.13f * k), cx + r * 1.05f * k * scaleX, cy + r * (1.55f + 0.13f * k));
        canvas.drawOval(rect, shadow);

        canvas.save();
        canvas.translate(cx, cy - height * jump);
        canvas.scale(scaleX, scaleY);
        canvas.rotate(rotation);
        canvas.scale(r * ball, r * ball);
        fill.setColor(0xFFFFFFFF);
        stroke.setColor(stripe);
        if (wings > 0) {
            for (int side = -1; side <= 1; side += 2) {
                canvas.save();
                canvas.scale(side, 1f);
                canvas.translate(0.8f, 0);
                canvas.scale(wings, twist);
                canvas.translate(-0.8f, 0);
                canvas.drawPath(wing, fill);
                stroke.setAlpha(90);
                stroke.setStrokeWidth(0.05f);
                for (int i = -1; i <= 1; i++) canvas.drawLine(1.08f, i * 0.16f, 1.5f, i * 0.36f, stroke);
                canvas.restore();
            }
        }
        canvas.drawCircle(0, 0, 1f, fill);
        if (stripes > 0) {
            stroke.setAlpha(255);
            float phase = roll - (float) Math.floor(roll);
            for (int i = -3; i <= 2; i++) {
                float x = (i + phase) * STRIPE_STEP;
                float size = Math.max(0, Math.min(1f, (0.9f - Math.abs(x)) / 0.4f)) * stripes; // к краю шарика полоска исчезает
                if (size < 0.03f) continue;
                float half = 0.6f * size;
                stroke.setStrokeWidth(0.22f * Math.min(1f, size * 1.6f));
                canvas.drawLine(x - STRIPE_COS * half, -STRIPE_SIN * half, x + STRIPE_COS * half, STRIPE_SIN * half, stroke);
            }
        }
        canvas.restore();
    }

    // ---------- одним цветом, для маленьких мест ----------

    private static Path flat;
    private static final Path placed = new Path();
    private static final android.graphics.Matrix place = new android.graphics.Matrix();

    /** Силуэт с прорезанными полосками, 100 единиц на радиус: на таких размерах кривые точные. */
    private static Path flat() {
        if (flat != null) return flat;
        Path p = new Path();
        p.addCircle(0, 0, 100, Path.Direction.CW);
        Path wing = new Path();
        for (int side = -1; side <= 1; side += 2) {
            wing.reset();
            wing.moveTo(80 * side, -19);
            wing.lineTo(168 * side, -60.7f);
            wing.quadTo(186 * side, 0, 168 * side, 60.7f);
            wing.lineTo(80 * side, 19);
            wing.close();
            p.op(wing, Path.Op.UNION);
        }
        Paint pen = new Paint();
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeWidth(22);
        for (int i = -1; i <= 1; i++) {
            float x = i * STRIPE_STEP * 100;
            Path line = new Path(), stripe = new Path();
            line.moveTo(x - STRIPE_COS * 60, -STRIPE_SIN * 60);
            line.lineTo(x + STRIPE_COS * 60, STRIPE_SIN * 60);
            pen.getFillPath(line, stripe);
            p.op(stripe, Path.Op.DIFFERENCE);
        }
        return flat = p;
    }

    /** @param r радиус шарика, angle — поворот от положения на иконке. */
    public static synchronized void drawFlat(Canvas canvas, float cx, float cy, float r, float angle, Paint paint) {
        // двигаем контур, а не холст: иначе вместе с ним исказится градиент пузыря
        place.setScale(r / 100f, r / 100f);
        place.postRotate(REST + angle);
        place.postTranslate(cx, cy);
        flat().transform(place, placed);
        canvas.drawPath(placed, paint);
    }

    /** Вместо крутилки: оборот, короткая остановка, снова оборот. size — место под крутилку. */
    public static void spin(Canvas canvas, float cx, float cy, float size, Paint paint) {
        float turn = part(android.os.SystemClock.elapsedRealtime() % 1100, 0, 900);
        float squeeze = 1f - 0.14f * (float) Math.sin(Math.PI * turn);
        drawFlat(canvas, cx, cy, size / 3.6f * squeeze, 360f * easeInOut(turn), paint);
    }

    // ---------- кривые ----------

    public static float part(float value, float from, float to) {
        return Math.max(0f, Math.min(1f, (value - from) / (to - from)));
    }

    public static float easeOut(float p) {
        return 1f - (1f - p) * (1f - p) * (1f - p);
    }

    public static float easeInOut(float p) {
        return p < 0.5f ? 4f * p * p * p : 1f - (2f - 2f * p) * (2f - 2f * p) * (2f - 2f * p) / 2f;
    }

    public static float overshoot(float p, float tension) {
        p -= 1f;
        return p * p * ((tension + 1f) * p + tension) + 1f;
    }
}

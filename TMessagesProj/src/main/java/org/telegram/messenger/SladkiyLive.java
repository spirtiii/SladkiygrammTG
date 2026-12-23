package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.WindowManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Random;

/**
 * SladkiyGram: живой слой поверх рисунка темы — гирлянда мигает, карамель стекает, звёзды мерцают. На касание предметы качаются
 * и роняют мелочь, на наклон телефона всё летит вбок.
 * Точки и рисунки собраны в sladkiy/art (live.json и ленты «имя-live.webp»). Та же логика в вебе — src/sladkiy/live.ts:
 * меняешь одно, меняй и другое. У каждого чата свой экземпляр.
 */
public class SladkiyLive {

    public static final String KEY = "liveBg", KEY_TOUCH = "liveTouch";

    private static final int W = 1080, H = 2400; // рисунок темы, все места в его пикселях
    private static final int FRAME_MS = 33; // тридцати кадров хватает, а батарея целее
    private static final double TAU = Math.PI * 2;
    private static final int NIGHT = 0xFF041318, WALL = 0xFF0D0916;

    /** Включено пользователем, а анимации не выключены в системе и в экономии заряда. */
    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true) && allowed();
    }

    /** Фон отвечает на касание и наклон. */
    public static boolean answers() {
        return SladkiyFeatures.bool(KEY_TOUCH, true);
    }

    private static boolean allowed() {
        return LiteMode.isEnabled(LiteMode.FLAG_CHAT_BACKGROUND) && SladkiyBurst.allowed();
    }

    // ---------- что оживает ----------

    private static class Point {
        final float[] v; // x, y и размеры, порядок как в live.json, цвет отдельно
        final int color;

        Point(JSONArray a) {
            float[] numbers = new float[a.length()];
            int n = 0, c = Color.WHITE;
            for (int i = 0; i < a.length(); i++) {
                Object o = a.opt(i);
                if (o instanceof String) c = Color.parseColor((String) o);
                else numbers[n++] = ((Number) o).floatValue();
            }
            numbers[0] *= W;
            numbers[1] *= H;
            v = numbers;
            color = c;
        }
    }

    private static class Life {
        final String art;
        final Point[] stars, pulse, glints, lamps, signs, smoke, drips, veils, toys;
        final int[][] cells;
        final JSONObject fall, drift, flies, meteor, touch;
        final Bitmap strip;

        Life(String art, JSONObject o, Bitmap strip) {
            this.art = art;
            this.strip = strip;
            JSONObject tall = o.optJSONObject("tall");
            if (tall == null) tall = new JSONObject();
            stars = points(tall, "stars");
            pulse = points(tall, "pulse");
            glints = points(tall, "glints");
            lamps = points(tall, "lamps");
            signs = points(tall, "signs");
            smoke = points(tall, "smoke");
            drips = points(tall, "drips");
            veils = points(tall, "veils");
            toys = points(tall, "toys");
            JSONArray c = o.optJSONArray("cells");
            cells = new int[c == null ? 0 : c.length()][];
            for (int i = 0; i < cells.length; i++) cells[i] = ints(c.optJSONArray(i));
            fall = o.optJSONObject("fall");
            drift = o.optJSONObject("drift");
            flies = o.optJSONObject("flies");
            meteor = o.optJSONObject("meteor");
            touch = o.optJSONObject("touch");
        }

        private static Point[] points(JSONObject o, String kind) {
            JSONArray a = o.optJSONArray(kind);
            Point[] out = new Point[a == null ? 0 : a.length()];
            for (int i = 0; i < out.length; i++) out[i] = new Point(a.optJSONArray(i));
            return out;
        }
    }

    private static int[] ints(JSONArray a) {
        int[] out = new int[a.length()];
        for (int i = 0; i < out.length; i++) out[i] = a.optInt(i);
        return out;
    }

    private static float at(JSONObject o, String key, int i) {
        return (float) o.optJSONArray(key).optDouble(i);
    }

    private static volatile Life current;
    private static String loading;
    private static JSONObject all;

    private static Life life(String art, View parent) {
        Life l = current;
        if (l != null && l.art.equals(art)) return l;
        if (!art.equals(loading)) {
            loading = art;
            Utilities.globalQueue.postRunnable(() -> {
                Life loaded = load(art);
                AndroidUtilities.runOnUIThread(() -> {
                    if (!art.equals(loading)) return;
                    current = loaded;
                    parent.invalidate();
                });
            });
        }
        return null;
    }

    static Life load(String art) {
        try {
            if (all == null) all = new JSONObject(new String(read("live.json"), "UTF-8"));
            JSONObject o = all.optJSONObject(art);
            if (o == null) return new Life(art, new JSONObject(), null);
            Bitmap strip = null;
            if (o.has("cells")) {
                byte[] b = read(art + "-live.webp");
                strip = BitmapFactory.decodeByteArray(b, 0, b.length);
            }
            return new Life(art, o, strip);
        } catch (Throwable e) {
            FileLog.e(e);
            return new Life(art, new JSONObject(), null);
        }
    }

    private static byte[] read(String name) throws Exception {
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("sladkiy_themes/" + name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    // ---------- кисти ----------

    private static Bitmap softSpot, flatSpot;

    /** Мягкое пятно света; {@code flat} — с ровной серединой, им гасим вывески. Цвет даёт кисть. */
    private static Bitmap spotBitmap(boolean flat) {
        Bitmap b = flat ? flatSpot : softSpot;
        if (b != null) return b;
        b = Bitmap.createBitmap(128, 128, Bitmap.Config.ALPHA_8);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(flat
                ? new RadialGradient(64, 64, 64, new int[]{0xFF000000, 0xF0000000, 0}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP)
                : new RadialGradient(64, 64, 64, new int[]{0xFF000000, 0x99000000, 0x2E000000, 0x0D000000, 0}, new float[]{0, 0.22f, 0.5f, 0.75f, 1}, Shader.TileMode.CLAMP));
        new Canvas(b).drawRect(0, 0, 128, 128, p);
        if (flat) flatSpot = b;
        else softSpot = b;
        return b;
    }

    private final Paint light = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF to = new RectF();
    private final Rect from = new Rect();

    private float lights = 1, objects = 1; // на главном экране рисунок приглушён, и живой слой тоже

    private void spot(Canvas canvas, int color, double x, double y, double rx, double ry, double alpha, boolean flat) {
        alpha *= flat ? objects : lights;
        if (alpha <= 0.01) return;
        light.setColor(color);
        light.setAlpha((int) (255 * Math.min(1, alpha)));
        to.set((float) (x - rx), (float) (y - ry), (float) (x + rx), (float) (y + ry));
        canvas.drawBitmap(spotBitmap(flat), null, to, light);
    }

    private void spot(Canvas canvas, int color, double x, double y, double rx, double ry, double alpha) {
        spot(canvas, color, x, y, rx, ry, alpha, false);
    }

    private void part(Canvas canvas, Life life, int cell, double x, double y, double k, double degrees, boolean flipped, double alpha) {
        part(canvas, life, cell, x, y, k, degrees, flipped, alpha, 1);
    }

    private void part(Canvas canvas, Life life, int cell, double x, double y, double k, double degrees, boolean flipped, double alpha, double squash) {
        int[] c = life.cells[cell];
        canvas.save();
        canvas.translate((float) x, (float) y);
        if (degrees != 0) canvas.rotate((float) degrees);
        canvas.scale((float) (flipped ? -k : k), (float) (k * squash));
        from.set(c[0], c[1], c[0] + c[2], c[1] + c[3]);
        to.set(-c[2] / 2f, -c[3] / 2f, c[2] / 2f, c[3] / 2f);
        image.setAlpha((int) (255 * alpha * objects));
        canvas.drawBitmap(life.strip, from, to, image);
        canvas.restore();
    }

    // ---------- кадр ----------

    private static class Particle {
        float x, y, size, speed, phase;
        float vx, vy; // толчок от пальца
        int cell;
    }

    private final Random random = new Random();
    private Particle[] falling, drifting;
    private Life drawn;
    private long started, last;
    private View view;
    private final Runnable again = () -> {
        if (view != null) view.invalidate();
    };

    /** Вызывается сразу после рисунка темы, пока действует его обрезка. */
    public void draw(View parent, Canvas canvas, Drawable wallpaper) {
        if (wallpaper instanceof SladkiyThemes.Art && enabled()) play(parent, canvas, wallpaper);
    }

    /** За списком чатов: рисунок прикрыт цветом фона на долю {@code veil}. */
    void drawBehind(View parent, Canvas canvas, Drawable wallpaper, float veil) {
        if (!allowed()) return;
        objects = Math.min(1, (1 - veil) * 1.25f);
        lights = Math.min(1, (1 - veil) * 2.1f);
        play(parent, canvas, wallpaper);
    }

    /** Одно из падающих украшений темы. @return false, если их у темы нет */
    boolean piece(Canvas canvas, int index, float x, float y, float size, float degrees, float alpha) {
        JSONArray cells = drawn == null || drawn.strip == null ? null : small(drawn);
        if (cells == null) return false;
        int cell = cells.optInt(index % cells.length());
        int[] c = drawn.cells[cell];
        part(canvas, drawn, cell, x, y, size / Math.max(c[2], c[3]), degrees, false, alpha);
        return true;
    }

    /** Кисть без рисунка: только украшения нынешней темы, чтобы сыпать ими где угодно. @return false, пока они не загрузились */
    boolean ready(View parent) {
        SladkiyThemes.Sweet s = SladkiyThemes.current();
        drawn = s == null ? null : life(s.art, parent);
        return drawn != null;
    }

    /** То же, что {@link #piece}, а у шоколада и карамели — капля. Круглое не вертится. */
    boolean drop(Canvas canvas, int index, float x, float y, float size, float degrees, float alpha) {
        Life life = drawn;
        if (life == null || life.strip == null) return false;
        if (small(life) == null) {
            if (life.drips.length == 0) return false;
            int cell = life.cells.length - 1;
            int[] c = life.cells[cell];
            part(canvas, life, cell, x, y, size * 0.8 / Math.max(c[2], c[3]), 0, false, alpha);
            return true;
        }
        return piece(canvas, index, x, y, size, life.fall != null && life.fall.optDouble("spin", 40) == 0 ? 0 : degrees, alpha);
    }

    /** Пузырьки всплывают, остальное падает. */
    boolean rises() {
        return drawn != null && drawn.fall != null && at(drawn.fall, "speed", 0) < 0;
    }

    /** Чем сыплет тема: лепестки, снежинки, пузырьки. null — только огоньки. */
    private static JSONArray small(Life life) {
        JSONObject o = life.touch != null ? life.touch : life.fall;
        return o == null ? null : o.optJSONArray("cells");
    }

    /** Мягкий огонёк. */
    void light(Canvas canvas, int color, float x, float y, float r, float alpha) {
        spot(canvas, color, x, y, r, r, alpha);
    }

    private void play(View parent, Canvas canvas, Drawable wallpaper) {
        view = parent;
        Life life = life(((SladkiyThemes.Art) wallpaper).theme.art, parent);
        if (life == null) { // ещё читается с диска
            parent.removeCallbacks(again);
            parent.postDelayed(again, 100);
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (life != drawn) {
            drawn = life;
            falling = drifting = null;
            swings.clear();
            bits.clear();
            throwns.clear();
            started = last = now;
        }
        double dt = Math.min(0.1, (now - last) / 1000.0);
        last = now;
        Rect b = wallpaper.getBounds();
        place.set(b);
        art = (SladkiyThemes.Art) wallpaper;
        wind = answers() ? Tilt.read(parent) : 0;
        canvas.save();
        canvas.translate(b.left, b.top);
        canvas.scale(b.width() / (float) W, b.height() / (float) H);
        frame(canvas, life, 100 + (now - started) / 1000.0, dt);
        canvas.restore();
        // один таймер на чат: лишние перерисовки фона не должны его умножать
        parent.removeCallbacks(again);
        parent.postDelayed(again, swings.isEmpty() && bits.isEmpty() && throwns.isEmpty() && SladkiyBeat.on == 0 ? FRAME_MS : FRAME_MS / 2);
    }

    /** Число от 0 до 1, одно и то же для пары номеров. */
    private static double hash(int i, int salt) {
        double n = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
        return n - Math.floor(n);
    }

    private static double wave(double t) {
        return 0.5 + 0.5 * Math.sin(t);
    }

    private int danced;

    /** Под музыку: кто-то из предметов кивает, а мелочь подлетает. */
    private void danceOn(Life life) {
        if (danced == SladkiyBeat.count || view == null || art == null) return;
        danced = SladkiyBeat.count;
        if (life.toys.length > 0 && danced % 2 == 0) swing(life.toys[danced / 2 * 7 % life.toys.length], danced % 4 == 0 ? 0.55f : -0.55f);
        float up = 150 * SladkiyBeat.hit * (danced % 2 == 0 ? 1 : 0.5f);
        for (Particle[] list : new Particle[][]{falling, drifting}) {
            if (list != null) for (Particle p : list) p.vy = clamp(p.vy - Math.signum(p.speed) * up * (0.5f + 0.5f * (float) hash((int) p.size, danced)));
        }
    }

    /** Мягкие волны света у нижнего края поднимаются с громкостью. */
    private void glow(Canvas canvas, double t) {
        if (art == null) return;
        double power = SladkiyBeat.on * (0.35 + 0.65 * SladkiyBeat.loud);
        for (int i = 0; i < 5; i++) {
            double v = wave(t * 1.4 + i * 2.1) * 0.6 + SladkiyBeat.hit * (SladkiyBeat.count % 5 == i ? 0.9 : 0.4);
            spot(canvas, i % 2 == 0 ? art.theme.accent : art.theme.out1, W * (i + 0.5) / 5, H, W * 0.27, H * (0.09 + 0.17 * v) * (0.5 + SladkiyBeat.loud), power * (0.2 + 0.3 * v));
        }
    }

    void frame(Canvas canvas, Life life, double t, double dt) {
        SladkiyBeat.step();
        // пока играет музыка, всё движется быстрее и вспыхивает на ударах
        final double on = SladkiyBeat.on, hit = SladkiyBeat.hit * on;
        t += SladkiyBeat.dance;
        dt *= 1 + on * SladkiyBeat.loud * 0.9;
        if (on > 0.3) danceOn(life);
        swing(canvas);
        if (on > 0) glow(canvas, t); // после качания: оно перерисовывает кусок рисунка
        for (int i = 0; i < life.veils.length; i++) { // сияние и туман переливаются
            Point p = life.veils[i];
            double v = wave(t * (0.45 + 0.2 * hash(i, 1)) + i * 1.7);
            spot(canvas, p.color, p.v[0] + Math.sin(t * 0.16 + i * 2) * p.v[2] * 0.3, p.v[1] + Math.sin(t * 0.23 + i) * p.v[3] * 0.12, p.v[2] * (1 + 0.16 * v), p.v[3] * (1 + 0.22 * hit), 0.05 + 0.24 * v + 0.2 * hit);
        }
        for (Point p : life.pulse) {
            double v = wave(t * 1.1), r = p.v[2] * (1 + 0.08 * v + 0.26 * hit);
            spot(canvas, p.color, p.v[0], p.v[1], r, r, 0.08 + 0.26 * v + 0.34 * hit);
        }
        for (int i = 0; i < life.stars.length; i++) {
            Point p = life.stars[i];
            double v = Math.pow(wave(t * (0.7 + 0.7 * hash(i, 1)) + hash(i, 2) * TAU), 3), q = p.v[2] * (0.6 + 0.4 * v);
            if (hash(i, SladkiyBeat.count) > 0.55) v = Math.max(v, hit); // на каждый удар вспыхивают разные
            spot(canvas, p.color, p.v[0], p.v[1], q * 7, q * 7, v * 0.55);
            spot(canvas, p.color, p.v[0], p.v[1], q * 17, q * 1.3, v);
            spot(canvas, p.color, p.v[0], p.v[1], q * 1.3, q * 17, v);
        }
        for (int i = 0; i < life.glints.length; i++) {
            Point p = life.glints[i];
            double v = Math.pow(wave(t * (1 + hash(i, 1)) + hash(i, 2) * TAU), 3);
            if (hash(i, SladkiyBeat.count) > 0.6) v = Math.max(v, hit);
            spot(canvas, p.color, p.v[0] + Math.sin(t * 0.5 + i) * 14, p.v[1], p.v[2], p.v[3], v * 0.95);
        }
        for (Point p : life.smoke) {
            for (int n = 0; n < 5; n++) {
                double age = (t / 5 + n / 5.0) % 1, q = p.v[2] * (0.6 + 2 * age);
                spot(canvas, 0xFFDFF3F5, p.v[0] + Math.sin(age * 5 + n) * 9 + age * 26, p.v[1] - age * 120, q, q, 0.4 * Math.sin(age * Math.PI));
            }
        }
        for (Point p : life.lamps) {
            double v = Math.pow(0.5 + 0.5 * Math.cos(TAU * (t / 3.4 - p.v[3] / 4)), 2), q = p.v[2], tall = q > 12 ? 1.35 : 1; // большие лампочки вытянуты вниз
            v += ((((int) p.v[3] + SladkiyBeat.count) % 2 == 0 ? 0.25 + 0.75 * SladkiyBeat.hit : 0.12) - v) * on;
            spot(canvas, NIGHT, p.v[0], p.v[1], q * 1.8, q * 1.8 * tall, 0.62 * (1 - v), true);
            spot(canvas, p.color, p.v[0], p.v[1], q * 6, q * 6, 0.75 * v);
            spot(canvas, Color.WHITE, p.v[0], p.v[1], q * 1.5, q * 1.5 * tall, 0.85 * v);
        }
        for (int i = 0; i < life.signs.length; i++) {
            Point p = life.signs[i];
            double off = flicker(t + 5 * i, 13 + 4 * i);
            off += (((i + SladkiyBeat.count) % 2 == 0 ? 0 : 0.85 * (1 - SladkiyBeat.hit)) - off) * on;
            spot(canvas, WALL, p.v[0], p.v[1], p.v[2], p.v[2], 0.8 * off, true);
        }
        if (life.meteor != null) meteor(canvas, life.meteor.optDouble("every"), t);
        for (int i = throwns.size() - 1; i >= 0; i--) {
            if (!thrown(canvas, throwns.get(i))) throwns.remove(i);
        }
        if (life.flies != null) flies(canvas, life.flies, t);
        if (life.strip == null) {
            bits(canvas, life, dt);
            return;
        }
        for (int i = 0; i < life.drips.length; i++) drip(canvas, life, i, life.drips[i].v, t);
        if (life.drift != null) drift(canvas, life, life.drift, t, dt);
        if (life.fall != null) fall(canvas, life, life.fall, t, dt);
        bits(canvas, life, dt);
    }

    /** Насколько вывеска погасла: раз в period секунд дважды моргнёт, погаснет и загорится. */
    private static double flicker(double t, double period) {
        double s = t % period;
        if (s < 0.09 || s > 0.38 && s < 0.46) return 1;
        if (s > 0.8 && s < 2) return s < 1.85 ? 1 : (2 - s) / 0.15;
        return 0.05 + 0.05 * Math.sin(t * 2.3);
    }

    /** Натёк медленно тянется вниз, роняет каплю и подбирается обратно. */
    private void drip(Canvas canvas, Life life, int i, float[] p, double t) {
        float x = p[0], y = p[1], w = p[2], h = p[3], thick = p[4];
        double grow = 8, period = 15 + 8 * hash(i, 3), s = (t + period * hash(i, 4)) % period, most = thick * 1.5;
        double away = s - grow; // сколько секунд назад упала капля
        float length = (float) (away < 0 ? most * Math.pow(s / grow, 2) : most * Math.exp(-7 * away));
        image.setAlpha((int) (255 * objects));
        if (length > 0.5f) {
            int[] c = life.cells[(int) p[5]];
            from.set(c[0], c[1], c[0] + c[2], c[1] + 2);
            to.set(x - w / 2, y, x + w / 2, y + length + 1);
            canvas.drawBitmap(life.strip, from, to, image);
            from.set(c[0], c[1], c[0] + c[2], c[1] + c[3]);
            to.set(x - w / 2, y + length, x + w / 2, y + length + h);
            canvas.drawBitmap(life.strip, from, to, image);
        }
        if (away >= 0) {
            double fallen = y + h * 0.62 + most + 750 * away * away;
            if (fallen < H + 100) part(canvas, life, life.cells.length - 1, x, fallen, thick * 0.62 * Math.min(1, 0.6 + 4 * away) / 60, 0, false, 1);
        }
    }

    private void meteor(Canvas canvas, double every, double t) {
        int n = (int) (t / every);
        double s = (t % every) / 0.9;
        if (s > 1) return;
        double alpha = Math.sin(Math.PI * s);
        canvas.save();
        canvas.translate((float) (W * (0.45 + 0.6 * hash(n, 5)) - s * 620), (float) (H * (0.06 + 0.4 * hash(n, 6)) + s * 270));
        canvas.rotate((float) -Math.toDegrees(Math.atan2(270, 620)));
        spot(canvas, 0xFFDFE5FF, 130, 0, 150, 3, alpha);
        spot(canvas, Color.WHITE, 0, 0, 12, 12, alpha);
        canvas.restore();
    }

    private void flies(Canvas canvas, JSONObject f, double t) {
        int color = Color.parseColor(f.optString("color"));
        for (int i = 0, n = f.optInt("n"); i < n; i++) {
            double x = W * hash(i, 1) + wind * 70 + Math.sin(t * 0.21 + i) * 90 + Math.sin(t * 0.5 + i * 2.1) * 34;
            double y = H * hash(i, 2) + Math.cos(t * 0.17 + i * 1.7) * 90 + Math.sin(t * 0.43 + i) * 34;
            double v = Math.pow(wave(t * (0.6 + 0.5 * hash(i, 3)) + i), 2);
            if (hash(i, SladkiyBeat.count) > 0.5) v = Math.max(v, SladkiyBeat.hit * SladkiyBeat.on);
            double r = at(f, "size", 0) + (at(f, "size", 1) - at(f, "size", 0)) * hash(i, 4);
            spot(canvas, color, x, y, r * 9, r * 9, 0.5 * v);
            spot(canvas, 0xFFFFF8E0, x, y, r * 1.8, r * 1.8, v);
        }
    }

    private float between(JSONObject o, String key, float k) {
        return at(o, key, 0) + (at(o, key, 1) - at(o, key, 0)) * k;
    }

    private void drift(Canvas canvas, Life life, JSONObject d, double t, double dt) {
        if (drifting == null) {
            int[] cells = ints(d.optJSONArray("cells"));
            drifting = new Particle[d.optInt("n")];
            for (int i = 0; i < drifting.length; i++) {
                Particle p = drifting[i] = new Particle();
                p.x = W * (i + random.nextFloat()) / drifting.length;
                p.y = H * between(d, "y", ((i * 2) % drifting.length + random.nextFloat()) / drifting.length);
                p.size = between(d, "size", random.nextFloat());
                p.speed = between(d, "speed", random.nextFloat());
                p.cell = cells[i % cells.length];
            }
        }
        boolean keep = d.optBoolean("keep"), flap = d.optBoolean("flap"); // рыбки смотрят вперёд, мыши машут крыльями
        for (int i = 0; i < drifting.length; i++) {
            Particle p = drifting[i];
            p.x += (p.speed + (keep || flap ? Math.abs(p.vx) * 1.4 : p.vx)) * dt;
            p.y += p.vy * dt;
            slow(p, dt);
            float half = p.size * 0.7f;
            if (p.x - half > W || p.x + half * 2 < 0 || p.y < -H * 0.1f || p.y > H * 1.1f) {
                p.x = -half;
                p.y = H * between(d, "y", random.nextFloat());
                p.vx = p.vy = 0;
            }
            double bob = keep ? Math.sin(t * 0.9 + i * 2) * 16 : flap ? Math.sin(t * 1.3 + i * 2) * 26 : 0;
            part(canvas, life, p.cell, p.x, p.y + bob, p.size / 440 * (1 + 0.07 * SladkiyBeat.hit * SladkiyBeat.on), 0, !keep && i % 2 == 1, d.optDouble("alpha"),
                    flap ? 0.4 + 0.6 * Math.abs(Math.sin(t * 7 + i * 1.3)) : 1);
        }
    }

    private void fall(Canvas canvas, Life life, JSONObject f, double t, double dt) {
        if (falling == null) {
            int[] cells = ints(f.optJSONArray("cells"));
            falling = new Particle[f.optInt("n")];
            for (int i = 0; i < falling.length; i++) {
                float near = random.nextFloat(); // ближние крупнее и быстрее
                Particle p = falling[i] = new Particle();
                p.x = W * random.nextFloat();
                p.y = H * random.nextFloat();
                p.size = between(f, "size", near * near);
                p.speed = between(f, "speed", near);
                p.phase = (float) (random.nextFloat() * TAU);
                p.cell = cells[random.nextInt(cells.length)];
            }
        }
        double sway = f.optDouble("sway"), spin = f.optDouble("spin"), alpha = f.optDouble("alpha");
        boolean slip = f.optBoolean("slip");
        for (int i = 0; i < falling.length; i++) {
            Particle p = falling[i];
            // капля ползёт по стеклу рывками, пузырёк всплывает: при наклоне он уходит в другую сторону
            double step = p.speed * (slip ? 0.06 + 2 * Math.pow(Math.max(0, Math.sin(t * 0.8 + p.phase)), 3) : 1);
            p.x += (step * wind * (slip ? 0.45 : 1.6) + p.vx) * dt;
            p.y += (step + p.vy) * dt;
            slow(p, dt);
            double edge = p.size + sway;
            if (p.y - p.size > H || p.y + p.size < -40) {
                p.y = p.speed > 0 ? -p.size : H + p.size;
                p.x = W * random.nextFloat();
                p.vx = p.vy = 0;
            }
            if (p.x < -edge) p.x += W + 2 * edge;
            else if (p.x > W + edge) p.x -= W + 2 * edge;
            if (slip) spot(canvas, 0xFFDCEBFF, p.x, p.y - p.size * 2.3, p.size * 0.16, p.size * 2.3, 0.4);
            int[] c = life.cells[p.cell];
            part(canvas, life, p.cell, p.x + Math.sin(t * 0.7 + p.phase) * sway, p.y, p.size / Math.max(c[2], c[3]) * (1 + 0.22 * SladkiyBeat.hit * SladkiyBeat.on),
                    spin == 0 ? slip ? -wind * 20 : 0 : Math.toDegrees(p.phase) + spin * t * (i % 2 == 1 ? 1 : -1), false, alpha);
        }
    }

    private static void slow(Particle p, double dt) {
        double k = Math.exp(-2.4 * dt);
        p.vx *= k;
        p.vy *= k;
    }

    // ---------- касание ----------

    private static final int MOST_BITS = 40;

    /** Предмет, который качается: кусок картины вокруг него гнётся, к краям сходя на нет. */
    private static class Swing {
        Point toy;
        long started;
        float power;
        Bitmap patch;
        int left, top;
        float[] mesh;
    }

    /** Мелочь из-под пальца. */
    private static class Bit {
        float x, y, vx, vy, size, turn, spin, age, life;
        int cell;
    }

    /** Звезда, брошенная пальцем. */
    private static class Thrown {
        float x, y, dx, dy;
        long started;
    }

    private final ArrayList<Swing> swings = new ArrayList<>();
    private final ArrayList<Bit> bits = new ArrayList<>();
    private final ArrayList<Thrown> throwns = new ArrayList<>();
    private final RectF place = new RectF(); // где на экране лежит рисунок
    private SladkiyThemes.Art art;
    private float wind; // −1 … 1, куда наклонён телефон
    private boolean following, moved;
    private float downX, downY, lastX, lastY;
    private int poured;

    /**
     * Только смотрим на касание, чату оно не мешает. {@code empty} — палец попал на пустое место между сообщениями.
     * Координаты те же, что у вида с рисунком.
     */
    public void touch(MotionEvent e, boolean empty) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            following = empty && art != null && view != null && place.width() > 0 && SystemClock.elapsedRealtime() - last < 500 && answers() && enabled();
            moved = false;
            poured = 0;
        }
        if (!following) return;
        float x = (e.getX() - place.left) * W / place.width(), y = (e.getY() - place.top) * H / place.height();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = x;
                downY = lastY = y;
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(x - downX, y - downY) > 60) moved = true;
                if (moved && Math.hypot(x - lastX, y - lastY) > 70) {
                    push(x, y, (x - lastX) * 5, (y - lastY) * 5, 260);
                    if (poured++ < 9) pour(x, y, 1, 90);
                    lastX = x;
                    lastY = y;
                }
                break;
            case MotionEvent.ACTION_UP:
                following = false;
                long held = e.getEventTime() - e.getDownTime();
                if (!moved && held < 400) tap(x, y);
                else if (moved && held < 700 && Math.hypot(x - downX, y - downY) > 200) fling(x, y);
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                following = false;
                break;
        }
    }

    private void tap(float x, float y) {
        if (drawn == null) return;
        Point toy = null;
        double best = 1;
        for (Point p : drawn.toys) {
            double d = Math.hypot(p.v[0] - x, p.v[1] - y) / Math.max(70, p.v[2]);
            if (d < best) {
                best = d;
                toy = p;
            }
        }
        if (toy != null) swing(toy, x < toy.v[0] ? 1 : -1);
        push(x, y, 0, 0, 380);
        pour(x, y, toy != null ? 5 : 8, 240);
        view.invalidate();
    }

    private void fling(float x, float y) {
        if (drawn == null || drawn.meteor == null || !throwns.isEmpty() && SystemClock.elapsedRealtime() - throwns.get(throwns.size() - 1).started < 500) return;
        double d = Math.hypot(x - downX, y - downY);
        Thrown s = new Thrown();
        s.x = downX;
        s.y = downY;
        s.dx = (float) ((x - downX) / d);
        s.dy = (float) ((y - downY) / d);
        s.started = SystemClock.elapsedRealtime();
        throwns.add(s);
        view.invalidate();
    }

    private boolean thrown(Canvas canvas, Thrown s) {
        double age = (SystemClock.elapsedRealtime() - s.started) / 900.0;
        if (age > 1) return false;
        double alpha = Math.sin(Math.PI * Math.pow(age, 0.7)), way = 1150 * (1 - Math.pow(1 - age, 2));
        canvas.save();
        canvas.translate((float) (s.x + s.dx * way), (float) (s.y + s.dy * way));
        canvas.rotate((float) Math.toDegrees(Math.atan2(s.dy, s.dx)));
        spot(canvas, 0xFFDFE5FF, -170, 0, 200, 4, alpha);
        spot(canvas, Color.WHITE, 0, 0, 15, 15, alpha);
        spot(canvas, Color.WHITE, 0, 0, 46, 46, 0.4 * alpha);
        canvas.restore();
        return true;
    }

    /** Разогнать падающее вокруг пальца; без направления — в стороны от него. */
    private void push(float x, float y, float vx, float vy, float r) {
        for (Particle[] list : new Particle[][]{falling, drifting}) {
            if (list == null) continue;
            for (Particle p : list) {
                float dx = p.x - x, dy = p.y - y, d = (float) Math.hypot(dx, dy);
                if (d > r) continue;
                float k = 1 - d / r;
                boolean aside = vx == 0 && vy == 0;
                p.vx = clamp(p.vx + (aside ? dx / Math.max(20, d) * 620 * k : vx * k));
                p.vy = clamp(p.vy + (aside ? dy / Math.max(20, d) * 620 * k : vy * k));
            }
        }
    }

    private static float clamp(float v) {
        return Math.max(-900, Math.min(900, v));
    }

    private void pour(float x, float y, int n, float power) {
        JSONArray cells = drawn == null || drawn.strip == null ? null : small(drawn);
        JSONObject from = drawn == null ? null : drawn.touch != null ? drawn.touch : drawn.fall;
        for (int i = 0; i < n && bits.size() < MOST_BITS; i++) {
            Bit b = new Bit();
            double a = TAU * (i + random.nextFloat()) / n, v = power * (0.5 + random.nextFloat());
            b.x = x;
            b.y = y;
            b.vx = (float) (Math.cos(a) * v);
            b.vy = (float) (Math.sin(a) * v);
            b.cell = -1;
            b.life = 1.1f + 0.6f * random.nextFloat();
            b.size = 5 + 6 * random.nextFloat();
            if (cells != null) {
                b.cell = cells.optInt(random.nextInt(cells.length()));
                b.size = Math.max(22, between(from, "size", 0.3f + 0.7f * random.nextFloat()));
            } else if (drawn != null && drawn.drips.length > 0) { // шоколад и карамель роняют капли
                b.cell = drawn.cells.length - 1;
                b.size = 26 + 20 * random.nextFloat();
            } else {
                b.life *= 0.75f;
            }
            boolean round = cells == null || from.optDouble("spin", 40) == 0;
            b.turn = round ? 0 : 360 * random.nextFloat();
            b.spin = round ? 0 : 260 * (random.nextFloat() - 0.5f);
            bits.add(b);
        }
    }

    private void bits(Canvas canvas, Life life, double dt) {
        boolean up = life.fall != null && at(life.fall, "speed", 0) < 0; // пузырьки всплывают
        for (int i = bits.size() - 1; i >= 0; i--) {
            Bit b = bits.get(i);
            b.age += dt;
            if (b.age > b.life) {
                bits.remove(i);
                continue;
            }
            double drag = Math.exp(-1.6 * dt);
            b.vx = (float) (b.vx * drag + wind * 260 * dt);
            b.vy = (float) (b.vy * drag + (up ? -420 : b.cell < 0 ? 60 : 560) * dt);
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            b.turn += b.spin * dt;
            double alpha = Math.min(1, (b.life - b.age) * 2.6) * Math.min(1, b.age * 14);
            if (b.cell < 0) {
                spot(canvas, art.theme.accent, b.x, b.y, b.size * 5, b.size * 5, alpha * 0.8);
                spot(canvas, Color.WHITE, b.x, b.y, b.size, b.size, alpha);
            } else {
                int[] c = life.cells[b.cell];
                part(canvas, life, b.cell, b.x, b.y, b.size / Math.max(c[2], c[3]), b.turn, false, alpha);
            }
        }
    }

    private static final int MESH = 14;

    private void swing(Point toy, float side) {
        for (Swing s : swings) {
            if (s.toy == toy) { // уже качается — подтолкнём
                if (Math.abs(side) < 1 && SystemClock.elapsedRealtime() - s.started < 900) return;
                s.started = SystemClock.elapsedRealtime();
                s.power = side;
                return;
            }
        }
        Bitmap picture = art.getBitmap();
        if (picture == null || picture.isRecycled() || swings.size() > 3) return;
        float k = picture.getWidth() / (float) W, reach = toy.v[2] * 1.6f;
        Swing s = new Swing();
        s.left = Math.max(0, (int) ((toy.v[0] - reach) * k));
        s.top = Math.max(0, (int) ((toy.v[1] - reach) * k));
        int right = Math.min(picture.getWidth(), (int) ((toy.v[0] + reach) * k)), bottom = Math.min(picture.getHeight(), (int) ((toy.v[1] + reach) * k));
        if (right - s.left < 8 || bottom - s.top < 8) return;
        try {
            s.patch = Bitmap.createBitmap(picture, s.left, s.top, right - s.left, bottom - s.top);
        } catch (Throwable e) { // не хватило памяти — просто не качнётся
            FileLog.e(e);
            return;
        }
        s.toy = toy;
        s.power = side;
        s.started = SystemClock.elapsedRealtime();
        s.mesh = new float[(MESH + 1) * (MESH + 1) * 2];
        swings.add(s);
    }

    private void swing(Canvas canvas) {
        for (int n = swings.size() - 1; n >= 0; n--) {
            Swing s = swings.get(n);
            double age = (SystemClock.elapsedRealtime() - s.started) / 1000.0;
            if (age > 2) {
                swings.remove(n);
                continue;
            }
            float r = s.toy.v[2], x = s.toy.v[0], y = s.toy.v[1], k = W / (float) art.getBitmap().getWidth();
            double turn = s.power * Math.toRadians(13) * Math.min(1, 150 / r) * Math.sin(TAU * 1.7 * age) * Math.exp(-2.4 * age);
            double grow = 0.055 * Math.sin(TAU * 2.3 * age) * Math.exp(-3.4 * age);
            for (int i = 0, v = 0; i <= MESH; i++) {
                for (int j = 0; j <= MESH; j++) {
                    double dx = (s.left + s.patch.getWidth() * j / (double) MESH) * k - x, dy = (s.top + s.patch.getHeight() * i / (double) MESH) * k - y;
                    double q = Math.max(0, Math.min(1, (1.6 - Math.hypot(dx, dy) / r) / 0.75)), w = q * q * (3 - 2 * q);
                    double cos = Math.cos(turn * w) * (1 + grow * w), sin = Math.sin(turn * w) * (1 + grow * w);
                    s.mesh[v++] = (float) (x + dx * cos - dy * sin);
                    s.mesh[v++] = (float) (y + dx * sin + dy * cos);
                }
            }
            image.setAlpha(255);
            image.setColorFilter(art.getColorFilter()); // на экране блокировки рисунок затемнён
            canvas.drawBitmapMesh(s.patch, MESH, MESH, s.mesh, 0, null, 0, image);
            image.setColorFilter(null);
        }
    }

    // ---------- наклон ----------

    /** Один датчик на всех: включается с первым кадром живого фона и сам гаснет через секунду после последнего. */
    private static class Tilt implements SensorEventListener {
        private static final Tilt ONE = new Tilt();
        private static float value;
        private static boolean on;
        private static long asked;
        private static int rotation;

        static float read(View v) {
            asked = SystemClock.elapsedRealtime();
            if (!on) {
                SensorManager m = manager();
                Sensor s = m == null ? null : m.getDefaultSensor(Sensor.TYPE_GRAVITY);
                if (s == null && m != null) s = m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                if (s == null) return 0;
                WindowManager w = (WindowManager) v.getContext().getSystemService(android.content.Context.WINDOW_SERVICE);
                rotation = w == null ? Surface.ROTATION_0 : w.getDefaultDisplay().getRotation();
                on = m.registerListener(ONE, s, SensorManager.SENSOR_DELAY_UI);
                if (on) AndroidUtilities.runOnUIThread(Tilt::check, 1000);
            }
            return value;
        }

        private static void check() {
            if (SystemClock.elapsedRealtime() - asked < 1000) {
                AndroidUtilities.runOnUIThread(Tilt::check, 1000);
                return;
            }
            manager().unregisterListener(ONE);
            on = false;
        }

        private static SensorManager manager() {
            return (SensorManager) ApplicationLoader.applicationContext.getSystemService(android.content.Context.SENSOR_SERVICE);
        }

        @Override
        public void onSensorChanged(SensorEvent e) {
            float x = e.values[0], y = e.values[1];
            float side = rotation == Surface.ROTATION_90 ? y : rotation == Surface.ROTATION_270 ? -y : rotation == Surface.ROTATION_180 ? x : -x;
            float to = Math.max(-1, Math.min(1, side / 7f));
            if (Math.abs(to) < 0.08f) to = 0; // в руке телефон никогда не стоит ровно
            value += (to - value) * 0.12f;
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    }
}

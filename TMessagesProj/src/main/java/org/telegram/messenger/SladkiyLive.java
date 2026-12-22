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
import android.os.SystemClock;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Random;

/**
 * SladkiyGram: живой слой поверх рисунка темы — гирлянда мигает, карамель стекает, звёзды мерцают.
 * Точки и рисунки собраны в sladkiy/art (live.json и ленты «имя-live.webp»). Та же логика в вебе — src/sladkiy/live.ts:
 * меняешь одно, меняй и другое. У каждого чата свой экземпляр.
 */
public class SladkiyLive {

    public static final String KEY = "liveBg";

    private static final int W = 1080, H = 2400; // рисунок темы, все места в его пикселях
    private static final int FRAME_MS = 33; // тридцати кадров хватает, а батарея целее
    private static final double TAU = Math.PI * 2;
    private static final int NIGHT = 0xFF041318, WALL = 0xFF0D0916;

    /** Включено пользователем, а анимации не выключены в системе и в экономии заряда. */
    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true) && allowed();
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
        final Point[] stars, pulse, glints, lamps, signs, smoke, drips;
        final int[][] cells;
        final JSONObject fall, drift, flies, meteor;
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
            JSONArray c = o.optJSONArray("cells");
            cells = new int[c == null ? 0 : c.length()][];
            for (int i = 0; i < cells.length; i++) cells[i] = ints(c.optJSONArray(i));
            fall = o.optJSONObject("fall");
            drift = o.optJSONObject("drift");
            flies = o.optJSONObject("flies");
            meteor = o.optJSONObject("meteor");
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
        int[] c = life.cells[cell];
        canvas.save();
        canvas.translate((float) x, (float) y);
        if (degrees != 0) canvas.rotate((float) degrees);
        canvas.scale((float) (flipped ? -k : k), (float) k);
        from.set(c[0], c[1], c[0] + c[2], c[1] + c[3]);
        to.set(-c[2] / 2f, -c[3] / 2f, c[2] / 2f, c[3] / 2f);
        image.setAlpha((int) (255 * alpha * objects));
        canvas.drawBitmap(life.strip, from, to, image);
        canvas.restore();
    }

    // ---------- кадр ----------

    private static class Particle {
        float x, y, size, speed, phase;
        int cell;
    }

    private final Random random = new Random();
    private Particle[] particles;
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
        if (drawn == null || drawn.strip == null || drawn.fall == null) return false;
        JSONArray cells = drawn.fall.optJSONArray("cells");
        int cell = cells.optInt(index % cells.length());
        int[] c = drawn.cells[cell];
        part(canvas, drawn, cell, x, y, size / Math.max(c[2], c[3]), degrees, false, alpha);
        return true;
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
            particles = null;
            started = last = now;
        }
        double dt = Math.min(0.1, (now - last) / 1000.0);
        last = now;
        Rect b = wallpaper.getBounds();
        canvas.save();
        canvas.translate(b.left, b.top);
        canvas.scale(b.width() / (float) W, b.height() / (float) H);
        frame(canvas, life, 100 + (now - started) / 1000.0, dt);
        canvas.restore();
        // один таймер на чат: лишние перерисовки фона не должны его умножать
        parent.removeCallbacks(again);
        parent.postDelayed(again, FRAME_MS);
    }

    /** Число от 0 до 1, одно и то же для пары номеров. */
    private static double hash(int i, int salt) {
        double n = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
        return n - Math.floor(n);
    }

    private static double wave(double t) {
        return 0.5 + 0.5 * Math.sin(t);
    }

    void frame(Canvas canvas, Life life, double t, double dt) {
        for (Point p : life.pulse) {
            double v = wave(t * 1.1), r = p.v[2] * (1 + 0.08 * v);
            spot(canvas, p.color, p.v[0], p.v[1], r, r, 0.08 + 0.26 * v);
        }
        for (int i = 0; i < life.stars.length; i++) {
            Point p = life.stars[i];
            double v = Math.pow(wave(t * (0.7 + 0.7 * hash(i, 1)) + hash(i, 2) * TAU), 3), q = p.v[2] * (0.6 + 0.4 * v);
            spot(canvas, p.color, p.v[0], p.v[1], q * 7, q * 7, v * 0.55);
            spot(canvas, p.color, p.v[0], p.v[1], q * 17, q * 1.3, v);
            spot(canvas, p.color, p.v[0], p.v[1], q * 1.3, q * 17, v);
        }
        for (int i = 0; i < life.glints.length; i++) {
            Point p = life.glints[i];
            double v = Math.pow(wave(t * (1 + hash(i, 1)) + hash(i, 2) * TAU), 3);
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
            spot(canvas, NIGHT, p.v[0], p.v[1], q * 1.8, q * 1.8 * tall, 0.62 * (1 - v), true);
            spot(canvas, p.color, p.v[0], p.v[1], q * 6, q * 6, 0.75 * v);
            spot(canvas, Color.WHITE, p.v[0], p.v[1], q * 1.5, q * 1.5 * tall, 0.85 * v);
        }
        for (int i = 0; i < life.signs.length; i++) {
            Point p = life.signs[i];
            spot(canvas, WALL, p.v[0], p.v[1], p.v[2], p.v[2], 0.8 * flicker(t + 5 * i, 13 + 4 * i), true);
        }
        if (life.meteor != null) meteor(canvas, life.meteor.optDouble("every"), t);
        if (life.flies != null) flies(canvas, life.flies, t);
        if (life.strip == null) return;
        for (int i = 0; i < life.drips.length; i++) drip(canvas, life, i, life.drips[i].v, t);
        if (life.drift != null) drift(canvas, life, life.drift, dt);
        if (life.fall != null) fall(canvas, life, life.fall, t, dt);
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
            double x = W * hash(i, 1) + Math.sin(t * 0.21 + i) * 90 + Math.sin(t * 0.5 + i * 2.1) * 34;
            double y = H * hash(i, 2) + Math.cos(t * 0.17 + i * 1.7) * 90 + Math.sin(t * 0.43 + i) * 34;
            double v = Math.pow(wave(t * (0.6 + 0.5 * hash(i, 3)) + i), 2);
            double r = at(f, "size", 0) + (at(f, "size", 1) - at(f, "size", 0)) * hash(i, 4);
            spot(canvas, color, x, y, r * 9, r * 9, 0.5 * v);
            spot(canvas, 0xFFFFF8E0, x, y, r * 1.8, r * 1.8, v);
        }
    }

    private float between(JSONObject o, String key, float k) {
        return at(o, key, 0) + (at(o, key, 1) - at(o, key, 0)) * k;
    }

    private void drift(Canvas canvas, Life life, JSONObject d, double dt) {
        if (particles == null) {
            int[] cells = ints(d.optJSONArray("cells"));
            particles = new Particle[d.optInt("n")];
            for (int i = 0; i < particles.length; i++) {
                Particle p = particles[i] = new Particle();
                p.x = W * (i + random.nextFloat()) / particles.length;
                p.y = H * between(d, "y", ((i * 2) % particles.length + random.nextFloat()) / particles.length);
                p.size = between(d, "size", random.nextFloat());
                p.speed = between(d, "speed", random.nextFloat());
                p.cell = cells[i % cells.length];
            }
        }
        for (int i = 0; i < particles.length; i++) {
            Particle p = particles[i];
            p.x += p.speed * dt;
            float half = p.size * 0.7f;
            if (p.x - half > W) {
                p.x = -half;
                p.y = H * between(d, "y", random.nextFloat());
            }
            part(canvas, life, p.cell, p.x, p.y, p.size / 440, 0, i % 2 == 1, d.optDouble("alpha"));
        }
    }

    private void fall(Canvas canvas, Life life, JSONObject f, double t, double dt) {
        if (particles == null) {
            int[] cells = ints(f.optJSONArray("cells"));
            particles = new Particle[f.optInt("n")];
            for (int i = 0; i < particles.length; i++) {
                float near = random.nextFloat(); // ближние крупнее и быстрее
                Particle p = particles[i] = new Particle();
                p.x = W * random.nextFloat();
                p.y = H * random.nextFloat();
                p.size = between(f, "size", near * near);
                p.speed = between(f, "speed", near);
                p.phase = (float) (random.nextFloat() * TAU);
                p.cell = cells[random.nextInt(cells.length)];
            }
        }
        double sway = f.optDouble("sway"), spin = f.optDouble("spin"), alpha = f.optDouble("alpha");
        for (int i = 0; i < particles.length; i++) {
            Particle p = particles[i];
            p.y += p.speed * dt;
            if (p.y - p.size > H) {
                p.y = -p.size;
                p.x = W * random.nextFloat();
            }
            int[] c = life.cells[p.cell];
            part(canvas, life, p.cell, p.x + Math.sin(t * 0.7 + p.phase) * sway, p.y, p.size / Math.max(c[2], c[3]),
                    Math.toDegrees(p.phase) + spin * t * (i % 2 == 1 ? 1 : -1), false, alpha);
        }
    }
}

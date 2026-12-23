package org.telegram.messenger;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLUtils;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.common.PointF3D;
import com.google.mlkit.vision.facemesh.FaceMesh;
import com.google.mlkit.vision.facemesh.FaceMeshDetection;
import com.google.mlkit.vision.facemesh.FaceMeshDetector;
import com.google.mlkit.vision.facemesh.FaceMeshDetectorOptions;
import com.google.mlkit.vision.facemesh.FaceMeshPoint;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;

/**
 * SladkiyGram 9.1: движок масок — мех, краска и объёмные детали поверх лица, до четырёх лиц в кадре.
 * Точки лица ищет ML Kit на телефоне. Модели, рисунки и шейдеры лежат в assets/sladkiy_masks, их собирает
 * sladkiy/art/masks/build.js. Та же логика в вебе — maskEngine.ts: меняешь одно, меняй и другое.
 * Живёт на GL-потоке своего рендерера, кроме {@link Finder}: он ищет лица в фоне.
 */
public class SladkiyMaskEngine {

    private static final String FOLDER = "sladkiy_masks/";
    private static final int POINTS = 468;
    private static final int FACE_SHELLS = 13, PART_SHELLS = 10;
    private static final float HAIR_DENSITY = 2.1f;
    private static final double KEEP = 0.35; // секунд держим маску, если лицо пропало
    private static final int UPPER_LIP = 13, LOWER_LIP = 14;
    private static final int ALL_WARPS = 48, MOST_SPARKS = 160, MOST_FACES = 4;
    private static final float MOST_SHIFT = 4; // сантиметры: дальше маску вперёд не бросаем
    private static final String[] ATTRIBUTES = {"aPos", "aNormal", "aShade", "aUv", "aComb", "aEdge", "aColor", "aMat", "aSprite"};

    // ---------- данные ----------

    private static class Part {
        boolean mouth, clear;
        int anchor, plainAt, plainCount, furAt, furCount;
        float fur;
    }

    private static class Warp {
        int[] points;
        float radius, power;
    }

    private static class Mask {
        String id, skin;
        String[] pair;
        boolean metal;
        float fur;
        SparkKind mouth;
        final ArrayList<Part> parts = new ArrayList<>();
        final ArrayList<Warp> warps = new ArrayList<>();
        int verticesAt, verticesCount, indexAt, indexCount;
    }

    private static class Data {
        ByteBuffer bin;
        JSONObject shaders;
        final ArrayList<Mask> masks = new ArrayList<>();
        int count, stride, skinAt, allAt, restAt;
        float[] rest;
        short[] skin, all;
        int[] base, bones;
    }

    private static Data data;

    private static synchronized Data load() throws Exception {
        if (data != null) return data;
        Data d = new Data();
        JSONObject json = new JSONObject(new String(read("masks.json"), StandardCharsets.UTF_8));
        byte[] bytes = read("masks.bin");
        d.bin = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
        d.bin.put(bytes).position(0);
        d.shaders = json.getJSONObject("shaders");
        JSONObject face = json.getJSONObject("face");
        d.count = face.getInt("count");
        d.stride = face.getInt("stride");
        d.restAt = face.getInt("at");
        d.rest = new float[d.count * d.stride];
        ((FloatBuffer) slice(d.bin, d.restAt, d.rest.length * 4).asFloatBuffer()).get(d.rest);
        d.skinAt = face.getInt("skinAt");
        d.skin = new short[face.getInt("skinCount")];
        slice(d.bin, d.skinAt, d.skin.length * 2).asShortBuffer().get(d.skin);
        d.allAt = face.getInt("allAt");
        d.all = new short[face.getInt("allCount")];
        slice(d.bin, d.allAt, d.all.length * 2).asShortBuffer().get(d.all);
        d.base = ints(face.getJSONArray("base"));
        d.bones = ints(face.getJSONArray("bones"));
        JSONArray masks = json.getJSONArray("masks");
        for (int i = 0; i < masks.length(); i++) d.masks.add(parse(masks.getJSONObject(i)));
        return data = d;
    }

    private static Mask parse(JSONObject o) throws Exception {
        Mask m = new Mask();
        m.id = o.getString("id");
        m.skin = o.has("skin") ? "skin_" + o.getString("skin") : null;
        m.metal = o.optBoolean("metal");
        m.fur = (float) o.optDouble("fur", 0);
        m.mouth = SparkKind.of(o.optString("mouth"));
        JSONArray pair = o.optJSONArray("pair");
        if (pair != null) m.pair = new String[]{pair.getString(0), pair.getString(1)};
        JSONArray warps = o.optJSONArray("warp");
        for (int i = 0; warps != null && i < warps.length(); i++) {
            JSONArray w = warps.getJSONArray(i);
            Warp warp = new Warp();
            warp.points = ints(w.getJSONArray(0));
            warp.radius = (float) w.getDouble(1);
            warp.power = (float) w.getDouble(2);
            m.warps.add(warp);
        }
        JSONArray parts = o.optJSONArray("parts");
        if (parts == null) return m;
        for (int i = 0; i < parts.length(); i++) {
            JSONObject p = parts.getJSONObject(i);
            Part part = new Part();
            part.mouth = "mouth".equals(p.getString("joint"));
            part.clear = p.getBoolean("isClear");
            part.anchor = p.getInt("anchor");
            part.fur = (float) p.getDouble("fur");
            part.plainAt = p.getInt("plainAt");
            part.plainCount = p.getInt("plainCount");
            part.furAt = p.getInt("furAt");
            part.furCount = p.getInt("furCount");
            m.parts.add(part);
        }
        Collections.sort(m.parts, (a, b) -> Boolean.compare(a.clear, b.clear)); // стёкла последними
        m.verticesAt = o.getInt("verticesAt");
        m.verticesCount = o.getInt("verticesCount");
        m.indexAt = o.getInt("indexAt");
        m.indexCount = o.getInt("indexCount");
        return m;
    }

    private static int[] ints(JSONArray a) throws Exception {
        int[] out = new int[a.length()];
        for (int i = 0; i < out.length; i++) out[i] = a.getInt(i);
        return out;
    }

    private static byte[] read(String name) throws Exception {
        AssetManager assets = ApplicationLoader.applicationContext.getAssets();
        try (InputStream in = assets.open(FOLDER + name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(in.available());
            byte[] part = new byte[1 << 16];
            for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
            return out.toByteArray();
        }
    }

    private static ByteBuffer slice(ByteBuffer from, int at, int length) {
        ByteBuffer b = from.duplicate();
        b.position(at).limit(at + length);
        return b.slice().order(ByteOrder.nativeOrder());
    }

    /** Картинка маски для выбора: 192×192, у «Без маски» её нет. */
    public static Bitmap thumb(int index) {
        try {
            String id = load().masks.get(index).id;
            try (InputStream in = ApplicationLoader.applicationContext.getAssets().open(FOLDER + "thumb_" + id + ".webp")) {
                return BitmapFactory.decodeStream(in);
            }
        } catch (Throwable e) {
            return null;
        }
    }

    // ---------- поиск лиц ----------

    /**
     * Что нашлось на кадре: сам уменьшенный кадр (по нему видно свет) и по 468 точек x, y, z в его же пикселях, y вниз.
     * Размера настоящего кадра тут нет нарочно: кружок рисуется сразу в видео и на экран, и размеры у них разные.
     */
    public static class Found {
        final ArrayList<float[]> faces = new ArrayList<>();
        int[] pixels;
        int width, height;
        double time;
    }

    private static FaceMeshDetector detector;

    /** Сетки лиц на картинке, в её пикселях. */
    private static synchronized ArrayList<float[]> mesh(Bitmap b) throws Exception {
        if (detector == null) {
            detector = FaceMeshDetection.getClient(new FaceMeshDetectorOptions.Builder().setUseCase(FaceMeshDetectorOptions.FACE_MESH).build());
        }
        ArrayList<float[]> out = new ArrayList<>();
        for (FaceMesh mesh : Tasks.await(detector.process(InputImage.fromBitmap(b, 0)))) {
            float[] points = new float[POINTS * 3];
            for (FaceMeshPoint p : mesh.getAllPoints()) {
                int i = p.getIndex() * 3;
                if (i >= points.length) continue;
                PointF3D at = p.getPosition();
                points[i] = at.getX();
                points[i + 1] = at.getY();
                points[i + 2] = at.getZ();
            }
            out.add(points);
        }
        return out;
    }

    /**
     * Ищет лица кадр за кадром, свой у каждой камеры. ML Kit отдаёт за раз не больше двух лиц, мелких и лежащих на боку не видит,
     * поэтому остальных ищем в вырезках: там, где они были только что, и по очереди в кусках кадра. Небыстро, звать из фонового потока.
     */
    public static class Finder {
        private static final float TILE = 0.6f;
        private static final float[][] TILES = {{0, 0}, {1, 0}, {0, 1}, {1, 1}, {0.5f, 0.5f}};
        private static final int[] TURNS = {90, 270, 180};

        private final ArrayList<float[]> known = new ArrayList<>(); // лица прошлого раза: центр и размер в долях кадра
        private final ArrayList<float[]> maybe = new ArrayList<>(); // похоже на лицо, в следующий раз проверим
        private int turn, tile, turned;
        private double lastLook;

        public Found find(Bitmap small, double time) throws Exception {
            ArrayList<float[]> faces = new ArrayList<>();
            look(small, 0, 0, small.getWidth(), small.getHeight(), turn, faces);
            for (float[] place : known) lookNear(small, place, faces);
            for (float[] place : maybe) lookNear(small, place, faces);
            maybe.clear();
            if (faces.size() < MOST_FACES && (faces.isEmpty() || time - lastLook > (faces.size() > 1 ? 0.25 : 0.5))) {
                lastLook = time;
                ArrayList<float[]> more = new ArrayList<>(faces);
                if (faces.isEmpty() && (tile & 1) == 1) { // телефон или человек лежит на боку
                    int next = (turn + TURNS[turned++ % TURNS.length]) % 360;
                    look(small, 0, 0, small.getWidth(), small.getHeight(), next, more);
                    if (!more.isEmpty()) turn = next;
                } else {
                    lookTile(small, TILES[tile / 2 % TILES.length], more);
                }
                tile += faces.isEmpty() ? 1 : 2;
                for (int i = faces.size(); i < more.size(); i++) maybe.add(place(more.get(i), small));
            }
            known.clear();
            for (float[] points : faces) known.add(place(points, small));
            return found(small, faces, time);
        }

        /** Одно фото: смотрим сразу везде. */
        public static Found findAll(Bitmap small) throws Exception {
            Finder f = new Finder();
            ArrayList<float[]> faces = new ArrayList<>();
            for (int i = 0; i < 4 && faces.isEmpty(); i++) {
                f.turn = i == 0 ? 0 : TURNS[i - 1];
                look(small, 0, 0, small.getWidth(), small.getHeight(), f.turn, faces);
                ArrayList<float[]> more = new ArrayList<>(faces);
                for (float[] tile : TILES) f.lookTile(small, tile, more);
                for (int n = faces.size(); n < more.size(); n++) f.maybe.add(place(more.get(n), small));
                for (float[] place : f.maybe) f.lookNear(small, place, faces);
                f.maybe.clear();
            }
            return found(small, faces, 1);
        }

        private static Found found(Bitmap small, ArrayList<float[]> faces, double time) {
            Found found = new Found();
            found.width = small.getWidth();
            found.height = small.getHeight();
            found.time = time;
            found.faces.addAll(faces);
            found.pixels = new int[found.width * found.height];
            small.getPixels(found.pixels, 0, found.width, 0, 0, found.width, found.height);
            return found;
        }

        private void lookTile(Bitmap b, float[] tile, ArrayList<float[]> out) throws Exception {
            int w = Math.round(b.getWidth() * TILE), h = Math.round(b.getHeight() * TILE);
            look(b, Math.round((b.getWidth() - w) * tile[0]), Math.round((b.getHeight() - h) * tile[1]), w, h, turn, out);
        }

        /** Вырезка вокруг места, где лицо было только что. Уже нашли его и так — не смотрим. */
        private void lookNear(Bitmap b, float[] place, ArrayList<float[]> faces) throws Exception {
            if (faces.size() >= MOST_FACES || has(faces, place, b)) return;
            int x = Math.round(place[0] * b.getWidth()), y = Math.round(place[1] * b.getHeight());
            int half = Math.max(48, Math.round(place[2] * b.getWidth() * 1.1f));
            int left = Math.max(0, x - half), top = Math.max(0, y - half), right = Math.min(b.getWidth(), x + half), bottom = Math.min(b.getHeight(), y + half);
            if (right - left < 40 || bottom - top < 40) return;
            look(b, left, top, right - left, bottom - top, turn, faces);
        }

        private static void look(Bitmap b, int x, int y, int w, int h, int turn, ArrayList<float[]> out) throws Exception {
            Matrix m = null;
            if (turn != 0) {
                m = new Matrix();
                m.setRotate(turn);
            }
            Bitmap part = Bitmap.createBitmap(b, x, y, w, h, m, true);
            try {
                for (float[] points : mesh(part)) {
                    for (int i = 0; i < points.length; i += 3) {
                        float u = points[i], v = points[i + 1];
                        points[i] = x + (turn == 90 ? v : turn == 180 ? w - u : turn == 270 ? w - v : u);
                        points[i + 1] = y + (turn == 90 ? h - u : turn == 180 ? h - v : turn == 270 ? u : v);
                    }
                    if (out.size() < MOST_FACES && !has(out, place(points, b), b)) out.add(points);
                }
            } finally {
                if (part != b) part.recycle();
            }
        }

        private static boolean has(ArrayList<float[]> faces, float[] place, Bitmap b) {
            for (float[] points : faces) {
                float[] other = place(points, b);
                double far = Math.hypot((other[0] - place[0]) * b.getWidth(), (other[1] - place[1]) * b.getHeight());
                if (far < Math.max(other[2], place[2]) * b.getWidth() * 0.5f) return true;
            }
            return false;
        }

        private static float[] place(float[] points, Bitmap b) {
            float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
            for (int i = 0; i < points.length; i += 3) {
                left = Math.min(left, points[i]);
                right = Math.max(right, points[i]);
                top = Math.min(top, points[i + 1]);
                bottom = Math.max(bottom, points[i + 1]);
            }
            return new float[]{(left + right) / 2 / b.getWidth(), (top + bottom) / 2 / b.getHeight(), Math.max(right - left, bottom - top) / b.getWidth()};
        }
    }

    // ---------- лицо ----------

    private static float clamp(float v, float a, float b) {
        return Math.max(a, Math.min(b, v));
    }

    private static float smooth(float a, float b, float v) {
        float t = clamp((v - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Одно лицо от кадра к кадру: сетка, поворот головы, свет, открытый рот и пружинка для ушей. */
    private class Face {
        final float[] pos = new float[set.count * 3], normal = new float[set.count * 3], shade = new float[set.count];
        final float[] raw = new float[POINTS * 3];
        final float[] turn = {1, 0, 0, 0, 1, 0, 0, 0, 1}; // по столбцам
        final float[] at = new float[3], lastAt = new float[3], swing = new float[3], tint = {1, 1, 1}, shift = new float[2];
        private final float[] drift = new float[2], speed = new float[3], top = new float[3], point = new float[3], calm = new float[3];
        private double[] quaternion = {1, 0, 0, 0};
        private final double[] next = new double[4], n = new double[16];
        private final float[] lums = new float[POINTS], soft = new float[POINTS], times = new float[POINTS];
        private boolean hasTop;
        float scale, light = 0.5f, open, alpha, sparkDebt;
        double seen;
        /** Место в компании: у парных масок по нему решаем, кому какая. */
        final int seat;

        Face(int seat) {
            this.seat = seat;
            java.util.Arrays.fill(shade, 1);
        }

        /** Тот же кадр в другом размере. */
        void resize(float kx, float ky) {
            for (int i = 0; i < raw.length; i += 3) {
                raw[i] *= kx;
                raw[i + 1] *= ky;
                raw[i + 2] *= kx;
            }
            for (float[] p : new float[][]{at, lastAt, top}) {
                p[0] *= kx;
                p[1] *= ky;
                p[2] *= kx;
            }
            drift[0] *= kx;
            drift[1] *= ky;
            scale *= kx;
        }

        float canon(int i, int axis) {
            return set.rest[i * set.stride + axis];
        }

        /** Точка из сантиметров лица в пиксели кадра. */
        void toWorld(float x, float y, float z, float[] out) {
            for (int k = 0; k < 3; k++) out[k] = (turn[k] * x + turn[k + 3] * y + turn[k + 6] * z) * scale + at[k];
        }

        /** jump — лицо перескочило: прошлое место больше ничего не значит. */
        void update(float[] points, float kx, float ky, int height, Found found, boolean jump) {
            double time = found.time;
            boolean isNew = scale == 0 || jump || time - seen > KEEP;
            if (isNew) hasTop = false;
            float dt = (float) Math.max(0.001, time - seen);
            for (int i = 0; i < POINTS * 3; i += 3) {
                float x = points[i] * kx, y = height - points[i + 1] * ky, z = -points[i + 2] * kx;
                // мелкую дрожь сглаживаем, быстрое движение пропускаем сразу
                float far = isNew ? 9 : (float) Math.hypot(x - raw[i], y - raw[i + 1]) / scale;
                float k = isNew ? 1 : clamp(0.35f + far * 2.2f, 0, 1);
                raw[i] += (x - raw[i]) * k;
                raw[i + 1] += (y - raw[i + 1]) * k;
                raw[i + 2] += (z - raw[i + 2]) * (isNew ? 1 : k * 0.6f);
            }
            fit();
            boolean calmNow = isNew || dt > 0.3f;
            for (int k = 0; k < 2; k++) drift[k] = calmNow ? 0 : drift[k] + ((at[k] - lastAt[k]) / dt - drift[k]) * 0.5f;
            System.arraycopy(at, 0, lastAt, 0, 3);
            readLight(points, found, isNew);
            float dx = raw[UPPER_LIP * 3] - raw[LOWER_LIP * 3], dy = raw[UPPER_LIP * 3 + 1] - raw[LOWER_LIP * 3 + 1], dz = raw[UPPER_LIP * 3 + 2] - raw[LOWER_LIP * 3 + 2];
            float gap = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / scale;
            open += (smooth(0.7f, 2.8f, gap) - open) * (isNew ? 1 : 0.6f);
            seen = time;
        }

        /** Поворот, размер и место головы: лучшее совпадение костяка с точками лица (метод Хорна). */
        private void fit() {
            int[] bones = set.bones;
            double[] from = new double[3], to = new double[3], m = new double[9];
            for (int i : bones) {
                for (int k = 0; k < 3; k++) {
                    from[k] += canon(i, k) / bones.length;
                    to[k] += raw[i * 3 + k] / bones.length;
                }
            }
            double sizeFrom = 0, sizeTo = 0;
            for (int i : bones) {
                for (int r = 0; r < 3; r++) {
                    double a = canon(i, r) - from[r], b = raw[i * 3 + r] - to[r];
                    for (int c = 0; c < 3; c++) m[r * 3 + c] += a * (raw[i * 3 + c] - to[c]);
                    sizeFrom += a * a;
                    sizeTo += b * b;
                }
            }
            double xx = m[0], xy = m[1], xz = m[2], yx = m[3], yy = m[4], yz = m[5], zx = m[6], zy = m[7], zz = m[8];
            n[0] = xx + yy + zz;
            n[5] = xx - yy - zz;
            n[10] = yy - xx - zz;
            n[15] = zz - xx - yy;
            n[1] = n[4] = yz - zy;
            n[2] = n[8] = zx - xz;
            n[3] = n[12] = xy - yx;
            n[6] = n[9] = xy + yx;
            n[7] = n[13] = zx + xz;
            n[11] = n[14] = yz + zy;
            double lift = Math.sqrt(sizeFrom * sizeTo) + 1e-6; // делает наибольшее собственное число ещё и наибольшим по модулю
            double[] q = quaternion;
            for (int step = 0; step < 24; step++) {
                double length = 0;
                for (int r = 0; r < 4; r++) {
                    next[r] = lift * q[r];
                    for (int c = 0; c < 4; c++) next[r] += n[r * 4 + c] * q[c];
                    length += next[r] * next[r];
                }
                length = Math.sqrt(length);
                if (length == 0) length = 1;
                for (int r = 0; r < 4; r++) q[r] = next[r] / length;
            }
            double w = q[0], x = q[1], y = q[2], z = q[3];
            turn[0] = (float) (1 - 2 * (y * y + z * z));
            turn[1] = (float) (2 * (x * y + w * z));
            turn[2] = (float) (2 * (x * z - w * y));
            turn[3] = (float) (2 * (x * y - w * z));
            turn[4] = (float) (1 - 2 * (x * x + z * z));
            turn[5] = (float) (2 * (y * z + w * x));
            turn[6] = (float) (2 * (x * z + w * y));
            turn[7] = (float) (2 * (y * z - w * x));
            turn[8] = (float) (1 - 2 * (x * x + y * y));
            scale = (float) Math.sqrt(sizeTo / sizeFrom);
            at[0] = at[1] = at[2] = 0;
            toWorld((float) from[0], (float) from[1], (float) from[2], point);
            for (int k = 0; k < 3; k++) at[k] = (float) to[k] - point[k];
        }

        private void readLight(float[] points, Found found, boolean isNew) {
            float red = 0, green = 0, blue = 0;
            for (int i = 0; i < POINTS; i++) {
                int x = (int) clamp(Math.round(points[i * 3]), 0, found.width - 1);
                int y = (int) clamp(Math.round(points[i * 3 + 1]), 0, found.height - 1);
                int p = found.pixels[y * found.width + x];
                float r = (p >> 16 & 255) / 255f, g = (p >> 8 & 255) / 255f, b = (p & 255) / 255f;
                red += r / POINTS;
                green += g / POINTS;
                blue += b / POINTS;
                lums[i] = r * 0.299f + g * 0.587f + b * 0.114f;
            }
            float mean = Math.max(0.03f, red * 0.299f + green * 0.587f + blue * 0.114f);
            float k = isNew ? 1 : 0.15f;
            light += (mean - light) * k;
            float power = clamp(0.5f + 0.95f * mean, 0.5f, 1.08f);
            tint[0] += ((1 + (red / mean - 1) * 0.25f) * power - tint[0]) * k;
            tint[1] += ((1 + (green / mean - 1) * 0.25f) * power - tint[1]) * k;
            tint[2] += ((1 + (blue / mean - 1) * 0.25f) * power - tint[2]) * k;
            // размываем по сетке: брови и борода не должны темнеть сквозь мех
            for (int step = 0; step < 6; step++) {
                java.util.Arrays.fill(soft, 0);
                java.util.Arrays.fill(times, 0);
                for (int t = 0; t < set.all.length; t += 3) {
                    int a = set.all[t], b = set.all[t + 1], c = set.all[t + 2];
                    float middle = (lums[a] + lums[b] + lums[c]) / 3;
                    soft[a] += middle;
                    soft[b] += middle;
                    soft[c] += middle;
                    times[a]++;
                    times[b]++;
                    times[c]++;
                }
                for (int i = 0; i < POINTS; i++) lums[i] = soft[i] / times[i];
            }
            for (int i = 0; i < POINTS; i++) shade[i] += (clamp(lums[i] / mean, 0.62f, 1.3f) - shade[i]) * k;
            for (int i = 0; i < set.base.length; i++) shade[POINTS + i] = shade[set.base[i]];
        }

        /** Пока лицо ищется, кадр уходит вперёд: сдвигаем маску по скорости лица. */
        void aim(double time) {
            float late = clamp((float) (time - seen), 0, 0.12f);
            float far = (float) Math.hypot(drift[0], drift[1]) * late, most = MOST_SHIFT * scale;
            if (far > most) late *= most / far;
            shift[0] = drift[0] * late;
            shift[1] = drift[1] * late;
            at[0] = lastAt[0] + shift[0];
            at[1] = lastAt[1] + shift[1];
            at[2] = lastAt[2];
        }

        /** Сетка для этого кадра: искажения, кольца вокруг лица, нормали и пружинка. */
        void prepare(float dt) {
            for (int i = 0; i < POINTS * 3; i += 3) {
                point[0] = raw[i] + shift[0];
                point[1] = raw[i + 1] + shift[1];
                bend(point);
                pos[i] = point[0];
                pos[i + 1] = point[1];
                pos[i + 2] = raw[i + 2];
            }
            for (int n = 0; n < set.base.length; n++) {
                int i = POINTS + n, from = set.base[n];
                float dx = canon(i, 0) - canon(from, 0), dy = canon(i, 1) - canon(from, 1), dz = canon(i, 2) - canon(from, 2);
                for (int k = 0; k < 3; k++) pos[i * 3 + k] = pos[from * 3 + k] + (turn[k] * dx + turn[k + 3] * dy + turn[k + 6] * dz) * scale;
            }
            java.util.Arrays.fill(normal, 0);
            for (int t = 0; t < set.skin.length; t += 3) {
                int a = set.skin[t] * 3, b = set.skin[t + 1] * 3, c = set.skin[t + 2] * 3;
                float ux = pos[b] - pos[a], uy = pos[b + 1] - pos[a + 1], uz = pos[b + 2] - pos[a + 2];
                float vx = pos[c] - pos[a], vy = pos[c + 1] - pos[a + 1], vz = pos[c + 2] - pos[a + 2];
                float x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx;
                for (int s = 0; s < 3; s++) {
                    int i = s == 0 ? a : s == 1 ? b : c;
                    normal[i] += x;
                    normal[i + 1] += y;
                    normal[i + 2] += z;
                }
            }
            for (int i = 0; i < normal.length; i += 3) {
                float length = (float) Math.sqrt(normal[i] * normal[i] + normal[i + 1] * normal[i + 1] + normal[i + 2] * normal[i + 2]);
                if (length == 0) length = 1;
                normal[i] /= length;
                normal[i + 1] /= length;
                normal[i + 2] /= length;
            }
            // уши и антенны висят на пружинке: отстают от головы и качаются
            toWorld(0, 13, 0, point);
            if (!hasTop) System.arraycopy(point, 0, top, 0, 3);
            hasTop = true;
            float limit = 4.5f * scale;
            for (int k = 0; k < 3; k++) {
                speed[k] += ((point[k] - top[k]) / scale * 190 - speed[k] * 11) * dt;
                top[k] += speed[k] * dt * scale;
                swing[k] = clamp(top[k] - point[k], -limit, limit);
                top[k] = point[k] + swing[k];
            }
        }
    }

    // ---------- частицы ----------

    private static class SparkKind {
        final int sprite;
        final float size, speed, pull, life, rate;
        final boolean bright;

        SparkKind(int sprite, float size, float speed, float pull, float life, float rate, boolean bright) {
            this.sprite = sprite;
            this.size = size;
            this.speed = speed;
            this.pull = pull;
            this.life = life;
            this.rate = rate;
            this.bright = bright;
        }

        static SparkKind of(String name) {
            switch (name) {
                case "heart": return new SparkKind(0, 1.5f, 14, 9, 1.7f, 14, false);
                case "star": return new SparkKind(1, 1.4f, 22, -16, 1.5f, 20, false);
                case "fire": return new SparkKind(2, 4.2f, 34, 16, 0.62f, 90, true);
                case "candy": return new SparkKind(3, 1.9f, 24, -30, 1.6f, 13, false);
                case "snow": return new SparkKind(4, 1.1f, 18, -6, 1.8f, 22, false);
                case "spark": return new SparkKind(5, 1.5f, 16, 3, 1.1f, 30, true);
                case "confetti": return new SparkKind(6, 1.9f, 30, -26, 1.7f, 28, false);
                case "bubble": return new SparkKind(7, 1.9f, 11, 7, 2.2f, 9, false);
                default: return null;
            }
        }
    }

    private static class Spark {
        float x, y, vx, vy, age, size, turn, spin;
        SparkKind kind;
    }

    private void blow(Face face, SparkKind kind, float dt) {
        if (face.open < 0.3f) {
            face.sparkDebt = 0;
            return;
        }
        face.sparkDebt += kind.rate * dt * (0.4f + face.open);
        while (face.sparkDebt >= 1 && sparks.size() < MOST_SPARKS) {
            face.sparkDebt--;
            float side = random() * 1.5f, speed = kind.speed * face.scale * (1 + 0.6f * random());
            Spark s = new Spark();
            s.kind = kind;
            s.x = (face.pos[UPPER_LIP * 3] + face.pos[LOWER_LIP * 3]) / 2 + side * face.scale * 1.2f;
            s.y = (face.pos[UPPER_LIP * 3 + 1] + face.pos[LOWER_LIP * 3 + 1]) / 2;
            // летит туда, куда смотрит лицо, и вниз, если смотрит прямо
            s.vx = (face.turn[6] * 1.6f + side * 0.55f) * speed;
            s.vy = (face.turn[7] * 1.4f - (kind.pull > 0 ? 0.1f : 0.45f) + random() * 0.4f) * speed;
            s.size = kind.size * face.scale * (1 + 0.7f * random());
            s.turn = random() * 6.28f;
            s.spin = random() * 5;
            sparks.add(s);
        }
    }

    /** От −0,5 до 0,5. */
    private static float random() {
        return (float) Math.random() - 0.5f;
    }

    private void moveSparks(float dt) {
        float unit = Math.max(1, faces.isEmpty() ? 1 : faces.get(0).scale);
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            s.age += dt / s.kind.life;
            s.vy += s.kind.pull * unit * dt * 2;
            s.vx *= 1 - 1.4f * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.turn += s.spin * dt;
            if (s.age >= 1) sparks.remove(i);
        }
    }

    private static final int[] CORNERS = {0, 0, 1, 0, 0, 1, 1, 0, 1, 1, 0, 1};

    private void drawSparks(int width, int height) {
        int sprites = texture("sprites", false);
        if (sparks.isEmpty() || sprites == 0) return;
        FloatBuffer b = sparkData;
        b.clear();
        for (int n = 0; n < sparks.size(); n++) {
            Spark s = sparks.get(n);
            float size = s.size * Math.min(1, s.age * 7 + 0.25f) * (s.kind.bright ? 1 - 0.55f * s.age : 1) * 0.5f;
            float alpha = Math.min(1, (1 - s.age) * 3) * (s.kind.bright ? 0.85f : 1);
            float c = (float) Math.cos(s.turn) * size, d = (float) Math.sin(s.turn) * size;
            for (int i = 0; i < 12; i += 2) {
                int u = CORNERS[i], v = CORNERS[i + 1];
                float x = u * 2 - 1, y = 1 - v * 2;
                b.put(s.x + x * c - y * d).put(s.y + x * d + y * c);
                b.put((s.kind.sprite % 4 + u) / 4f).put((s.kind.sprite / 4 + v) / 2f).put(alpha).put(s.kind.bright ? 0 : 1);
            }
        }
        b.flip();
        Program p = spark;
        GLES20.glUseProgram(p.id);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUniform2f(p.at("uSize"), width, height);
        GLES20.glUniform1i(p.at("uSkin"), 0);
        bind(0, sprites);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, sparkBuffer);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, b.remaining() * 4, b, GLES20.GL_DYNAMIC_DRAW);
        attributes(24, 0, 2, 0, 8, 4, 8);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sparks.size() * 6);
    }

    // ---------- движок ----------

    private static class Program {
        final int id;
        private final HashMap<String, Integer> uniforms = new HashMap<>();

        Program(JSONArray code) throws Exception {
            id = GLES20.glCreateProgram();
            for (int i = 0; i < 2; i++) {
                int shader = GLES20.glCreateShader(i == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER);
                GLES20.glShaderSource(shader, code.getString(i).trim());
                GLES20.glCompileShader(shader);
                int[] ok = new int[1];
                GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0);
                if (ok[0] == 0) throw new RuntimeException("маски, шейдер: " + GLES20.glGetShaderInfoLog(shader));
                GLES20.glAttachShader(id, shader);
                GLES20.glDeleteShader(shader);
            }
            for (int i = 0; i < ATTRIBUTES.length; i++) GLES20.glBindAttribLocation(id, i, ATTRIBUTES[i]);
            GLES20.glLinkProgram(id);
            int[] ok = new int[1];
            GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) throw new RuntimeException("маски, программа: " + GLES20.glGetProgramInfoLog(id));
        }

        int at(String name) {
            Integer place = uniforms.get(name);
            if (place == null) uniforms.put(name, place = GLES20.glGetUniformLocation(id, name));
            return place;
        }
    }

    private final Data set;
    private final Program frame, post, skin, part, spark;
    private final HashMap<String, Integer> textures = new HashMap<>();
    private final HashMap<String, int[]> models = new HashMap<>();
    private final ArrayList<Face> faces = new ArrayList<>(), byDistance = new ArrayList<>();
    private final ArrayList<Spark> sparks = new ArrayList<>();
    private final FloatBuffer live, sparkData = floats(MOST_SPARKS * 36);
    private final float[] warps = new float[ALL_WARPS], move = new float[9], place = new float[3];
    private int warpCount;
    private final int quad, restBuffer, liveBuffer, skinBuffer, allBuffer, sparkBuffer, solid;
    private int skullVertices, skullIndex, skullCount;
    private final ArrayList<int[]> canvases = new ArrayList<>(); // ширина, высота, буфер, цвет, глубина
    private int canvasFrame, canvasColor;
    private int frameWidth, frameHeight; // в этом размере сейчас лежат лица и частицы
    private double lastTime;
    /** Фото: маска видна сразу целиком. */
    private boolean still;

    /** Звать на GL-потоке. */
    public SladkiyMaskEngine() throws Exception {
        set = load();
        frame = new Program(set.shaders.getJSONArray("frame"));
        post = new Program(set.shaders.getJSONArray("post"));
        skin = new Program(set.shaders.getJSONArray("face"));
        part = new Program(set.shaders.getJSONArray("part"));
        spark = new Program(set.shaders.getJSONArray("spark"));
        FloatBuffer corners = floats(8);
        corners.put(new float[]{-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
        quad = upload(GLES20.GL_ARRAY_BUFFER, corners, 32);
        restBuffer = upload(GLES20.GL_ARRAY_BUFFER, slice(set.bin, set.restAt, set.rest.length * 4), set.rest.length * 4);
        skinBuffer = upload(GLES20.GL_ELEMENT_ARRAY_BUFFER, slice(set.bin, set.skinAt, set.skin.length * 2), set.skin.length * 2);
        allBuffer = upload(GLES20.GL_ELEMENT_ARRAY_BUFFER, slice(set.bin, set.allAt, set.all.length * 2), set.all.length * 2);
        int[] ids = new int[2];
        GLES20.glGenBuffers(2, ids, 0);
        liveBuffer = ids[0];
        sparkBuffer = ids[1];
        live = floats(set.count * 7);
        GLES20.glGenTextures(1, ids, 0);
        solid = ids[0];
        bind(0, solid);
        ByteBuffer white = ByteBuffer.allocateDirect(4);
        white.put(new byte[]{-1, -1, -1, -1}).position(0);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, white);
        filter(false, false);
    }

    public void release() {
        for (int id : textures.values()) GLES20.glDeleteTextures(1, new int[]{id}, 0);
        for (int[] ids : models.values()) GLES20.glDeleteBuffers(2, ids, 0);
        GLES20.glDeleteBuffers(8, new int[]{quad, restBuffer, liveBuffer, skinBuffer, allBuffer, sparkBuffer, skullVertices, skullIndex}, 0);
        GLES20.glDeleteTextures(1, new int[]{solid}, 0);
        while (!canvases.isEmpty()) dropCanvas();
        for (Program p : new Program[]{frame, post, skin, part, spark}) GLES20.glDeleteProgram(p.id);
    }

    /** Новые точки лиц. Узнаём лицо по месту: у каждого в паре остаётся его маска. */
    public void update(Found found, int width, int height) {
        size(width, height);
        float kx = width / (float) found.width, ky = height / (float) found.height;
        ArrayList<Face> free = new ArrayList<>(faces);
        ArrayList<float[]> fresh = new ArrayList<>(found.faces);
        // сначала самые близкие пары: лица рядом не должны меняться масками
        while (!free.isEmpty() && !fresh.isEmpty()) {
            float best = Float.MAX_VALUE;
            Face face = null;
            float[] points = null;
            for (Face f : free) {
                for (float[] p : fresh) {
                    float far = (float) Math.hypot(f.raw[3] - p[3] * kx, f.raw[4] - (height - p[4] * ky)) / f.scale;
                    if (far < best) {
                        best = far;
                        face = f;
                        points = p;
                    }
                }
            }
            if (face == null) break;
            boolean jump = best > 12 + 80 * clamp((float) (found.time - face.seen), 0, 0.3f); // так быстро головой не двигают
            if (jump && (faces.size() > 1 || found.faces.size() > 1)) break;
            free.remove(face);
            fresh.remove(points);
            face.update(points, kx, ky, height, found, jump);
        }
        for (float[] points : fresh) {
            if (faces.size() >= MOST_FACES) return;
            int seat = 0;
            for (int i = 0; i < faces.size(); i++) {
                if (faces.get(i).seat != seat) continue;
                seat++;
                i = -1;
            }
            Face face = new Face(seat);
            faces.add(face);
            face.update(points, kx, ky, height, found, true);
        }
    }

    /** Кружок рисуется дважды: в видео и на экран, и размеры у них разные. Переводим лица и частицы в размер этого кадра. */
    private void size(int width, int height) {
        if (width == frameWidth && height == frameHeight) return;
        if (frameWidth > 0) {
            float kx = width / (float) frameWidth, ky = height / (float) frameHeight;
            if (kx > ky * 1.5f || ky > kx * 1.5f) { // кадр повернули: это уже другая картинка
                faces.clear();
                sparks.clear();
            }
            for (Face f : faces) f.resize(kx, ky);
            for (Spark s : sparks) {
                s.x *= kx;
                s.y *= ky;
                s.vx *= kx;
                s.vy *= ky;
                s.size *= kx;
            }
        }
        frameWidth = width;
        frameHeight = height;
    }

    /** Одно фото: маска сразу целиком, а то, что летит изо рта, успело разлететься. */
    public void renderStill(int index, Found found, int texture, int width, int height, int target) {
        still = true;
        update(found, width, height);
        for (int i = 0; i < 14; i++) step(index, found.time, 0.05f);
        draw(index, texture, width, height, target);
    }

    /** Рисует кадр с масками. texture — кадр, верх картинки вверху; target — куда, 0 — на экран. */
    public void render(int index, int texture, int width, int height, double time, int target) {
        size(width, height);
        float dt = clamp((float) (time - lastTime), 0.001f, 0.05f);
        lastTime = time;
        step(index, time, dt);
        draw(index, texture, width, height, target);
    }

    private Mask maskOf(int index, Face face) {
        Mask mask = set.masks.get(index);
        if (mask.pair == null) return mask;
        for (Mask m : set.masks) if (m.id.equals(mask.pair[face.seat % 2])) return m;
        return mask;
    }

    private void step(int index, double time, float dt) {
        for (int i = faces.size() - 1; i >= 0; i--) {
            Face face = faces.get(i);
            boolean here = time - face.seen < KEEP;
            face.alpha = still ? 1 : clamp(face.alpha + (here ? dt * 7 : -dt * 5), 0, 1);
            if (!here && face.alpha <= 0) faces.remove(i);
        }
        warpCount = 0;
        for (int i = 0; i < faces.size(); i++) {
            Face face = faces.get(i);
            face.aim(time);
            for (Warp warp : maskOf(index, face).warps) {
                if (warpCount + 4 > ALL_WARPS) break;
                float x = 0, y = 0;
                for (int p : warp.points) {
                    x += face.raw[p * 3] / warp.points.length;
                    y += face.raw[p * 3 + 1] / warp.points.length;
                }
                warps[warpCount++] = x + face.shift[0];
                warps[warpCount++] = y + face.shift[1];
                warps[warpCount++] = warp.radius * face.scale;
                warps[warpCount++] = warp.power * face.alpha;
            }
        }
        for (int i = warpCount; i < ALL_WARPS; i++) warps[i] = 0;
        for (int i = 0; i < faces.size(); i++) {
            Face face = faces.get(i);
            face.prepare(dt);
            SparkKind kind = maskOf(index, face).mouth;
            if (kind != null) blow(face, kind, dt);
        }
        moveSparks(dt);
    }

    /** Куда уходит точка лица, когда кадр растянут: обратная к тому, что делает шейдер frame. */
    private void bend(float[] p) {
        for (int i = warpCount - 4; i >= 0; i -= 4) {
            float radius = warps[i + 2], power = warps[i + 3], dx = p[0] - warps[i], dy = p[1] - warps[i + 1], d = dx * dx + dy * dy;
            if (radius == 0 || d > radius * radius) continue;
            float k = 1;
            for (int step = 0; step < 8; step++) {
                float f = Math.max(0, 1 - d * k * k / (radius * radius));
                k = 1 / (1 - power * f * f);
            }
            p[0] = warps[i] + dx * k;
            p[1] = warps[i + 1] + dy * k;
        }
    }

    private void draw(int index, int texture, int width, int height, int target) {
        resize(width, height);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, canvasFrame);
        GLES20.glViewport(0, 0, width, height);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthMask(true);
        GLES20.glColorMask(true, true, true, true);
        full(frame, texture, width, height);

        // дальнее лицо раньше: ближнее его закроет
        byDistance.clear();
        byDistance.addAll(faces);
        Collections.sort(byDistance, (a, b) -> Float.compare(a.scale, b.scale));
        for (Face face : byDistance) drawFace(face, maskOf(index, face), texture, width, height);
        drawSparks(width, height);

        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, target);
        GLES20.glViewport(0, 0, width, height);
        full(post, canvasColor, width, height);

        attributes(0);
        for (int i = 2; i >= 0; i--) bind(i, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0);
        GLES20.glUseProgram(0);
    }

    private void useSkin(Face face, int width, int height) {
        use(skin, face, width, height);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, liveBuffer);
        attributes(28, 0, 3, 0, 1, 3, 12, 2, 1, 24);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, restBuffer);
        more(set.stride * 4, 3, 2, 12, 4, 4, 20, 5, 1, 36);
        GLES20.glUniformMatrix3fv(skin.at("uTurn"), 1, false, face.turn, 0);
        GLES20.glUniform1f(skin.at("uScale"), face.scale);
        GLES20.glUniform1f(skin.at("uFaceLum"), face.light);
        GLES20.glUniform1f(skin.at("uDense"), HAIR_DENSITY);
    }

    private void drawFace(Face face, Mask mask, int texture, int width, int height) {
        live.clear();
        for (int i = 0; i < set.count; i++) live.put(face.pos, i * 3, 3).put(face.normal, i * 3, 3).put(face.shade[i]);
        live.flip();
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, liveBuffer);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, live.remaining() * 4, live, GLES20.GL_DYNAMIC_DRAW);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        // голова и лицо не рисуются, но закрывают то, что за ними: дальний край короны, дужки очков
        useSkin(face, width, height);
        GLES20.glColorMask(false, false, false, false);
        GLES20.glUniform1f(skin.at("uFur"), 0);
        GLES20.glUniform1f(skin.at("uShell"), 0);
        GLES20.glUniform1f(skin.at("uAlpha"), 1);
        GLES20.glUniform1i(skin.at("uSkin"), 0);
        GLES20.glUniform1i(skin.at("uNoise"), 1);
        GLES20.glUniform1i(skin.at("uFrame"), 2);
        bind(2, texture);
        bind(1, solid);
        bind(0, solid);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, allBuffer);
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL);
        GLES20.glPolygonOffset(2, 8);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, set.all.length, GLES20.GL_UNSIGNED_SHORT, 0);
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL);
        drawSkull(face, width, height);
        GLES20.glColorMask(true, true, true, true);

        int paint = mask.skin == null ? 0 : texture(mask.skin, false), noise = texture("noise", true);
        if (paint != 0 && noise != 0) {
            useSkin(face, width, height);
            GLES20.glUniform1f(skin.at("uAlpha"), face.alpha);
            GLES20.glUniform1f(skin.at("uMetal"), mask.metal ? 1 : 0);
            bind(2, texture);
            bind(1, noise);
            bind(0, paint);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, skinBuffer);
            GLES20.glUniform1f(skin.at("uFur"), mask.fur);
            int shells = mask.fur > 0 ? FACE_SHELLS : 1;
            for (int i = 0; i < shells; i++) {
                GLES20.glUniform1f(skin.at("uShell"), shells > 1 ? i / (shells - 1f) : 0);
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, set.skin.length, GLES20.GL_UNSIGNED_SHORT, 0);
            }
        }
        if (!mask.parts.isEmpty()) drawParts(face, mask, noise, width, height);
    }

    private void useModel(int vertices, int index, Face face, int width, int height) {
        use(part, face, width, height);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertices);
        attributes(24, 0, 3, 0, 1, -4, 12, 6, -4, 16, 7, -4, 20);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, index);
        GLES20.glUniform1i(part.at("uNoise"), 0);
        GLES20.glUniform1f(part.at("uScale"), face.scale);
        GLES20.glUniformMatrix3fv(part.at("uTurn"), 1, false, face.turn, 0);
    }

    private void drawParts(Face face, Mask mask, int noise, int width, int height) {
        int[] model = models.get(mask.id);
        if (model == null) {
            model = new int[]{
                    upload(GLES20.GL_ARRAY_BUFFER, slice(set.bin, mask.verticesAt, mask.verticesCount * 24), mask.verticesCount * 24),
                    upload(GLES20.GL_ELEMENT_ARRAY_BUFFER, slice(set.bin, mask.indexAt, mask.indexCount * 2), mask.indexCount * 2),
            };
            models.put(mask.id, model);
        }
        useModel(model[0], model[1], face, width, height);
        bind(0, noise == 0 ? solid : noise);
        GLES20.glUniform1f(part.at("uAlpha"), face.alpha);
        GLES20.glUniform3f(part.at("uSwing"), face.swing[0], face.swing[1], face.swing[2]);
        for (Part item : mask.parts) {
            if (item.mouth) {
                if (face.open < 0.06f) continue;
                for (int i = 0; i < 9; i++) {
                    float size = i < 3 ? 0.55f + 0.45f * face.open : i < 6 ? face.open : 0.4f + 0.6f * face.open;
                    move[i] = face.turn[i] * face.scale * size;
                }
                System.arraycopy(face.pos, LOWER_LIP * 3, place, 0, 3);
            } else {
                for (int i = 0; i < 9; i++) move[i] = face.turn[i] * face.scale;
                System.arraycopy(face.at, 0, place, 0, 3);
                if (item.anchor >= 0) { // деталь едет за своей точкой: нос за носом, борода за подбородком
                    face.toWorld(face.canon(item.anchor, 0), face.canon(item.anchor, 1), face.canon(item.anchor, 2), face.calm);
                    for (int k = 0; k < 3; k++) place[k] += face.pos[item.anchor * 3 + k] - face.calm[k];
                }
            }
            GLES20.glUniformMatrix3fv(part.at("uMove"), 1, false, move, 0);
            GLES20.glUniform3f(part.at("uAt"), place[0], place[1], place[2]);
            GLES20.glDepthMask(!item.clear);
            if (item.plainCount > 0) {
                GLES20.glUniform1f(part.at("uFur"), 0);
                GLES20.glUniform1f(part.at("uShell"), 0);
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, item.plainCount, GLES20.GL_UNSIGNED_SHORT, item.plainAt * 2);
            }
            if (item.furCount > 0) {
                GLES20.glUniform1f(part.at("uFur"), item.fur);
                for (int i = 0; i < PART_SHELLS; i++) {
                    GLES20.glUniform1f(part.at("uShell"), i / (PART_SHELLS - 1f));
                    GLES20.glDrawElements(GLES20.GL_TRIANGLES, item.furCount, GLES20.GL_UNSIGNED_SHORT, item.furAt * 2);
                }
            }
        }
        GLES20.glDepthMask(true);
    }

    /** Затылок: яйцо чуть меньше головы, пишет только глубину. */
    private void drawSkull(Face face, int width, int height) {
        if (skullCount == 0) {
            int rows = 12, columns = 18;
            ByteBuffer v = ByteBuffer.allocateDirect((rows + 1) * (columns + 1) * 24).order(ByteOrder.nativeOrder());
            ShortBuffer index = ByteBuffer.allocateDirect(rows * columns * 12).order(ByteOrder.nativeOrder()).asShortBuffer();
            for (int r = 0; r <= rows; r++) {
                for (int c = 0; c <= columns; c++) {
                    double a = c / (double) columns * Math.PI * 2, b = (r / (double) rows - 0.5) * Math.PI;
                    v.putFloat((float) (7.7 * Math.cos(b) * Math.sin(a))).putFloat((float) (2.5 + 10.8 * Math.sin(b)))
                            .putFloat((float) (-4.9 + 7.3 * Math.cos(b) * Math.cos(a))).putInt(-1).putInt(-1).putInt(-1);
                    int i = r * (columns + 1) + c;
                    if (r < rows && c < columns) {
                        index.put((short) i).put((short) (i + 1)).put((short) (i + columns + 1));
                        index.put((short) (i + 1)).put((short) (i + columns + 2)).put((short) (i + columns + 1));
                    }
                }
            }
            v.flip();
            index.flip();
            skullCount = index.remaining();
            skullVertices = upload(GLES20.GL_ARRAY_BUFFER, v, v.remaining());
            skullIndex = upload(GLES20.GL_ELEMENT_ARRAY_BUFFER, index, skullCount * 2);
        }
        useModel(skullVertices, skullIndex, face, width, height);
        for (int i = 0; i < 9; i++) move[i] = face.turn[i] * face.scale;
        GLES20.glUniformMatrix3fv(part.at("uMove"), 1, false, move, 0);
        GLES20.glUniform3f(part.at("uAt"), face.at[0], face.at[1], face.at[2]);
        GLES20.glUniform3f(part.at("uSwing"), 0, 0, 0);
        GLES20.glUniform1f(part.at("uFur"), 0);
        GLES20.glUniform1f(part.at("uShell"), 0);
        GLES20.glUniform1f(part.at("uAlpha"), 1);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, skullCount, GLES20.GL_UNSIGNED_SHORT, 0);
    }

    // ---------- фото ----------

    /** Надевает маску на готовое фото, прямо в нём. Лиц нет — фото не меняется. Небыстро, свой GL-контекст. */
    static void photo(Bitmap photo, int mask) throws Exception {
        int w = photo.getWidth(), h = photo.getHeight();
        float k = Math.min(1f, 960f / Math.max(w, h));
        Bitmap small = Bitmap.createScaledBitmap(photo, Math.max(2, Math.round(w * k)), Math.max(2, Math.round(h * k)), true);
        Found found = Finder.findAll(small);
        if (small != photo) small.recycle();
        if (found.faces.isEmpty()) return;

        EGLDisplay display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        EGL14.eglInitialize(display, new int[1], 0, new int[1], 0);
        EGLConfig[] configs = new EGLConfig[1];
        EGL14.eglChooseConfig(display, new int[]{EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_NONE}, 0, configs, 0, 1, new int[1], 0);
        EGLContext context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        EGLSurface surface = EGL14.eglCreatePbufferSurface(display, configs[0], new int[]{EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
        try {
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) throw new RuntimeException("маски: нет GL для фото");
            SladkiyMaskEngine engine = new SladkiyMaskEngine();
            Matrix flip = new Matrix();
            flip.setScale(1, -1, 0, h / 2f); // в OpenGL верх там, где y больше
            Bitmap upside = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            new Canvas(upside).drawBitmap(photo, flip, null);
            int[] ids = new int[3];
            GLES20.glGenTextures(2, ids, 0);
            GLES20.glGenFramebuffers(1, ids, 2);
            bind(0, ids[0]);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, upside, 0);
            filter(false, false);
            bind(0, ids[1]);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
            filter(false, false);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, ids[2]);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, ids[1], 0);
            engine.renderStill(mask, found, ids[0], w, h, ids[2]);
            ByteBuffer pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels);
            if (GLES20.glGetError() != GLES20.GL_NO_ERROR) throw new RuntimeException("маски: фото не нарисовалось");
            pixels.position(0);
            upside.copyPixelsFromBuffer(pixels);
            new Canvas(photo).drawBitmap(upside, flip, null);
            upside.recycle();
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            EGL14.eglDestroySurface(display, surface);
            EGL14.eglDestroyContext(display, context); // вместе с ним уходят все текстуры и буферы
        }
    }

    // ---------- мелочи OpenGL ----------

    private void full(Program program, int texture, int width, int height) {
        GLES20.glUseProgram(program.id);
        GLES20.glUniform2f(program.at("uSize"), width, height);
        GLES20.glUniform1i(program.at("uFrame"), 0);
        if (program == frame) GLES20.glUniform4fv(program.at("uWarp"), ALL_WARPS / 4, warps, 0);
        bind(0, texture);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad);
        attributes(8, 0, 2, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private static void use(Program program, Face face, int width, int height) {
        GLES20.glUseProgram(program.id);
        GLES20.glUniform2f(program.at("uSize"), width, height);
        GLES20.glUniform3f(program.at("uTint"), face.tint[0], face.tint[1], face.tint[2]);
    }

    /** Тройки: номер, сколько чисел (минус — байты), сдвиг. Остальные выключаются. */
    private static void attributes(int stride, int... list) {
        for (int i = 0; i < ATTRIBUTES.length; i++) GLES20.glDisableVertexAttribArray(i);
        more(stride, list);
    }

    private static void more(int stride, int... list) {
        for (int i = 0; i < list.length; i += 3) {
            boolean bytes = list[i + 1] < 0;
            GLES20.glEnableVertexAttribArray(list[i]);
            GLES20.glVertexAttribPointer(list[i], Math.abs(list[i + 1]), bytes ? GLES20.GL_UNSIGNED_BYTE : GLES20.GL_FLOAT, bytes, stride, list[i + 2]);
        }
    }

    private static int upload(int target, Buffer from, int length) {
        int[] id = new int[1];
        GLES20.glGenBuffers(1, id, 0);
        GLES20.glBindBuffer(target, id[0]);
        GLES20.glBufferData(target, length, from, GLES20.GL_STATIC_DRAW);
        return id[0];
    }

    private static void bind(int unit, int id) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id);
    }

    private static void filter(boolean tile, boolean mip) {
        int wrap = tile ? GLES20.GL_REPEAT : GLES20.GL_CLAMP_TO_EDGE;
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, mip ? GLES20.GL_LINEAR_MIPMAP_LINEAR : GLES20.GL_LINEAR);
    }

    /** Рисунок из assets. 0 — не прочитался, маска обойдётся без него. */
    private int texture(String name, boolean tile) {
        Integer ready = textures.get(name);
        if (ready != null) return ready;
        int[] id = new int[1];
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open(FOLDER + name + ".webp")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            GLES20.glGenTextures(1, id, 0);
            bind(0, id[0]);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
            filter(tile, true);
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            b.recycle();
        } catch (Throwable e) {
            FileLog.e(e);
            id[0] = 0;
        }
        textures.put(name, id[0]);
        return id[0];
    }

    /** Холсты держим для каждого размера: в кружке их два, и менять размер по два раза за кадр дорого. */
    private void resize(int width, int height) {
        int[] c = null;
        for (int[] one : canvases) if (one[0] == width && one[1] == height) c = one;
        if (c == null) {
            if (canvases.size() > 2) dropCanvas();
            c = new int[]{width, height, 0, 0, 0};
            canvases.add(c);
            GLES20.glGenFramebuffers(1, c, 2);
            GLES20.glGenTextures(1, c, 3);
            GLES20.glGenRenderbuffers(1, c, 4);
            bind(0, c[3]);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
            filter(false, false);
            GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, c[4]);
            GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, width, height);
            GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, c[2]);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, c[3], 0);
            GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, c[4]);
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                throw new RuntimeException("маски: нет места под кадр " + width + "×" + height);
            }
        }
        canvasFrame = c[2];
        canvasColor = c[3];
    }

    private void dropCanvas() {
        int[] c = canvases.remove(0);
        GLES20.glDeleteFramebuffers(1, c, 2);
        GLES20.glDeleteTextures(1, c, 3);
        GLES20.glDeleteRenderbuffers(1, c, 4);
    }

    private static FloatBuffer floats(int count) {
        return ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }
}

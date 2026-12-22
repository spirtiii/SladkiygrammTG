package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.media.FaceDetector;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * SladkiyGram 6.3: фильтры и маски камеры (фото и видео из вложений, кружки).
 * Фильтр — цветовая матрица: в превью и видео она передаётся в шейдер на каждом кадре, поэтому
 * меняется сразу, а к готовому фото применяется ещё раз. Маска рисуется поверх лица, лицо ищет
 * системный FaceDetector: на фото — по снимку, в превью и видео — по уменьшенным кадрам.
 */
public class SladkiyCamera {

    public static final String KEY_FILTER = "camFilter";
    public static final String KEY_MASK = "camMask";
    public static final String KEY_PHOTO = "camPhoto";
    public static final String KEY_ROUND = "camRound";

    public static final String[] FILTERS = {
            "Без фильтра", "Ч/Б", "Сепия", "Тёплый", "Холодный", "Винтаж", "Яркий", "Нуар", "Конфетный"
    };

    /** Строки матрицы 3x3 и сдвиг (0..1): r' = m0*r + m1*g + m2*b + o0 и так далее. */
    private static final float[][] MATRICES = {
            null,
            {.299f, .587f, .114f, .299f, .587f, .114f, .299f, .587f, .114f, 0, 0, 0},
            {.393f, .769f, .189f, .349f, .686f, .168f, .272f, .534f, .131f, 0, 0, 0},
            {1.1f, 0, 0, 0, 1.0f, 0, 0, 0, .85f, .03f, .01f, 0},
            {.9f, 0, 0, 0, 1.0f, 0, 0, 0, 1.15f, 0, .01f, .03f},
            {.6f, .3f, .1f, .2f, .7f, .1f, .2f, .2f, .5f, .1f, .07f, .05f},
            saturation(1.6f),
            {.42f, .82f, .16f, .42f, .82f, .16f, .42f, .82f, .16f, -.2f, -.2f, -.2f},
            {1.05f, .05f, .05f, 0, .88f, .05f, .05f, .05f, 1.0f, .07f, 0, .05f},
    };

    public static final String[] MASKS = {
            "Без маски", "Корона", "Очки", "Сердечки", "Клоун", "Венок", "Конфетки", "Котик", "Зайка", "Звёзды"
    };
    private static final int MASK_CAT = 7, MASK_BUNNY = 8;

    /**
     * Части маски относительно лица: эмодзи, x и y центра в расстояниях между глазами
     * (0,0 — середина между глазами, y вниз), размер в тех же единицах. Котик и зайка рисуются отдельно.
     */
    private static final Object[][][] MASK_PARTS = {
            {},
            {{"👑", 0f, -2.0f, 2.2f}},
            {{"🕶", 0f, 0.1f, 2.4f}},
            {{"💖", -1.2f, -1.9f, 0.9f}, {"💕", 0f, -2.3f, 1.0f}, {"💗", 1.2f, -1.9f, 0.9f}},
            {{"🔴", 0f, 0.7f, 0.7f}, {"🎩", 0f, -2.2f, 2.2f}},
            {{"🌸", -1.5f, -1.5f, 0.9f}, {"🌼", -0.8f, -2.0f, 0.8f}, {"🌺", 0f, -2.2f, 0.9f}, {"🌼", 0.8f, -2.0f, 0.8f}, {"🌸", 1.5f, -1.5f, 0.9f}},
            {{"🍬", -1.7f, -1.5f, 1.0f}, {"🍭", 0f, -2.2f, 1.2f}, {"🍬", 1.7f, -1.5f, 1.0f}},
            {},
            {},
            {{"✨", -1.7f, -1.3f, 0.8f}, {"⭐", 0f, -2.2f, 0.9f}, {"✨", 1.7f, -1.3f, 0.8f}, {"🌟", -1.3f, 1.2f, 0.6f}, {"🌟", 1.3f, 1.2f, 0.6f}},
    };

    private static float[] saturation(float s) {
        float lr = .2126f * (1 - s), lg = .7152f * (1 - s), lb = .0722f * (1 - s);
        return new float[]{lr + s, lg, lb, lr, lg + s, lb, lr, lg, lb + s, 0, 0, 0};
    }

    public static int filter() {
        int f = SladkiyFeatures.integer(KEY_FILTER, 0);
        return f >= 0 && f < FILTERS.length ? f : 0;
    }

    public static int mask() {
        int m = SladkiyFeatures.integer(KEY_MASK, 0);
        return m >= 0 && m < MASKS.length ? m : 0;
    }

    public static boolean forPhoto() {
        return SladkiyFeatures.bool(KEY_PHOTO, true);
    }

    public static boolean forRound() {
        return SladkiyFeatures.bool(KEY_ROUND, true);
    }

    public static boolean photoActive() {
        return forPhoto() && (filter() != 0 || mask() != 0);
    }

    // ---------- шейдеры ----------

    private static final float[] IDENTITY = {1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0};

    /** Добавляет в фрагментный шейдер цветовую матрицу. После glUseProgram нужен вызов bind. */
    public static String wrap(String shader) {
        int main = shader == null ? -1 : shader.indexOf("void main()");
        int end = shader == null ? -1 : shader.lastIndexOf('}');
        if (main < 0 || end < main) return shader;
        return shader.substring(0, main)
                + "uniform mediump mat3 sgMatrix;\nuniform mediump vec3 sgOffset;\n"
                + shader.substring(main, end)
                + "    mediump vec3 sgColor = gl_FragColor.rgb * sgMatrix + sgOffset;\n"
                + "    gl_FragColor.rgb = clamp(sgColor, 0.0, 1.0);\n" + shader.substring(end);
    }

    /** Передаёт в программу текущий фильтр. on = false — картинка без изменений. */
    public static void bind(int program, boolean on) {
        bind(program, on ? filter() : 0);
    }

    static void bind(int program, int filter) {
        int matrix = GLES20.glGetUniformLocation(program, "sgMatrix");
        if (matrix < 0) return;
        float[] m = MATRICES[filter];
        if (m == null) m = IDENTITY;
        // строки матрицы уходят столбцами: в шейдере вектор умножается слева
        GLES20.glUniformMatrix3fv(matrix, 1, false, m, 0);
        GLES20.glUniform3f(GLES20.glGetUniformLocation(program, "sgOffset"), m[9], m[10], m[11]);
    }

    public static ColorMatrix colorMatrix(int f) {
        float[] m = MATRICES[f];
        if (m == null) return null;
        return new ColorMatrix(new float[]{
                m[0], m[1], m[2], 0, m[9] * 255,
                m[3], m[4], m[5], 0, m[10] * 255,
                m[6], m[7], m[8], 0, m[11] * 255,
                0, 0, 0, 1, 0
        });
    }

    // ---------- маски ----------

    /** Рисует маску для одного лица: cx, cy — середина между глазами, d — расстояние между глазами. */
    public static void drawMask(Canvas canvas, int mask, float cx, float cy, float d) {
        if (mask <= 0 || mask >= MASK_PARTS.length) return;
        if (mask == MASK_CAT || mask == MASK_BUNNY) {
            canvas.save();
            canvas.translate(cx, cy);
            canvas.scale(d, d);
            drawAnimal(canvas, mask == MASK_BUNNY);
            canvas.restore();
            return;
        }
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextAlign(Paint.Align.CENTER);
        for (Object[] part : MASK_PARTS[mask]) {
            paint.setTextSize((Float) part[3] * d);
            Paint.FontMetrics fm = paint.getFontMetrics();
            canvas.drawText((String) part[0], cx + (Float) part[1] * d,
                    cy + (Float) part[2] * d - (fm.ascent + fm.descent) / 2f, paint);
        }
    }

    /** Ушки, нос и усы. Координаты в расстояниях между глазами. */
    private static void drawAnimal(Canvas canvas, boolean bunny) {
        Paint fur = new Paint(Paint.ANTI_ALIAS_FLAG), inner = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        fur.setColor(bunny ? 0xFFF7F3F5 : 0xFF3A3340);
        inner.setColor(0xFFFFA9C4);
        line.setColor(bunny ? 0xFFF7F3F5 : 0xFF3A3340);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(0.05f);
        line.setStrokeCap(Paint.Cap.ROUND);
        for (int side = -1; side <= 1; side += 2) {
            canvas.save();
            canvas.scale(side, 1);
            if (bunny) {
                canvas.rotate(10, 0.7f, -1.4f);
                canvas.drawOval(0.35f, -3.3f, 1.05f, -1.2f, fur);
                canvas.drawOval(0.52f, -3.0f, 0.88f, -1.45f, inner);
                canvas.rotate(-10, 0.7f, -1.4f);
            } else {
                Path ear = new Path();
                ear.moveTo(0.45f, -1.55f);
                ear.quadTo(0.95f, -2.2f, 1.45f, -2.6f);
                ear.quadTo(1.75f, -1.9f, 1.6f, -1.05f);
                ear.close();
                canvas.drawPath(ear, fur);
                ear.reset();
                ear.moveTo(0.8f, -1.6f);
                ear.quadTo(1.1f, -2.0f, 1.36f, -2.2f);
                ear.quadTo(1.5f, -1.75f, 1.42f, -1.3f);
                ear.close();
                canvas.drawPath(ear, inner);
            }
            canvas.drawLine(0.55f, 0.75f, 1.6f, 0.55f, line);
            canvas.drawLine(0.55f, 0.9f, 1.65f, 0.95f, line);
            canvas.drawLine(0.55f, 1.05f, 1.55f, 1.35f, line);
            canvas.restore();
        }
        Path nose = new Path();
        nose.moveTo(-0.24f, 0.62f);
        nose.quadTo(0, 0.5f, 0.24f, 0.62f);
        nose.quadTo(0.14f, 0.86f, 0, 0.9f);
        nose.quadTo(-0.14f, 0.86f, -0.24f, 0.62f);
        nose.close();
        if (bunny) canvas.drawPath(nose, inner);
        else canvas.drawPath(nose, fur);
    }

    // ---------- фото ----------

    /**
     * Применяет фильтр и маску к снятому фото. Файл перезаписывается уже повёрнутым,
     * поэтому после успеха ориентация снимка становится 0.
     */
    public static boolean processPhoto(File file, int orientation) {
        if (file == null || !file.exists()) return false;
        int f = filter(), mask = mask();
        if (f == 0 && mask == 0) return false;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            int max = Math.max(o.outWidth, o.outHeight);
            int sample = 1;
            while (max / sample > 3200) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inMutable = true;
            Bitmap src = BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            if (src == null) return false;
            if (orientation > 0) {
                Matrix rm = new Matrix();
                rm.postRotate(orientation);
                Bitmap r = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), rm, true);
                if (r != src) src.recycle();
                src = r;
            }
            Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            ColorMatrix cm = colorMatrix(f);
            if (cm != null) p.setColorFilter(new ColorMatrixColorFilter(cm));
            canvas.drawBitmap(src, 0, 0, p);
            if (mask != 0) {
                drawFaces(canvas, src, mask);
            }
            src.recycle();
            try (FileOutputStream os = new FileOutputStream(file)) {
                out.compress(Bitmap.CompressFormat.JPEG, 92, os);
            }
            out.recycle();
            return true;
        } catch (Throwable e) {
            FileLog.e(e);
            return false;
        }
    }

    private static void drawFaces(Canvas canvas, Bitmap src, int mask) {
        int w = src.getWidth(), h = src.getHeight();
        float scale = Math.min(1f, 640f / Math.max(w, h));
        int sw = Math.max(2, Math.round(w * scale) & ~1), sh = Math.max(2, Math.round(h * scale));
        float sx = w / (float) sw, sy = h / (float) sh;
        Bitmap small = Bitmap.createBitmap(sw, sh, Bitmap.Config.RGB_565);
        new Canvas(small).drawBitmap(src, null, new android.graphics.Rect(0, 0, sw, sh), new Paint(Paint.FILTER_BITMAP_FLAG));
        FaceDetector.Face[] faces = new FaceDetector.Face[6];
        int count = 0;
        try {
            count = new FaceDetector(sw, sh, faces.length).findFaces(small, faces);
        } catch (Throwable e) {
            FileLog.e(e);
        }
        small.recycle();
        if (count <= 0) {
            // лицо не нашлось: рисуем по центру верхней части кадра
            float d = Math.min(w, h) * 0.16f;
            drawMask(canvas, mask, w / 2f, h * 0.4f, d);
            return;
        }
        PointF mid = new PointF();
        for (int i = 0; i < count; i++) {
            FaceDetector.Face face = faces[i];
            if (face == null || face.confidence() < 0.3f) continue;
            face.getMidPoint(mid);
            drawMask(canvas, mask, mid.x * sx, mid.y * sy, face.eyesDistance() * (sx + sy) / 2f);
        }
    }

    // ---------- маска в превью и видео (OpenGL) ----------

    /** Положение лица в долях кадра: середина между глазами и расстояние между глазами от ширины. */
    static class Face {
        final float x, y, eyes;

        Face(float x, float y, float eyes) {
            this.x = x;
            this.y = y;
            this.eyes = eyes;
        }
    }

    private static DispatchQueue faceQueue;

    private static synchronized DispatchQueue faceQueue() {
        if (faceQueue == null) faceQueue = new DispatchQueue("sgFaces");
        return faceQueue;
    }

    /**
     * Рисует маску поверх уже нарисованного кадра. Создаётся и вызывается на GL-потоке своего рендерера.
     * Раз в несколько кадров уменьшает кадр, читает его и ищет лицо в фоне, а рисует по последнему месту.
     */
    public static class GlOverlay {
        private static final int DETECT_SIDE = 256;
        private static final int EVERY = 5;
        /** Картинка маски: сторона в пикселях, место лица и расстояние между глазами в долях стороны. */
        private static final int IMAGE = 512;
        private static final float IMAGE_X = 0.5f, IMAGE_Y = 0.62f, IMAGE_EYES = 0.17f;

        private final boolean round;
        private int program, imageTexture, frameTexture, smallTexture, frameBuffer, uploadedMask;
        private int smallWidth, smallHeight, frame;
        private boolean failed;
        private FloatBuffer vertices, fullVertices, coords;
        private ByteBuffer pixels;
        private volatile Face found;
        private volatile boolean busy;
        private float x, y, eyes;

        public GlOverlay(boolean round) {
            this.round = round;
        }

        public void draw(int width, int height) {
            int mask = mask();
            if (mask == 0 || failed || width <= 0 || height <= 0 || !(round ? forRound() : forPhoto())) return;
            boolean blend = GLES20.glIsEnabled(GLES20.GL_BLEND);
            try {
                if (program == 0) init();
                if (failed) return;
                GLES20.glUseProgram(program);
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
                GLES20.glEnableVertexAttribArray(0);
                GLES20.glEnableVertexAttribArray(1);
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                GLES20.glDisable(GLES20.GL_BLEND);
                coords.position(0);
                GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, 8, coords);
                if (!busy && frame++ % EVERY == 0) detect(width, height);

                if (mask != uploadedMask) {
                    Bitmap b = Bitmap.createBitmap(IMAGE, IMAGE, Bitmap.Config.ARGB_8888);
                    drawMask(new Canvas(b), mask, IMAGE * IMAGE_X, IMAGE * IMAGE_Y, IMAGE * IMAGE_EYES);
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTexture);
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
                    b.recycle();
                    uploadedMask = mask;
                }
                place(width, height);

                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
                GLES20.glViewport(0, 0, width, height);
                GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 8, vertices);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTexture);
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            } catch (Throwable e) {
                FileLog.e(e);
                failed = true;
            } finally {
                // состояние, которое ждёт остальной рендерер
                GLES20.glBlendFuncSeparate(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA, GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
                if (blend) GLES20.glEnable(GLES20.GL_BLEND);
                else GLES20.glDisable(GLES20.GL_BLEND);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
                if (!round) {
                    GLES20.glDisableVertexAttribArray(0);
                    GLES20.glDisableVertexAttribArray(1);
                    GLES20.glUseProgram(0);
                }
            }
        }

        /** Плавно ведёт маску за лицом; пока лица не было — по центру. */
        private void place(int width, int height) {
            Face face = found;
            if (face == null) face = new Face(0.5f, round ? 0.45f : 0.4f, 0.17f * Math.min(width, height) / width);
            if (eyes == 0) {
                x = face.x;
                y = face.y;
                eyes = face.eyes;
            } else {
                x += (face.x - x) * 0.3f;
                y += (face.y - y) * 0.3f;
                eyes += (face.eyes - eyes) * 0.2f;
            }
            float side = eyes * width / IMAGE_EYES;
            float left = (x * width - side * IMAGE_X) / width * 2 - 1, right = left + side / width * 2;
            float top = 1 - (y * height - side * IMAGE_Y) / height * 2, bottom = top - side / height * 2;
            vertices.position(0);
            vertices.put(new float[]{left, bottom, right, bottom, left, top, right, top}).position(0);
        }

        /** Кадр → маленькая текстура → память → FaceDetector в фоне. */
        private void detect(int width, int height) {
            float scale = Math.min(1f, DETECT_SIDE / (float) Math.max(width, height));
            int w = Math.max(2, Math.round(width * scale) & ~1), h = Math.max(2, Math.round(height * scale));
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frameTexture);
            GLES20.glCopyTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGB, 0, 0, width, height, 0);
            if (GLES20.glGetError() != GLES20.GL_NO_ERROR) return;
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frameBuffer);
            if (w != smallWidth || h != smallHeight) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, smallTexture);
                GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
                GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, smallTexture, 0);
                pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
                smallWidth = w;
                smallHeight = h;
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frameTexture);
            }
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                GLES20.glViewport(0, 0, w, h);
                GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 8, fullVertices);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                pixels.position(0);
                // текстура перевёрнута при рисовании, поэтому первая строка — верх кадра
                GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels);
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                pixels.position(0);
                b.copyPixelsFromBuffer(pixels);
                busy = true;
                faceQueue().postRunnable(() -> {
                    try {
                        Face face = findFace(b);
                        if (face != null) found = face;
                    } catch (Throwable e) {
                        FileLog.e(e);
                    } finally {
                        b.recycle();
                        busy = false;
                    }
                });
            }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        }

        static Face findFace(Bitmap source) {
            int w = source.getWidth(), h = source.getHeight();
            Bitmap b = source.copy(Bitmap.Config.RGB_565, false);
            FaceDetector.Face[] faces = new FaceDetector.Face[1];
            int count = new FaceDetector(w, h, 1).findFaces(b, faces);
            b.recycle();
            if (count == 0 || faces[0] == null || faces[0].confidence() < 0.35f) return null;
            PointF mid = new PointF();
            faces[0].getMidPoint(mid);
            return new Face(mid.x / w, mid.y / h, faces[0].eyesDistance() / w);
        }

        private void init() {
            int v = shader(GLES20.GL_VERTEX_SHADER, "attribute vec4 aPosition;\nattribute vec2 aTex;\nvarying vec2 v;\n" +
                    "void main() { gl_Position = aPosition; v = aTex; }\n");
            int f = shader(GLES20.GL_FRAGMENT_SHADER, "precision mediump float;\nvarying vec2 v;\nuniform sampler2D sTexture;\n" +
                    "void main() { gl_FragColor = texture2D(sTexture, v); }\n");
            int p = GLES20.glCreateProgram();
            GLES20.glAttachShader(p, v);
            GLES20.glAttachShader(p, f);
            GLES20.glBindAttribLocation(p, 0, "aPosition");
            GLES20.glBindAttribLocation(p, 1, "aTex");
            GLES20.glLinkProgram(p);
            GLES20.glDeleteShader(v);
            GLES20.glDeleteShader(f);
            int[] out = new int[3];
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, out, 0);
            if (out[0] == 0) {
                GLES20.glDeleteProgram(p);
                failed = true;
                return;
            }
            GLES20.glUseProgram(p);
            GLES20.glUniform1i(GLES20.glGetUniformLocation(p, "sTexture"), 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glGenTextures(3, out, 0);
            for (int texture : out) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            }
            imageTexture = out[0];
            frameTexture = out[1];
            smallTexture = out[2];
            GLES20.glGenFramebuffers(1, out, 0);
            frameBuffer = out[0];
            vertices = buffer(new float[8]);
            fullVertices = buffer(new float[]{-1, -1, 1, -1, -1, 1, 1, 1});
            program = p;
            coords = buffer(new float[]{0, 1, 1, 1, 0, 0, 1, 0});
        }

        public void release() {
            if (program == 0) return;
            GLES20.glDeleteProgram(program);
            GLES20.glDeleteTextures(3, new int[]{imageTexture, frameTexture, smallTexture}, 0);
            GLES20.glDeleteFramebuffers(1, new int[]{frameBuffer}, 0);
            program = uploadedMask = smallWidth = smallHeight = 0;
        }

        private static int shader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            return s;
        }

        private static FloatBuffer buffer(float[] v) {
            FloatBuffer b = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            b.put(v).position(0);
            return b;
        }
    }
}

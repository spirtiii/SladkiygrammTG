package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.opengl.GLES20;
import android.os.SystemClock;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * SladkiyGram 6.3: фильтры и маски камеры (фото и видео из вложений, кружки).
 * Фильтр — цветовая матрица: в превью и видео она передаётся в шейдер на каждом кадре, поэтому
 * меняется сразу, а к готовому фото применяется ещё раз. Маски рисует {@link SladkiyMaskEngine}:
 * на фото — по снимку, в превью и видео — по уменьшенным кадрам.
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

    /** Список и порядок — из sladkiy/art/masks/list.js, рисует их {@link SladkiyMaskEngine}. */
    public static final String[] MASKS = {
            "Без маски", "Корона", "Очки", "Сердечки", "Клоун", "Венок", "Конфетки", "Котик", "Зайка", "Звёзды", "Пёсик", "Лиса", "Тигр", "Панда",
            "Единорог", "Демон", "Ангел", "Сладкий череп", "Робот", "Пришелец", "Дед Мороз", "Олень", "Котик + пёсик", "Ангел + демон",
            "Большие глаза", "Большой рот"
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
            src.recycle();
            if (mask != 0) {
                try {
                    SladkiyMaskEngine.photo(out, mask);
                } catch (Throwable e) { // не хватило памяти или видеокарты: фото уйдёт с фильтром, но без маски
                    FileLog.e(e);
                }
            }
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

    // ---------- маска в превью и видео (OpenGL) ----------

    private static DispatchQueue faceQueue;

    private static synchronized DispatchQueue faceQueue() {
        if (faceQueue == null) faceQueue = new DispatchQueue("sgFaces");
        return faceQueue;
    }

    /**
     * Маска поверх уже нарисованного кадра. Создаётся и вызывается на GL-потоке своего рендерера.
     * Кадр уменьшается, лица на нём ищутся в фоне, а рисует {@link SladkiyMaskEngine}.
     */
    public static class GlOverlay {
        private static final int DETECT_SIDE = 480;

        private final boolean round;
        private SladkiyMaskEngine engine;
        private int program, frameTexture, smallTexture, frameBuffer;
        private int frameWidth, frameHeight, smallWidth, smallHeight;
        private boolean failed;
        private FloatBuffer corners;
        private ByteBuffer pixels;
        private volatile SladkiyMaskEngine.Found found;
        private volatile boolean busy;

        public GlOverlay(boolean round) {
            this.round = round;
        }

        public void draw(int width, int height) {
            int mask = mask();
            if (mask == 0 || failed || width <= 0 || height <= 0 || !(round ? forRound() : forPhoto())) return;
            boolean blend = GLES20.glIsEnabled(GLES20.GL_BLEND);
            try {
                if (engine == null) init();
                double time = SystemClock.elapsedRealtimeNanos() / 1e9;
                copyFrame(width, height);
                if (!busy) detect(width, height, time);
                SladkiyMaskEngine.Found fresh = found;
                if (fresh != null) {
                    found = null;
                    engine.update(fresh, width, height);
                }
                engine.render(mask, frameTexture, width, height, time, 0);
            } catch (Throwable e) {
                FileLog.e(e);
                failed = true;
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
                GLES20.glDisable(GLES20.GL_DEPTH_TEST);
                GLES20.glColorMask(true, true, true, true);
            } finally {
                // состояние, которое ждёт остальной рендерер
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                GLES20.glBlendFuncSeparate(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA, GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
                if (blend) GLES20.glEnable(GLES20.GL_BLEND);
                else GLES20.glDisable(GLES20.GL_BLEND);
                if (round) {
                    GLES20.glEnableVertexAttribArray(0);
                    GLES20.glEnableVertexAttribArray(1);
                }
            }
        }

        private void copyFrame(int width, int height) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frameTexture);
            if (width == frameWidth && height == frameHeight) {
                GLES20.glCopyTexSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            } else {
                GLES20.glCopyTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGB, 0, 0, width, height, 0);
                frameWidth = width;
                frameHeight = height;
            }
        }

        /** Кадр → маленькая текстура → память → поиск лиц в фоне. */
        private void detect(int width, int height, double time) {
            float scale = Math.min(1f, DETECT_SIDE / (float) Math.max(width, height));
            int w = Math.max(2, Math.round(width * scale) & ~1), h = Math.max(2, Math.round(height * scale));
            if (w != smallWidth || h != smallHeight) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, smallTexture);
                GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
                pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
                smallWidth = w;
                smallHeight = h;
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frameTexture);
            }
            GLES20.glDisable(GLES20.GL_BLEND);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frameBuffer);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, smallTexture, 0);
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                GLES20.glViewport(0, 0, w, h);
                GLES20.glUseProgram(program);
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
                GLES20.glEnableVertexAttribArray(0);
                corners.position(0);
                GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 8, corners);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                GLES20.glDisableVertexAttribArray(0);
                pixels.position(0);
                // шейдер переворачивает кадр, поэтому первая строка в памяти — верх
                GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels);
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                pixels.position(0);
                b.copyPixelsFromBuffer(pixels);
                busy = true;
                faceQueue().postRunnable(() -> {
                    try {
                        found = SladkiyMaskEngine.find(b, width, height, time);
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

        private void init() throws Exception {
            engine = new SladkiyMaskEngine();
            int v = shader(GLES20.GL_VERTEX_SHADER, "attribute vec2 aPosition;\nvarying vec2 v;\n" +
                    "void main() { gl_Position = vec4(aPosition, 0.0, 1.0); v = vec2(aPosition.x * 0.5 + 0.5, 0.5 - aPosition.y * 0.5); }\n");
            int f = shader(GLES20.GL_FRAGMENT_SHADER, "precision mediump float;\nvarying vec2 v;\nuniform sampler2D sTexture;\n" +
                    "void main() { gl_FragColor = vec4(texture2D(sTexture, v).rgb, 1.0); }\n");
            program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, v);
            GLES20.glAttachShader(program, f);
            GLES20.glBindAttribLocation(program, 0, "aPosition");
            GLES20.glLinkProgram(program);
            GLES20.glDeleteShader(v);
            GLES20.glDeleteShader(f);
            GLES20.glUseProgram(program);
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "sTexture"), 0);
            int[] out = new int[2];
            GLES20.glGenTextures(2, out, 0);
            frameTexture = out[0];
            smallTexture = out[1];
            for (int texture : out) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            }
            GLES20.glGenFramebuffers(1, out, 0);
            frameBuffer = out[0];
            corners = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
            corners.put(new float[]{-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
        }

        public void release() {
            if (engine == null) return;
            engine.release();
            engine = null;
            GLES20.glDeleteProgram(program);
            GLES20.glDeleteTextures(2, new int[]{frameTexture, smallTexture}, 0);
            GLES20.glDeleteFramebuffers(1, new int[]{frameBuffer}, 0);
            frameWidth = frameHeight = smallWidth = smallHeight = 0;
        }

        private static int shader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            return s;
        }
    }
}

package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Handler;
import android.os.SystemClock;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.Segmentation;
import com.google.mlkit.vision.segmentation.SegmentationMask;
import com.google.mlkit.vision.segmentation.Segmenter;
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions;

import org.webrtc.CapturerObserver;
import org.webrtc.GlTextureFrameBuffer;
import org.webrtc.RendererCommon;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.TextureBufferImpl;
import org.webrtc.ThreadUtils;
import org.webrtc.VideoFrame;
import org.webrtc.YuvConverter;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;

/**
 * SladkiyGram: камера в звонке. Стоит между камерой и WebRTC: кадр перерисовывается с фильтром, фоном вместо комнаты и маской,
 * поэтому собеседник видит то же, что и ты в своём окошке. Фильтры и маски общие с {@link SladkiyCamera},
 * человека от комнаты отделяет ML Kit на самом телефоне. Выбор действует до конца звонка.
 * Всё, кроме поиска лица и человека, идёт на потоке камеры, где уже включён её контекст OpenGL.
 */
public class SladkiyCallCamera implements CapturerObserver {

    public static final String[] BACKGROUNDS = {"Комната", "Размытие", "Новый год", "Космос", "Неон", "Закат", "Облака", "Конфетка", "Черника", "Мята", "Карамель", "Персик", "Шоколад",
            "Сакура", "Океан", "Хэллоуин", "Северное сияние", "Дождливый город", "Клубника", "Осенний лес",
            "Арбуз", "Лаванда", "Сладкая вата", "Матча", "Ночной Токио", "Звёздная пустыня",
            "Парк аттракционов", "Джунгли", "Кофейня", "Пиксельная игра", "Замок в облаках"};
    /** Рисунки тех же сладких тем. */
    private static final String[] ART = {null, null, "newyear", "space", "neon", "sunset", "light", "candy", "blueberry", "mint", "caramel", "peach", "dark",
            "sakura", "ocean", "halloween", "aurora", "rain", "strawberry", "autumn",
            "watermelon", "lavender", "cotton", "matcha", "tokyo", "desert",
            "park", "jungle", "cafe", "pixel", "castle"};
    private static final int BLUR = 1;

    public static volatile int filter, mask, background;
    /** Не вышло отделить человека от комнаты: комнату всё равно не показываем. */
    public static volatile boolean broken;

    public static boolean active() {
        return filter != 0 || mask != 0 || background != 0;
    }

    static void reset() {
        filter = mask = background = 0;
        broken = false;
    }

    /** Картинка фона для кнопки. Вызывать не из главного потока. */
    public static Bitmap thumb(int index) {
        return ART[index] == null ? null : SladkiyThemes.load(ART[index], 8);
    }

    private static final int SMALL = 256, SMALL_FACE = 432; // длинная сторона кадра, по которому ищем человека и лица
    private static final int BUFFERS = 5;          // сколько кадров может одновременно ждать отправки

    private final CapturerObserver target;
    private final Handler handler;

    public SladkiyCallCamera(CapturerObserver target, SurfaceTextureHelper helper) {
        this.target = target;
        this.handler = helper.getHandler();
    }

    @Override
    public void onCapturerStarted(boolean success) {
        target.onCapturerStarted(success);
    }

    @Override
    public void onCapturerStopped() {
        target.onCapturerStopped();
        ThreadUtils.invokeAtFrontUninterruptibly(handler, this::release);
    }

    @Override
    public void onFrameCaptured(VideoFrame frame) {
        if (!active() || failed && background == 0 || !(frame.getBuffer() instanceof VideoFrame.TextureBuffer)
                || ((VideoFrame.TextureBuffer) frame.getBuffer()).getType() != VideoFrame.TextureBuffer.Type.OES) {
            target.onFrameCaptured(frame);
            return;
        }
        VideoFrame out = null;
        try {
            out = process((VideoFrame.TextureBuffer) frame.getBuffer(), frame.getRotation(), frame.getTimestampNs());
        } catch (Throwable e) {
            FileLog.e(e);
            failed = true; // с фоном показывать нечего: комнату открывать нельзя, картинка просто замрёт
            broken = background != 0;
        }
        if (out == null) return; // все буферы заняты: кадр пропускаем
        target.onFrameCaptured(out);
        out.release();
    }

    // ---------- рисование ----------

    private static class Out {
        final GlTextureFrameBuffer buffer = new GlTextureFrameBuffer(GLES20.GL_RGBA);
        boolean busy;
    }

    private final ArrayList<Out> buffers = new ArrayList<>();
    private YuvConverter yuv;
    private int main, copy, blur, sticker;
    private int personTexture, backTexture;
    private GlTextureFrameBuffer upright1, upright2; // ровный кадр до маски и после неё
    private SladkiyMaskEngine engine;
    private boolean maskFailed;
    private GlTextureFrameBuffer small, smallBlur;
    private int uploadedBack;
    private boolean failed;

    private final FloatBuffer clip = floats(8), camera = floats(8), upright = floats(8), quad = floats(8);
    private final FloatBuffer over = floats(8).put(new float[]{0, 1, 1, 1, 0, 0, 1, 0});
    private final FloatBuffer plain = floats(8).put(new float[]{0, 0, 1, 0, 0, 1, 1, 1});

    private VideoFrame process(VideoFrame.TextureBuffer in, int rotation, long time) {
        int w = in.getWidth(), h = in.getHeight(), filter = SladkiyCallCamera.filter, mask = maskFailed ? 0 : SladkiyCallCamera.mask, back = background;
        Out out = free(w, h);
        if (out == null) return null;
        if (main == 0) init();
        boolean side = rotation % 180 != 0;
        int uw = side ? h : w, uh = side ? w : h; // размеры ровного кадра, каким его увидят
        corners(rotation);
        float[] matrix = RendererCommon.convertMatrixFromAndroidGraphicsMatrix(in.getTransformMatrix());

        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1);
        double now = SystemClock.elapsedRealtimeNanos() / 1e9;
        boolean lookPerson = back != 0 && !personBusy, lookFace = mask != 0 && !faceBusy;
        if (lookPerson || lookFace || back == BLUR) shrink(in, matrix, uw, uh, mask != 0 ? SMALL_FACE : SMALL);
        if (lookPerson || lookFace) analyse(lookPerson, lookFace, now);
        if (back == BLUR) blur();
        else if (back != 0) loadBack(back);
        if (back != 0) uploadPerson();
        else personReady = false;

        // с маской сначала рисуем ровный кадр: движок масок поворотов не знает
        FloatBuffer corners = clip;
        if (mask != 0) {
            if (upright1 == null) {
                upright1 = new GlTextureFrameBuffer(GLES20.GL_RGBA);
                upright2 = new GlTextureFrameBuffer(GLES20.GL_RGBA);
            }
            upright1.setSize(uw, uh);
            upright2.setSize(uw, uh);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, upright1.getFrameBufferId());
            GLES20.glViewport(0, 0, uw, uh);
            quad(0, 1, 1, 0);
            corners = quad;
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, out.buffer.getFrameBufferId());
            GLES20.glViewport(0, 0, w, h);
        }
        GLES20.glUseProgram(main);
        GLES20.glUniformMatrix4fv(at(main, "uTex"), 1, false, matrix, 0);
        texture(0, GLES11Ext.GL_TEXTURE_EXTERNAL_OES, in.getTextureId());
        texture(1, GLES20.GL_TEXTURE_2D, personTexture);
        boolean pictureReady = back == BLUR || back != 0 && uploadedBack == back;
        texture(2, GLES20.GL_TEXTURE_2D, back == BLUR ? small.getTextureId() : backTexture);
        GLES20.glUniform1f(at(main, "uBack"), back == 0 ? 0 : pictureReady ? 1 : 0.5f);
        GLES20.glUniform1f(at(main, "uPerson"), personReady ? 1 : 0);
        // рисунок закрывает кадр целиком, лишнее обрезается с краёв
        float cw = 1, ch = 1;
        if (back != BLUR && pictureReady) {
            float frameAspect = uw / (float) uh;
            if (frameAspect > backAspect) ch = backAspect / frameAspect;
            else cw = frameAspect / backAspect;
        }
        GLES20.glUniform4f(at(main, "uCrop"), (1 - cw) / 2, (1 - ch) / 2, cw, ch);
        SladkiyCamera.bind(main, filter);
        draw(corners, camera, upright);
        if (mask != 0) {
            int ready = wearMask(mask, uw, uh, now) ? upright2.getTextureId() : upright1.getTextureId();
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, out.buffer.getFrameBufferId());
            GLES20.glViewport(0, 0, w, h);
            GLES20.glDisable(GLES20.GL_BLEND);
            GLES20.glUseProgram(sticker);
            texture(0, GLES20.GL_TEXTURE_2D, ready);
            draw(clip, over, over);
        }

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        for (int i = 2; i >= 0; i--) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + i);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
        }
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0);
        GLES20.glUseProgram(0);
        GLES20.glFinish(); // дальше кадр читают в других контекстах
        out.busy = true;
        return new VideoFrame(new TextureBufferImpl(w, h, VideoFrame.TextureBuffer.Type.RGB, out.buffer.getTextureId(), new Matrix(), handler, yuv,
                () -> handler.post(() -> {
                    out.busy = false;
                    if (!buffers.contains(out)) out.buffer.release();
                })), rotation, time);
    }

    private Out free(int w, int h) {
        for (int i = buffers.size() - 1; i >= 0; i--) {
            Out o = buffers.get(i);
            if (o.busy) continue;
            if (o.buffer.getWidth() == w && o.buffer.getHeight() == h) return o;
            o.buffer.release();
            buffers.remove(i);
        }
        if (buffers.size() >= BUFFERS) return null;
        Out o = new Out();
        o.buffer.setSize(w, h);
        buffers.add(o);
        return o;
    }

    /** Где углы ровного кадра лежат в кадре камеры. Ровный кадр: x вправо, y вниз; в OpenGL y вверх. */
    private void corners(int rotation) {
        clip.clear();
        camera.clear();
        upright.clear();
        for (int i = 0; i < 4; i++) {
            float u = i & 1, v = i >> 1, x = toX(rotation, u, v), y = 1 - toY(rotation, u, v);
            clip.put(x * 2 - 1).put(y * 2 - 1);
            camera.put(x).put(y);
            upright.put(u).put(v);
        }
    }

    private static float toX(int rotation, float u, float v) {
        return rotation == 90 ? v : rotation == 180 ? 1 - u : rotation == 270 ? 1 - v : u;
    }

    private static float toY(int rotation, float u, float v) {
        return rotation == 90 ? 1 - u : rotation == 180 ? 1 - v : rotation == 270 ? u : v;
    }

    /** Кадр целиком, ровный и маленький: первая строка в памяти — верх. */
    private void shrink(VideoFrame.TextureBuffer in, float[] matrix, int uw, int uh, int side) {
        float k = side / (float) Math.max(uw, uh);
        int w = Math.max(16, Math.round(uw * k) & ~3), h = Math.max(16, Math.round(uh * k) & ~3);
        if (small == null) small = new GlTextureFrameBuffer(GLES20.GL_RGBA);
        small.setSize(w, h);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, small.getFrameBufferId());
        GLES20.glViewport(0, 0, w, h);
        GLES20.glUseProgram(copy);
        GLES20.glUniformMatrix4fv(at(copy, "uTex"), 1, false, matrix, 0);
        texture(0, GLES11Ext.GL_TEXTURE_EXTERNAL_OES, in.getTextureId());
        quad(0, 0, 1, 1);
        draw(quad, camera, upright);
    }

    /** Размытая комната: два прохода туда и обратно по маленькому кадру. */
    private void blur() {
        if (smallBlur == null) smallBlur = new GlTextureFrameBuffer(GLES20.GL_RGBA);
        int w = small.getWidth(), h = small.getHeight();
        smallBlur.setSize(w, h);
        GLES20.glUseProgram(blur);
        GLES20.glViewport(0, 0, w, h);
        quad(0, 0, 1, 1);
        for (int i = 0; i < 4; i++) {
            boolean there = i % 2 == 0;
            float step = (i < 2 ? 1.5f : 3f) * Math.max(w, h) / SMALL; // кадр крупнее — и размытие шире: комнату видно быть не должно
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, (there ? smallBlur : small).getFrameBufferId());
            GLES20.glUniform2f(at(blur, "uStep"), there ? step / w : 0, there ? 0 : step / h);
            texture(0, GLES20.GL_TEXTURE_2D, (there ? small : smallBlur).getTextureId());
            draw(quad, plain, plain);
        }
    }

    /** Маска поверх уже готового кадра: настоящей комнаты движок не видит. Не вышло — звонок идёт дальше без маски. */
    private boolean wearMask(int mask, int w, int h, double now) {
        try {
            if (engine == null) engine = new SladkiyMaskEngine();
            SladkiyMaskEngine.Found fresh = found;
            if (fresh != null) {
                found = null;
                engine.update(fresh, w, h);
            }
            engine.render(mask, upright1.getTextureId(), w, h, now, upright2.getFrameBufferId());
            return true;
        } catch (Throwable e) {
            FileLog.e(e);
            maskFailed = true;
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            GLES20.glColorMask(true, true, true, true);
            GLES20.glDepthMask(true);
            return false;
        }
    }

    private void quad(float left, float top, float right, float bottom) {
        quad.clear();
        quad.put(new float[]{left * 2 - 1, top * 2 - 1, right * 2 - 1, top * 2 - 1, left * 2 - 1, bottom * 2 - 1, right * 2 - 1, bottom * 2 - 1});
    }

    private static void texture(int unit, int target, int id) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit);
        GLES20.glBindTexture(target, id);
    }

    private static void draw(FloatBuffer position, FloatBuffer first, FloatBuffer second) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        FloatBuffer[] all = {position, first, second};
        for (int i = 0; i < 3; i++) {
            all[i].position(0);
            GLES20.glEnableVertexAttribArray(i);
            GLES20.glVertexAttribPointer(i, 2, GLES20.GL_FLOAT, false, 0, all[i]);
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        for (int i = 0; i < 3; i++) GLES20.glDisableVertexAttribArray(i);
    }

    // ---------- лицо и человек ----------

    private static DispatchQueue queue;
    private volatile boolean faceBusy, personBusy;
    private volatile SladkiyMaskEngine.Found found;
    private final SladkiyMaskEngine.Finder finder = new SladkiyMaskEngine.Finder(); // только в queue
    private ByteBuffer pixels;

    private Segmenter segmenter;                   // только в queue
    private int misses;
    private volatile byte[] person;                // свежая маска, забирает поток камеры
    private volatile int personWidth, personHeight;
    private boolean personReady;

    private static synchronized DispatchQueue queue() {
        if (queue == null) queue = new DispatchQueue("sgCallCamera");
        return queue;
    }

    private void analyse(boolean wantPerson, boolean wantFace, double now) {
        int w = small.getWidth(), h = small.getHeight();
        if (pixels == null || pixels.capacity() != w * h * 4) pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
        pixels.clear();
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, small.getFrameBufferId());
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        pixels.rewind();
        b.copyPixelsFromBuffer(pixels);
        if (wantFace) faceBusy = true;
        if (wantPerson) personBusy = true;
        queue().postRunnable(() -> {
            try {
                if (wantPerson) findPerson(b);
            } catch (Throwable e) {
                FileLog.e(e);
                if (++misses == 5) broken = true;
            } finally {
                personBusy = personBusy && !wantPerson;
            }
            try {
                if (wantFace) found = finder.find(b, now);
            } catch (Throwable e) {
                FileLog.e(e);
            } finally {
                faceBusy = faceBusy && !wantFace;
            }
            b.recycle();
        });
    }

    private void findPerson(Bitmap b) throws Exception {
        if (segmenter == null) {
            segmenter = Segmentation.getClient(new SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.STREAM_MODE).enableRawSizeMask().build());
        }
        SegmentationMask m = Tasks.await(segmenter.process(InputImage.fromBitmap(b, 0)));
        FloatBuffer f = m.getBuffer().order(ByteOrder.nativeOrder()).asFloatBuffer();
        int w = m.getWidth(), h = m.getHeight();
        byte[] out = new byte[w * h];
        for (int i = 0; i < out.length; i++) out[i] = (byte) (f.get(i) * 255);
        personWidth = w;
        personHeight = h;
        person = out;
        misses = 0;
        broken = false;
    }

    private void uploadPerson() {
        byte[] p = person;
        if (p == null) return;
        person = null;
        texture(0, GLES20.GL_TEXTURE_2D, personTexture);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, personWidth, personHeight, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, ByteBuffer.wrap(p));
        personReady = true;
    }

    private volatile Bitmap backBitmap;
    private volatile int backBitmapOf, backLoading;
    private float backAspect = 1;

    private void loadBack(int back) {
        if (uploadedBack == back) return;
        Bitmap b = backBitmap;
        if (b != null && backBitmapOf == back) {
            backBitmap = null;
            texture(0, GLES20.GL_TEXTURE_2D, backTexture);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
            backAspect = b.getWidth() / (float) b.getHeight();
            b.recycle();
            uploadedBack = back;
            backLoading = 0;
        } else if (backLoading != back) {
            backLoading = back;
            Utilities.globalQueue.postRunnable(() -> {
                Bitmap loaded = SladkiyThemes.load(ART[back], 2);
                if (loaded == null || backLoading != back) return;
                backBitmapOf = back;
                backBitmap = loaded;
            });
        }
    }

    // ---------- шейдеры ----------

    private static final String VERTEX = "attribute vec4 aPos;\nattribute vec2 aOne;\nattribute vec2 aTwo;\nuniform mat4 uTex;\nvarying vec2 one;\nvarying vec2 two;\n"
            + "void main() { gl_Position = aPos; one = %s; two = aTwo; }\n";
    private static final String CAMERA = "(uTex * vec4(aOne, 0.0, 1.0)).xy", PLAIN = "aOne";
    private static final String OES = "#extension GL_OES_EGL_image_external : require\nprecision highp float;\nvarying vec2 one;\nvarying vec2 two;\nuniform samplerExternalOES uCamera;\n";
    private static final String SIMPLE = "precision highp float;\nvarying vec2 one;\nuniform sampler2D uImage;\n";

    private void init() {
        // uBack: 0 — комната, 0.5 — рисунок ещё грузится (тёмный экран), 1 — фон готов. Пока человека не нашли, виден только фон.
        main = program(String.format(VERTEX, CAMERA), SladkiyCamera.wrap(OES
                + "uniform sampler2D uMask;\nuniform sampler2D uImage;\nuniform vec4 uCrop;\nuniform float uBack;\nuniform float uPerson;\n"
                + "void main() {\n    vec3 c = texture2D(uCamera, one).rgb;\n    if (uBack > 0.25) {\n"
                + "        float a = uPerson * smoothstep(0.35, 0.75, texture2D(uMask, two).r);\n"
                + "        vec3 b = uBack > 0.75 ? texture2D(uImage, uCrop.xy + two * uCrop.zw).rgb : vec3(0.08);\n"
                + "        c = mix(b, c, a);\n    }\n    gl_FragColor = vec4(c, 1.0);\n}\n"));
        copy = program(String.format(VERTEX, CAMERA), OES + "void main() { gl_FragColor = texture2D(uCamera, one); }\n");
        blur = program(String.format(VERTEX, PLAIN), SIMPLE + "uniform vec2 uStep;\nvoid main() {\n"
                + "    vec4 c = texture2D(uImage, one) * 0.227;\n"
                + "    c += (texture2D(uImage, one + uStep * 1.385) + texture2D(uImage, one - uStep * 1.385)) * 0.316;\n"
                + "    c += (texture2D(uImage, one + uStep * 3.231) + texture2D(uImage, one - uStep * 3.231)) * 0.0705;\n"
                + "    gl_FragColor = c;\n}\n");
        sticker = program(String.format(VERTEX, PLAIN), SIMPLE + "void main() { gl_FragColor = texture2D(uImage, one); }\n");
        int[] t = new int[2];
        GLES20.glGenTextures(2, t, 0);
        for (int id : t) {
            texture(0, GLES20.GL_TEXTURE_2D, id);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        }
        personTexture = t[0];
        backTexture = t[1];
        yuv = new YuvConverter();
    }

    private static int program(String vertex, String fragment) {
        int p = GLES20.glCreateProgram(), v = shader(GLES20.GL_VERTEX_SHADER, vertex), f = shader(GLES20.GL_FRAGMENT_SHADER, fragment);
        GLES20.glAttachShader(p, v);
        GLES20.glAttachShader(p, f);
        GLES20.glBindAttribLocation(p, 0, "aPos");
        GLES20.glBindAttribLocation(p, 1, "aOne");
        GLES20.glBindAttribLocation(p, 2, "aTwo");
        GLES20.glLinkProgram(p);
        GLES20.glDeleteShader(v);
        GLES20.glDeleteShader(f);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(GLES20.glGetProgramInfoLog(p));
        GLES20.glUseProgram(p);
        GLES20.glUniform1i(at(p, "uCamera"), 0);
        GLES20.glUniform1i(at(p, "uMask"), 1);
        GLES20.glUniform1i(at(p, "uImage"), fragment.contains("uMask") ? 2 : 0);
        return p;
    }

    private static int shader(int type, String source) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, source);
        GLES20.glCompileShader(s);
        return s;
    }

    private static int at(int program, String name) {
        return GLES20.glGetUniformLocation(program, name);
    }

    private static FloatBuffer floats(int n) {
        return ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    /** Камеру остановили. Кадры, которые ещё не отправлены, освободятся сами. */
    private void release() {
        for (Out o : buffers) {
            if (!o.busy) o.buffer.release();
        }
        buffers.clear();
        if (main != 0) {
            for (int p : new int[]{main, copy, blur, sticker}) GLES20.glDeleteProgram(p);
            GLES20.glDeleteTextures(2, new int[]{personTexture, backTexture}, 0);
            if (engine != null) engine.release();
            engine = null;
            yuv.release();
            main = 0;
        }
        failed = false;
        if (small != null) small.release();
        if (smallBlur != null) smallBlur.release();
        if (upright1 != null) {
            upright1.release();
            upright2.release();
        }
        small = smallBlur = upright1 = upright2 = null;
        uploadedBack = backLoading = 0;
        maskFailed = false;
        personReady = false;
        found = null;
        queue().postRunnable(() -> {
            if (segmenter != null) segmenter.close();
            segmenter = null;
        });
    }
}

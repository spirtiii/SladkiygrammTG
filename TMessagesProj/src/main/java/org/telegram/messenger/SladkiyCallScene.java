package org.telegram.messenger;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

/**
 * SladkiyGram: живой экран звонка. Рисунок темы дышит от голоса собеседника, от его аватарки расходятся волны и искры,
 * а снизу поднимается волна твоего голоса. Без сладкой темы волны идут поверх обычного фона Telegram.
 * Та же логика в вебе — src/sladkiy/callScene.ts: меняешь одно, меняй и другое.
 */
public class SladkiyCallScene extends View {

    public static final String KEY = "callScene";

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true);
    }

    private final SladkiyVoiceWaves.Voice me = new SladkiyVoiceWaves.Voice();
    private final SladkiyLive live = new SladkiyLive();
    private final SladkiyVoiceWaves waves; // голос собеседника
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), shade = new Paint();
    private final Path path = new Path();
    private final SladkiyThemes.Sweet theme;
    private final boolean moving;
    private final int glow;

    private Drawable picture;
    private long shownAt, last;
    private float time, trouble;
    private View avatar;
    private Shader wave;
    private int shadedHeight;

    public SladkiyCallScene(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        theme = SladkiyThemes.current();
        glow = theme == null ? Color.WHITE : glow(theme);
        moving = LiteMode.isEnabled(LiteMode.FLAG_CALLS_ANIMATIONS) && SladkiyBurst.allowed();
        waves = new SladkiyVoiceWaves(live, glow);
        if (theme != null) {
            Utilities.globalQueue.postRunnable(() -> {
                Drawable d = SladkiyThemes.picture(theme);
                AndroidUtilities.runOnUIThread(() -> show(d));
            });
        }
    }

    void show(Drawable d) {
        if (d == null) return;
        picture = d;
        shownAt = SystemClock.uptimeMillis();
        picture.setColorFilter(tone(theme));
        invalidate();
    }

    // ---------- цвета ----------

    /** Акцент посветлее: волны и искры лежат на тёмном. */
    static int glow(SladkiyThemes.Sweet s) {
        return ColorUtils.blendARGB(s.accent, Color.WHITE, s.dark ? 0.12f : 0.42f);
    }

    /**
     * Насыщенный тон темы, на котором читается белое: надписи звонка всегда белые. Светлый рисунок умножается на него,
     * поэтому остаётся ярким, а не сереет.
     */
    static int deep(SladkiyThemes.Sweet s) {
        if (s.dark) return s.bg;
        float[] hsv = new float[3];
        Color.colorToHSV(s.out2, hsv);
        hsv[1] = Math.max(0.6f, Math.min(0.82f, hsv[1]));
        hsv[2] = 0.95f;
        int c = Color.HSVToColor(hsv);
        while (hsv[2] > 0.3f && ColorUtils.calculateContrast(Color.WHITE, c) < 5) {
            hsv[2] -= 0.02f;
            c = Color.HSVToColor(hsv);
        }
        return c;
    }

    private static final float VEIL = 0.32f;

    /** Рисунок темнеет так, чтобы на нём читалось белое. */
    static ColorFilter tone(SladkiyThemes.Sweet s) {
        return s.dark ? new PorterDuffColorFilter(ColorUtils.setAlphaComponent(s.bg, (int) (255 * VEIL)), PorterDuff.Mode.SRC_ATOP)
                : new PorterDuffColorFilter(deep(s), PorterDuff.Mode.MULTIPLY);
    }

    /** Цвет круглых кнопок звонка. 0 — оставить как в Telegram. */
    public int buttons() {
        if (picture == null) return 0;
        return theme.dark ? ColorUtils.blendARGB(theme.line, glow, 0.16f) : ColorUtils.blendARGB(deep(theme), Color.WHITE, 0.17f);
    }

    /** Цвет плашек с подсказками. */
    public int chips() {
        return picture == null ? 0 : ColorUtils.blendARGB(deep(theme), Color.BLACK, 0.4f);
    }

    /** Рисунок уже закрыл собой фон Telegram. */
    public boolean covers() {
        return picture != null && SystemClock.uptimeMillis() - shownAt >= FADE;
    }

    private static final int FADE = 320;

    // ---------- события звонка ----------

    /** От кого расходятся волны. */
    public void follow(View avatar) {
        this.avatar = avatar;
    }

    public void friendSays(float level) {
        waves.voice.hear(level);
        wake();
    }

    public void meSays(float level) {
        me.hear(level);
        wake();
    }

    private void wake() {
        if (moving && !(waves.voice.silent() && me.silent())) invalidate();
    }

    /** Соединились: одна большая волна и горсть искр. */
    public void connected() {
        if (!moving) return;
        place();
        waves.ripple(1.6f);
        waves.spark(26, 1);
        invalidate();
    }

    /** Связь плохая: рисунок теплеет до оранжевого. */
    public void setTrouble(float amount) {
        if (trouble == amount) return;
        trouble = amount;
        invalidate();
    }

    // ---------- кадр ----------

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0.016f : Math.min(0.1f, (now - last) / 1000f);
        last = now;
        time += dt;
        place();
        if (moving) {
            waves.step(dt);
            me.step(dt);
        }
        int w = getWidth(), h = getHeight();
        if (picture != null) drawPicture(canvas, w, h, now);
        if (!moving) return;
        waves.drawHalo(canvas, theme == null ? 0.1f : 0.22f, 2.1f);
        waves.drawRipples(canvas, w * 0.32f, w * 0.3f);
        drawWave(canvas, w, h);
        waves.drawSparks(canvas);
        if (!waves.voice.silent() || !me.silent() || !waves.quiet() || picture != null && now - shownAt < FADE) {
            postInvalidateOnAnimation(); // в тишине двигается только живой слой, у него свой таймер пореже
        }
    }

    private void place() {
        waves.radius = dp(68);
        waves.cx = getWidth() / 2f;
        waves.cy = dp(200);
        waves.presence = 1;
        if (avatar == null || avatar.getWidth() == 0) return;
        // аватарка лежит рядом с нашим родителем, а не внутри него
        View layer = (View) getParent();
        waves.cx = avatar.getX() + avatar.getWidth() / 2f - (layer == null ? 0 : layer.getX());
        waves.cy = avatar.getY() + avatar.getHeight() / 2f - (layer == null ? 0 : layer.getY());
        waves.radius = dp(68) * avatar.getScaleX();
        waves.presence = avatar.getVisibility() == VISIBLE ? avatar.getAlpha() : 0;
    }

    private void drawPicture(Canvas canvas, int w, int h, long now) {
        int pw = picture.getIntrinsicWidth(), ph = picture.getIntrinsicHeight();
        float k = Math.max(w / (float) pw, h / (float) ph);
        int nw = (int) Math.ceil(pw * k), nh = (int) Math.ceil(ph * k);
        picture.setBounds((w - nw) / 2, (h - nh) / 2, (w - nw) / 2 + nw, (h - nh) / 2 + nh);
        picture.setAlpha((int) Math.min(255, (now - shownAt) * 255 / FADE));
        canvas.save();
        float zoom = moving ? 1.04f + 0.012f * (float) Math.sin(time * 0.35) + 0.03f * waves.voice.level : 1;
        canvas.scale(zoom, zoom, waves.cx, waves.cy);
        picture.draw(canvas);
        if (moving) live.drawBehind(this, canvas, picture, VEIL);
        canvas.restore();
        if (trouble > 0) canvas.drawColor(ColorUtils.setAlphaComponent(0xFFC24A2C, (int) (140 * trouble)));
        if (shadedHeight != h) {
            shadedHeight = h;
            int dark = ColorUtils.blendARGB(deep(theme), Color.BLACK, theme.dark ? 0 : 0.4f), soft = ColorUtils.setAlphaComponent(dark, 0);
            shade.setShader(new LinearGradient(0, 0, 0, h, new int[]{ColorUtils.setAlphaComponent(dark, 120), soft, ColorUtils.setAlphaComponent(dark, 70), ColorUtils.setAlphaComponent(dark, 190)},
                    new float[]{0, 0.2f, 0.55f, 1}, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, w, h, shade);
    }

    /** Свой голос: три слоя волны вдоль нижнего края. */
    private void drawWave(Canvas canvas, int w, int h) {
        if (me.level <= 0.01f) return;
        if (wave == null) wave = new LinearGradient(0, -dp(130), 0, 0, new int[]{glow, ColorUtils.setAlphaComponent(glow, 60)}, null, Shader.TileMode.CLAMP);
        canvas.save();
        canvas.translate(0, h);
        fill.setShader(wave);
        for (int n = 0; n < 3; n++) {
            float high = dp(18) + dp(92 - 22 * n) * me.level, swing = dp(13 - 2 * n) * (0.35f + me.level);
            path.rewind();
            path.moveTo(0, 0);
            for (int i = 0; i <= 40; i++) {
                float x = w * i / 40f;
                double s = Math.sin(i * 0.23 + time * (1.7 + 0.5 * n) + n * 2) * 0.65 + Math.sin(i * 0.41 - time * (1.2 + 0.3 * n)) * 0.35;
                path.lineTo(x, -high - swing * (float) s);
            }
            path.lineTo(w, 0);
            path.close();
            fill.setAlpha((int) (255 * (0.16f + 0.05f * n) * Math.min(1, me.level * 2.5f)));
            canvas.drawPath(path, fill);
        }
        fill.setShader(null);
        canvas.restore();
    }
}

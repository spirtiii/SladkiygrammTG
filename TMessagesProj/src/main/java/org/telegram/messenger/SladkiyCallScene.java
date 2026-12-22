package org.telegram.messenger;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.Random;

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

    /** Громкость голоса от 0 до 1. Шкала сама подстраивается: у кого-то микрофон тише. */
    static class Voice {
        float level;
        private float target, loudest = 0.3f;
        private long heardAt;

        void hear(float raw) {
            raw = Math.max(0, raw);
            loudest = Math.max(raw, Math.max(0.25f, loudest * 0.985f));
            target = raw < 0.04f ? 0 : (float) Math.pow(raw / loudest, 0.7);
            heardAt = SystemClock.uptimeMillis();
        }

        void step(float dt) {
            if (SystemClock.uptimeMillis() - heardAt > 400) target = 0; // громкость перестала приходить
            level += (target - level) * (1 - Math.exp(-(target > level ? 14 : 4) * dt));
            if (level < 0.005f && target == 0) level = 0;
        }

        boolean silent() {
            return level == 0 && target == 0;
        }
    }

    private static class Ripple {
        float age, power, turn;
    }

    private static class Spark {
        float x, y, vx, vy, age, life, size, angle, spin;
        int piece;
    }

    private static final float RIPPLE_LIFE = 2.1f;
    private static final int MOST_SPARKS = 70;

    private final Voice friend = new Voice(), me = new Voice();
    private final SladkiyLive live = new SladkiyLive();
    private final ArrayList<Ripple> ripples = new ArrayList<>();
    private final ArrayList<Spark> sparks = new ArrayList<>();
    private final Random random = new Random();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), shade = new Paint();
    private final Path path = new Path();
    private final SladkiyThemes.Sweet theme;
    private final boolean moving;
    private final int glow;

    private Drawable picture;
    private long shownAt, last;
    private float time, trouble, sinceRipple, cx, cy, radius, presence = 1;
    private View avatar;
    private Shader halo, wave;
    private float haloRadius;
    private int shadedHeight;

    public SladkiyCallScene(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        theme = SladkiyThemes.current();
        glow = theme == null ? Color.WHITE : glow(theme);
        moving = LiteMode.isEnabled(LiteMode.FLAG_CALLS_ANIMATIONS) && SladkiyBurst.allowed();
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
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
        picture.setColorFilter(theme.dark
                ? new PorterDuffColorFilter(ColorUtils.setAlphaComponent(theme.bg, (int) (255 * VEIL)), PorterDuff.Mode.SRC_ATOP)
                : new PorterDuffColorFilter(deep(theme), PorterDuff.Mode.MULTIPLY));
        invalidate();
    }

    // ---------- цвета ----------

    /** Акцент посветлее: волны и искры лежат на тёмном. */
    private static int glow(SladkiyThemes.Sweet s) {
        return ColorUtils.blendARGB(s.accent, Color.WHITE, s.dark ? 0.12f : 0.42f);
    }

    /**
     * Насыщенный тон темы, на котором читается белое: надписи звонка всегда белые. Светлый рисунок умножается на него,
     * поэтому остаётся ярким, а не сереет.
     */
    private static int deep(SladkiyThemes.Sweet s) {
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
        friend.hear(level);
        wake();
    }

    public void meSays(float level) {
        me.hear(level);
        wake();
    }

    private void wake() {
        if (moving && !(friend.silent() && me.silent())) invalidate();
    }

    /** Соединились: одна большая волна и горсть искр. */
    public void connected() {
        if (!moving) return;
        place();
        ripple(1.6f);
        spark(26, 1);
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
        if (moving) step(dt);
        int w = getWidth(), h = getHeight();
        if (picture != null) drawPicture(canvas, w, h, now);
        if (!moving) return;
        drawHalo(canvas);
        drawRipples(canvas, w);
        drawWave(canvas, w, h);
        drawSparks(canvas);
        if (!friend.silent() || !me.silent() || !ripples.isEmpty() || !sparks.isEmpty() || picture != null && now - shownAt < FADE) {
            postInvalidateOnAnimation(); // в тишине двигается только живой слой, у него свой таймер пореже
        }
    }

    private void place() {
        radius = dp(68);
        cx = getWidth() / 2f;
        cy = dp(200);
        presence = 1;
        if (avatar == null || avatar.getWidth() == 0) return;
        // аватарка лежит рядом с нашим родителем, а не внутри него
        View layer = (View) getParent();
        cx = avatar.getX() + avatar.getWidth() / 2f - (layer == null ? 0 : layer.getX());
        cy = avatar.getY() + avatar.getHeight() / 2f - (layer == null ? 0 : layer.getY());
        radius = dp(68) * avatar.getScaleX();
        presence = avatar.getVisibility() == VISIBLE ? avatar.getAlpha() : 0;
    }

    private void step(float dt) {
        float before = friend.level;
        friend.step(dt);
        me.step(dt);
        sinceRipple += dt;
        // громче и чаще: волна уходит на каждом слоге, но не сплошной стеной
        if (friend.level > 0.22f && sinceRipple > 0.62f - 0.3f * friend.level) ripple(friend.level);
        if (friend.level > 0.35f && friend.level > before) spark(1 + (int) (3 * friend.level * random.nextFloat()), friend.level);
        for (int i = ripples.size() - 1; i >= 0; i--) {
            if ((ripples.get(i).age += dt / RIPPLE_LIFE) >= 1) ripples.remove(i);
        }
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            if ((s.age += dt / s.life) >= 1) {
                sparks.remove(i);
                continue;
            }
            s.vx *= 1 - 1.1f * dt;
            s.vy = s.vy * (1 - 1.1f * dt) + dp(20) * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.angle += s.spin * dt;
        }
    }

    private void ripple(float power) {
        Ripple r = new Ripple();
        r.power = power;
        r.turn = random.nextFloat() * 6.28f;
        ripples.add(r);
        sinceRipple = 0;
    }

    private void spark(int count, float power) {
        for (int i = 0; i < count && sparks.size() < MOST_SPARKS; i++) {
            Spark s = new Spark();
            double a = Math.PI * (0.78 + 1.44 * random.nextFloat()); // вбок и вверх: под аватаркой имя
            float speed = dp(70 + 150 * power * random.nextFloat());
            s.x = cx + (float) Math.cos(a) * radius * 1.08f;
            s.y = cy + (float) Math.sin(a) * radius * 1.08f;
            s.vx = (float) Math.cos(a) * speed;
            s.vy = (float) Math.sin(a) * speed - dp(18);
            s.life = 1.1f + 1.1f * random.nextFloat();
            s.size = 0.5f + random.nextFloat();
            s.angle = random.nextFloat() * 360;
            s.spin = (random.nextFloat() - 0.5f) * 240;
            s.piece = random.nextInt(3) == 0 ? random.nextInt(64) : -1; // каждая третья — украшение темы
            sparks.add(s);
        }
    }

    private void drawPicture(Canvas canvas, int w, int h, long now) {
        int pw = picture.getIntrinsicWidth(), ph = picture.getIntrinsicHeight();
        float k = Math.max(w / (float) pw, h / (float) ph);
        int nw = (int) Math.ceil(pw * k), nh = (int) Math.ceil(ph * k);
        picture.setBounds((w - nw) / 2, (h - nh) / 2, (w - nw) / 2 + nw, (h - nh) / 2 + nh);
        picture.setAlpha((int) Math.min(255, (now - shownAt) * 255 / FADE));
        canvas.save();
        float zoom = moving ? 1.04f + 0.012f * (float) Math.sin(time * 0.35) + 0.03f * friend.level : 1;
        canvas.scale(zoom, zoom, cx, cy);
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

    private void drawHalo(Canvas canvas) {
        float strength = (theme == null ? 0.1f : 0.22f) + 0.5f * friend.level;
        float r = radius * (2.1f + 0.7f * friend.level);
        if (halo == null) {
            haloRadius = dp(200);
            halo = new RadialGradient(0, 0, haloRadius, new int[]{glow, ColorUtils.setAlphaComponent(glow, 110), ColorUtils.setAlphaComponent(glow, 26), ColorUtils.setAlphaComponent(glow, 0)},
                    new float[]{0, 0.4f, 0.72f, 1}, Shader.TileMode.CLAMP);
        }
        canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(r / haloRadius, r / haloRadius);
        fill.setShader(halo);
        fill.setAlpha((int) (255 * Math.min(1, strength) * presence));
        canvas.drawCircle(0, 0, haloRadius, fill);
        fill.setShader(null);
        canvas.restore();
    }

    private void drawRipples(Canvas canvas, int w) {
        for (int i = 0; i < ripples.size(); i++) {
            Ripple r = ripples.get(i);
            float out = 1 - (1 - r.age) * (1 - r.age); // быстро отрывается, потом тает
            float size = radius * 1.05f + out * (w * 0.32f + w * 0.3f * Math.min(1, r.power));
            float bend = dp(2.5f + 7 * r.power) * (1 - 0.4f * r.age);
            path.rewind();
            for (int a = 0; a <= 72; a++) {
                double angle = a * Math.PI / 36;
                float at = size + bend * (float) (Math.sin(angle * 5 + r.turn + time * 2) * 0.6 + Math.sin(angle * 3 - r.turn - time * 1.3) * 0.4);
                float x = cx + (float) Math.cos(angle) * at, y = cy + (float) Math.sin(angle) * at;
                if (a == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
            float alpha = Math.min(1, r.age * 9) * (1 - r.age) * (1 - r.age) * Math.min(1, 0.45f + 0.5f * r.power) * presence;
            line.setColor(ColorUtils.setAlphaComponent(glow, (int) (70 * alpha)));
            line.setStrokeWidth(dpf2(12) * (1 - 0.5f * r.age));
            canvas.drawPath(path, line);
            line.setColor(ColorUtils.setAlphaComponent(glow, (int) (255 * alpha)));
            line.setStrokeWidth(dpf2(2.4f) * (1 - 0.5f * r.age));
            canvas.drawPath(path, line);
        }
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

    private void drawSparks(Canvas canvas) {
        for (int i = 0; i < sparks.size(); i++) {
            Spark s = sparks.get(i);
            float alpha = Math.min(1, s.age * 12) * (1 - s.age * s.age) * presence * Math.max(0, Math.min(1, 2.6f - (s.y - cy) / radius));
            if (alpha <= 0) continue;
            if (s.piece >= 0 && live.piece(canvas, s.piece, s.x, s.y, dp(13 + 13 * s.size), s.angle, alpha)) continue;
            float r = dpf2(1.6f) * (0.7f + s.size);
            live.light(canvas, glow, s.x, s.y, r * 5, alpha * 0.6f);
            live.light(canvas, Color.WHITE, s.x, s.y, r * 1.6f, alpha);
        }
    }
}

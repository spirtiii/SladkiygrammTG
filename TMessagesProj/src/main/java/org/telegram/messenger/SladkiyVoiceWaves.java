package org.telegram.messenger;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.Random;

/**
 * SladkiyGram: волны и искры от голоса вокруг круга. Одни и те же у аватарки в звонке и у микрофона, когда пишешь голосовое.
 * В вебе то же самое в src/sladkiy/voiceWaves.ts.
 */
public class SladkiyVoiceWaves {

    public static final String KEY = "themeVoice";

    /** Запись голосового в духе темы. */
    public static boolean recording() {
        return SladkiyFeatures.bool(KEY, true) && SladkiyThemes.hasArt() && SladkiyBurst.allowed();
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

    final Voice voice = new Voice();
    float cx, cy, radius, presence = 1;
    private final SladkiyLive live;
    private final ArrayList<Ripple> ripples = new ArrayList<>();
    private final ArrayList<Spark> sparks = new ArrayList<>();
    private final Random random = new Random();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int glow;
    private final boolean record;
    private Shader halo;
    private float haloRadius, sinceRipple, time;
    private long last;

    /** Для звонка. {@code live} уже рисует тему: искры берут мелочь у него. */
    SladkiyVoiceWaves(SladkiyLive live, int glow) {
        this(live, glow, false);
    }

    private SladkiyVoiceWaves(SladkiyLive live, int glow, boolean record) {
        this.live = live;
        this.glow = glow;
        this.record = record;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    /** Для записи голосового: фон под ними — чат, поэтому на светлой теме волны цвета акцента, а не белёсые. */
    public static SladkiyVoiceWaves forRecording() {
        SladkiyThemes.Sweet s = SladkiyThemes.current();
        return s == null ? null : new SladkiyVoiceWaves(new SladkiyLive(), s.dark ? SladkiyCallScene.glow(s) : s.accent, true);
    }

    boolean quiet() {
        return ripples.isEmpty() && sparks.isEmpty();
    }

    public void hear(float level) {
        voice.hear(level);
    }

    /** Кадр записи голосового: всё сразу, под кругом с микрофоном. */
    public void draw(View view, Canvas canvas, float cx, float cy, float radius, float presence) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 || now - last > 500 ? 0.016f : Math.min(0.1f, (now - last) / 1000f);
        last = now;
        this.cx = cx;
        this.cy = cy;
        this.radius = radius;
        this.presence = presence;
        step(dt);
        drawHalo(canvas, 0.16f, 1.5f);
        drawRipples(canvas, dp(46), dp(58));
        drawSparks(canvas);
        view.postInvalidateOnAnimation();
    }

    void step(float dt) {
        time += dt;
        float before = voice.level;
        voice.step(dt);
        sinceRipple += dt;
        // громче и чаще: волна уходит на каждом слоге, но не сплошной стеной
        if (voice.level > 0.22f && sinceRipple > 0.62f - 0.3f * voice.level) ripple(voice.level);
        if (voice.level > 0.35f && voice.level > before) spark(1 + (int) (3 * voice.level * random.nextFloat()), voice.level);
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

    void ripple(float power) {
        Ripple r = new Ripple();
        r.power = power;
        r.turn = random.nextFloat() * 6.28f;
        ripples.add(r);
        sinceRipple = 0;
    }

    void spark(int count, float power) {
        for (int i = 0; i < count && sparks.size() < MOST_SPARKS; i++) {
            Spark s = new Spark();
            // у аватарки вбок и вверх: под ней имя. Микрофон в правом нижнем углу, от него — влево и вверх
            double a = Math.PI * (record ? 0.98 + 0.66 * random.nextFloat() : 0.78 + 1.44 * random.nextFloat());
            float speed = dp((record ? 60 : 70) + 150 * power * random.nextFloat());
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

    void drawHalo(Canvas canvas, float calm, float wide) {
        float strength = calm + 0.5f * voice.level;
        float r = radius * (wide + 0.7f * voice.level);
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

    /** {@code reach} — как далеко уходит волна, {@code more} — насколько дальше громкая. */
    void drawRipples(Canvas canvas, float reach, float more) {
        for (int i = 0; i < ripples.size(); i++) {
            Ripple r = ripples.get(i);
            float out = 1 - (1 - r.age) * (1 - r.age); // быстро отрывается, потом тает
            float size = radius * 1.05f + out * (reach + more * Math.min(1, r.power));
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

    void drawSparks(Canvas canvas) {
        for (int i = 0; i < sparks.size(); i++) {
            Spark s = sparks.get(i);
            float alpha = Math.min(1, s.age * 12) * (1 - s.age * s.age) * presence * Math.max(0, Math.min(1, 2.6f - (s.y - cy) / radius));
            if (alpha <= 0) continue;
            if (s.piece >= 0) {
                if (record) {
                    SladkiyIcons.bit(canvas, s.piece, s.x, s.y, dp(13 + 9 * s.size), s.angle, alpha);
                    continue;
                }
                if (live.piece(canvas, s.piece, s.x, s.y, dp(13 + 13 * s.size), s.angle, alpha)) continue;
            }
            float r = dpf2(1.6f) * (0.7f + s.size);
            live.light(canvas, glow, s.x, s.y, r * 5, alpha * 0.6f);
            live.light(canvas, Color.WHITE, s.x, s.y, r * 1.6f, alpha);
        }
    }
}

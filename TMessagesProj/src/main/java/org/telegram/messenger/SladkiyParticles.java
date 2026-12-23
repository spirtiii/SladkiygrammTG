package org.telegram.messenger;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

/** SladkiyGram: живой фон чата — плавающие конфеты, сердечки, звёзды или пузырьки. */
public class SladkiyParticles {

    public static final String[] NAMES = {"Выключен", "🍬 Конфеты", "💜 Сердечки", "✨ Звёзды", "🫧 Пузырьки"};
    private static final String[][] EMOJI = {
            {},
            {"🍬", "🍭", "🍫", "🧁", "🍩"},
            {"💜", "💖", "💗", "🩷", "💕"},
            {"✨", "⭐", "🌟", "💫"},
            {},
    };
    private static final int COUNT = 18;

    private static class P {
        float x, y, speed, size, phase, sway;
        String emoji;
    }

    private static final ArrayList<P> particles = new ArrayList<>();
    private static final Random random = new Random();
    private static final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint bubblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static int currentKind = -1;
    private static long lastTime;

    public static int kind() {
        return ApplicationLoader.applicationContext == null ? 0 :
                ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", 0).getInt("particles", 0);
    }

    private static int sgVersion = -1, sgCount = COUNT;
    private static float sgSpeed = 1f;

    public static void setKind(int k) {
        ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", 0).edit().putInt("particles", k).apply();
    }

    private static void spawn(P p, int w, int h, boolean anywhere) {
        String[] set = EMOJI[currentKind];
        p.emoji = set.length == 0 ? null : set[random.nextInt(set.length)];
        p.size = AndroidUtilities.dp(14 + random.nextInt(14));
        p.x = random.nextFloat() * w;
        p.y = anywhere ? random.nextFloat() * h : h + p.size;
        p.speed = AndroidUtilities.dp(18 + random.nextInt(26));
        p.phase = random.nextFloat() * 6.28f;
        p.sway = AndroidUtilities.dp(6 + random.nextInt(14));
    }

    public static void draw(View parent, Canvas canvas) {
        int k = kind();
        if (k <= 0 || k >= NAMES.length || parent == null || !SladkiyBurst.allowed()) return;
        int w = parent.getMeasuredWidth(), h = parent.getMeasuredHeight();
        if (w <= 0 || h <= 0) return;
        long now = SystemClock.elapsedRealtime();
        if (k != currentKind || sgVersion != SladkiyCustom.cacheVersion) {
            currentKind = k;
            sgVersion = SladkiyCustom.cacheVersion;
            sgCount = SladkiyCustom.particleCount();
            sgSpeed = SladkiyCustom.particleSpeed();
            particles.clear();
            for (int i = 0; i < sgCount; i++) {
                P p = new P();
                spawn(p, w, h, true);
                particles.add(p);
            }
            lastTime = now;
        }
        float dt = Math.min(0.05f, (now - lastTime) / 1000f);
        lastTime = now;
        float t = now / 1000f;
        for (P p : particles) {
            p.y -= p.speed * dt * sgSpeed;
            if (p.y < -p.size * 2) spawn(p, w, h, false);
            float x = p.x + (float) Math.sin(t * 0.8f + p.phase) * p.sway;
            if (p.emoji != null) {
                textPaint.setTextSize(p.size);
                textPaint.setAlpha(150);
                canvas.drawText(p.emoji, x, p.y, textPaint);
            } else {
                bubblePaint.setStyle(Paint.Style.STROKE);
                bubblePaint.setStrokeWidth(AndroidUtilities.dp(1.5f));
                bubblePaint.setColor(0x66FFFFFF);
                canvas.drawCircle(x, p.y, p.size / 2.5f, bubblePaint);
                bubblePaint.setStyle(Paint.Style.FILL);
                bubblePaint.setColor(0x22FFFFFF);
                canvas.drawCircle(x, p.y, p.size / 2.5f, bubblePaint);
            }
        }
        parent.invalidate();
    }
}

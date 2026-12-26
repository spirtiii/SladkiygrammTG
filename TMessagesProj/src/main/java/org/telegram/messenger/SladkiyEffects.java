package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Random;

/** SladkiyGram: эффекты на весь экран — салют, сердечки, конфетти, снег. Поверх окна, сами исчезают. */
public class SladkiyEffects extends View {

    public static final int FIREWORKS = 1, HEARTS = 2, CONFETTI = 3, SNOW = 4;
    private static final long DURATION = 3200;

    private static class P {
        float x, y, vx, vy, size, rot, vr, life, delay;
        int color;
        String emoji;
    }

    private final ArrayList<P> parts = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private final int kind;
    private long start, last;

    private static final int[] COLORS = {0xFFFF4FA3, 0xFFFFD452, 0xFF4ADE80, 0xFF4A9BFF, 0xFFB57BFF, 0xFFFF7043, 0xFF26C6DA};
    private static final String[] HEART_EMOJI = {"❤️", "💖", "💕", "💗", "💜", "🩷"};

    public static void play(Activity activity, int kind) {
        if (activity == null || activity.getWindow() == null || LiteMode.isPowerSaverApplied()) return;
        if (kind == CONFETTI) {
            try {
                if (org.telegram.ui.LaunchActivity.instance != null && org.telegram.ui.LaunchActivity.instance.getFireworksOverlay() != null) {
                    org.telegram.ui.LaunchActivity.instance.getFireworksOverlay().start();
                    return;
                }
            } catch (Exception ignore) {
            }
            kind = FIREWORKS;
        }
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        SladkiyEffects v = new SladkiyEffects(activity, kind);
        decor.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private SladkiyEffects(Context context, int kind) {
        super(context);
        this.kind = kind;
        setClickable(false);
        setFocusable(false);
        text.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (parts.isEmpty() && w > 0 && h > 0) spawn(w, h);
    }

    private void spawn(int w, int h) {
        float dp = AndroidUtilities.density;
        if (kind == HEARTS) {
            for (int i = 0; i < 28; i++) {
                P p = new P();
                p.x = rnd.nextFloat() * w;
                p.y = h + rnd.nextFloat() * h * 0.3f;
                p.vx = (rnd.nextFloat() - 0.5f) * 40 * dp;
                p.vy = -(160 + rnd.nextFloat() * 200) * dp;
                p.size = (22 + rnd.nextFloat() * 22) * dp;
                p.vr = (rnd.nextFloat() - 0.5f) * 60;
                p.delay = rnd.nextFloat() * 1.2f;
                p.emoji = HEART_EMOJI[rnd.nextInt(HEART_EMOJI.length)];
                parts.add(p);
            }
        } else if (kind == SNOW) {
            for (int i = 0; i < 60; i++) {
                P p = new P();
                p.x = rnd.nextFloat() * w;
                p.y = -rnd.nextFloat() * h * 0.5f;
                p.vx = (rnd.nextFloat() - 0.5f) * 30 * dp;
                p.vy = (60 + rnd.nextFloat() * 90) * dp;
                p.size = (10 + rnd.nextFloat() * 14) * dp;
                p.emoji = "❄️";
                p.vr = (rnd.nextFloat() - 0.5f) * 90;
                parts.add(p);
            }
        } else { // салют: несколько вспышек в разных местах и в разное время
            for (int b = 0; b < 6; b++) {
                float cx = w * (0.15f + rnd.nextFloat() * 0.7f);
                float cy = h * (0.15f + rnd.nextFloat() * 0.45f);
                float delay = b * 0.35f;
                int color = COLORS[rnd.nextInt(COLORS.length)];
                for (int i = 0; i < 46; i++) {
                    P p = new P();
                    double ang = Math.PI * 2 * i / 46 + rnd.nextFloat() * 0.1;
                    float sp = (120 + rnd.nextFloat() * 160) * dp;
                    p.x = cx;
                    p.y = cy;
                    p.vx = (float) Math.cos(ang) * sp;
                    p.vy = (float) Math.sin(ang) * sp;
                    p.size = (2.2f + rnd.nextFloat() * 2f) * dp;
                    p.color = rnd.nextInt(4) == 0 ? 0xFFFFFFFF : color;
                    p.delay = delay;
                    parts.add(p);
                }
            }
        }
        start = last = System.currentTimeMillis();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        float t = (now - start) / 1000f;
        float fade = Math.max(0f, Math.min(1f, (DURATION / 1000f - t) / 0.6f));
        float dp = AndroidUtilities.density;
        for (P p : parts) {
            if (t < p.delay) continue;
            p.life += dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.rot += p.vr * dt;
            if (kind == FIREWORKS) {
                p.vy += 90 * dp * dt; // гравитация
                p.vx *= 0.985f;
                p.vy *= 0.985f;
                float a = Math.max(0f, 1f - p.life / 1.6f) * fade;
                if (a <= 0) continue;
                paint.setColor(p.color);
                paint.setAlpha((int) (255 * a));
                canvas.drawCircle(p.x, p.y, p.size, paint);
            } else {
                if (kind == HEARTS) p.vx += (float) Math.sin(p.life * 3 + p.size) * 8 * dp * dt;
                text.setTextSize(p.size);
                text.setAlpha((int) (255 * fade));
                canvas.save();
                canvas.rotate(p.rot, p.x, p.y);
                canvas.drawText(p.emoji, p.x, p.y, text);
                canvas.restore();
            }
        }
        if (now - start < DURATION) {
            invalidate();
        } else {
            // убирать себя прямо во время рисования нельзя: если сверху лежит ещё один слой, окно падает
            post(() -> {
                if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
            });
        }
    }
}

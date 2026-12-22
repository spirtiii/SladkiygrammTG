package org.telegram.messenger;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.Random;

/** SladkiyGram: маленький взрыв конфет, сердечек или искр — из кнопки отправки и на заставке. */
public class SladkiyBurst extends View {

    public static final String KEY = "sendFx";
    public static final String[] NAMES = {"Выключено", "Конфеты", "Сердечки", "Искры"};
    public static final int CANDY = 1, HEARTS = 2, SPARKS = 3;
    /** С новогодней темой вместо конфет. */
    private static final int MANDARIN = 4, SNOWFLAKE = 5;

    private static final int[] COLORS = {0xFFFF4FA3, 0xFFFFD452, 0xFF4ADE80, 0xFF4A9BFF, 0xFFB57BFF, 0xFFFF7043};
    private static final int[] PINKS = {0xFFFF4FA3, 0xFFFF7EB3, 0xFFE53970, 0xFFB57BFF};
    private static final int MAX_AT_ONCE = 3;
    private static int live;

    private final int kind, count;
    private final float[] vx, vy, size, spin, life;
    private final int[] color;
    private final float cx, cy, ring;
    private final float[] dx, dy;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wings = new Path(), heart = new Path(), leaf = new Path(), flake = new Path();
    private final int[] shape;
    private long start;
    private boolean counted;

    public static int kind() {
        return Math.max(0, Math.min(NAMES.length - 1, SladkiyFeatures.integer(KEY, CANDY)));
    }

    /** Анимации не выключены в системе и не включён режим экономии. */
    public static boolean allowed() {
        return (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()) && !LiteMode.isPowerSaverApplied();
    }

    /** Сообщение отправлено: взрыв из кнопки. */
    public static void onSend(View button) {
        if (kind() != 0) from(button, kind());
    }

    public static void from(View anchor, int kind) {
        if (anchor == null || kind == 0 || live >= MAX_AT_ONCE || !anchor.isAttachedToWindow() || !allowed()) return;
        Activity activity = AndroidUtilities.findActivity(anchor.getContext());
        if (activity == null || activity.getWindow() == null) return;
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        int[] a = new int[2], d = new int[2];
        anchor.getLocationInWindow(a);
        decor.getLocationInWindow(d);
        add(decor, a[0] - d[0] + anchor.getWidth() / 2f, a[1] - d[1] + anchor.getHeight() / 2f, kind, 12, 0);
    }

    /** @param ring 0 — веером вверх из точки, больше 0 — во все стороны от круга такого радиуса. */
    public static void add(ViewGroup parent, float x, float y, int kind, int count, float ring) {
        parent.addView(new SladkiyBurst(parent.getContext(), x, y, kind, count, ring),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private SladkiyBurst(Context context, float x, float y, int kind, int count, float ring) {
        super(context);
        this.kind = kind;
        this.count = count;
        this.ring = ring;
        boolean around = ring > 0;
        cx = x;
        cy = y;
        vx = new float[count];
        vy = new float[count];
        dx = new float[count];
        dy = new float[count];
        size = new float[count];
        spin = new float[count];
        life = new float[count];
        color = new int[count];
        shape = new int[count];
        boolean newYear = kind == CANDY && SladkiyThemes.isNewYear();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        Random rnd = new Random();
        float dp = AndroidUtilities.density;
        for (int i = 0; i < count; i++) {
            float place = (i + rnd.nextFloat() * 0.8f) / count;
            double angle = around ? Math.PI * 2 * place : -Math.PI * (0.12 + 0.76 * place);
            float speed = (around ? 260 + rnd.nextFloat() * 260 : 210 + rnd.nextFloat() * 190) * dp;
            dx[i] = (float) Math.cos(angle);
            dy[i] = (float) Math.sin(angle);
            vx[i] = dx[i] * speed;
            vy[i] = dy[i] * speed;
            size[i] = (kind == SPARKS ? 1.8f + rnd.nextFloat() * 2f : 5f + rnd.nextFloat() * 3.5f) * dp;
            spin[i] = (rnd.nextFloat() - 0.5f) * 540;
            life[i] = 0.65f + rnd.nextFloat() * 0.3f;
            int[] palette = kind == HEARTS ? PINKS : COLORS;
            color[i] = palette[rnd.nextInt(palette.length)];
            shape[i] = !newYear ? kind : i % 2 == 0 ? MANDARIN : SNOWFLAKE;
        }
        // фигуры в долях радиуса, центр в нуле
        wings.moveTo(0.75f, 0);
        wings.lineTo(1.95f, -0.8f);
        wings.lineTo(1.95f, 0.8f);
        wings.close();
        wings.moveTo(-0.75f, 0);
        wings.lineTo(-1.95f, -0.8f);
        wings.lineTo(-1.95f, 0.8f);
        wings.close();
        leaf.moveTo(0, -0.9f);
        leaf.quadTo(0.25f, -1.75f, 1.2f, -1.6f);
        leaf.quadTo(0.95f, -0.85f, 0, -0.9f);
        leaf.close();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * i / 3;
            float s = (float) Math.sin(a), c = (float) Math.cos(a);
            flake.moveTo(0, 0);
            flake.lineTo(1.3f * s, -1.3f * c);
            flake.moveTo(1.12f * s - 0.35f * c, -1.12f * c - 0.35f * s);
            flake.lineTo(0.78f * s, -0.78f * c);
            flake.lineTo(1.12f * s + 0.35f * c, -1.12f * c + 0.35f * s);
        }
        heart.moveTo(0, 1.05f);
        heart.cubicTo(-1.9f, -0.15f, -1.05f, -1.5f, 0, -0.55f);
        heart.cubicTo(1.05f, -1.5f, 1.9f, -0.15f, 0, 1.05f);
        heart.close();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!counted) {
            counted = true;
            live++;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (counted) {
            counted = false;
            live--;
        }
    }

    private void fill(int color, int alpha) {
        paint.setColor(color);
        paint.setAlpha(alpha);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = android.os.SystemClock.uptimeMillis();
        if (start == 0) start = now;
        float t = (now - start) / 1000f;
        float gravity = 620 * AndroidUtilities.density;
        boolean alive = false;
        for (int i = 0; i < count; i++) {
            float k = t / life[i];
            if (k >= 1f) continue;
            alive = true;
            float grow = Math.min(1f, k / 0.15f);
            float x = cx + dx[i] * ring + vx[i] * t, y = cy + dy[i] * ring + vy[i] * t + gravity * t * t / 2f;
            int alpha = (int) (255 * Math.min(1f, (1f - k) / 0.35f));
            paint.setColor(color[i]);
            paint.setAlpha(alpha);
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(spin[i] * t);
            canvas.scale(size[i] * grow, size[i] * grow);
            if (kind == HEARTS) {
                canvas.drawPath(heart, paint);
            } else if (shape[i] == MANDARIN) {
                fill(0xFFFF9326, alpha);
                canvas.drawOval(-1.15f, -1.02f, 1.15f, 1.02f, paint);
                fill(0xFFFFC36B, alpha);
                canvas.drawCircle(-0.42f, -0.36f, 0.22f, paint);
                fill(0xFF4FA64A, alpha);
                canvas.drawPath(leaf, paint);
            } else if (shape[i] == SNOWFLAKE) {
                fill(0xFFEAF7FF, alpha);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(0.2f);
                canvas.drawPath(flake, paint);
                paint.setStyle(Paint.Style.FILL);
            } else {
                canvas.drawCircle(0, 0, 1f, paint);
                if (kind == CANDY) {
                    canvas.drawPath(wings, paint);
                    paint.setColor(0xFFFFFFFF);
                    paint.setAlpha(alpha * 3 / 5);
                    paint.setStrokeWidth(0.3f);
                    canvas.drawLine(-0.45f, -0.55f, 0.45f, 0.55f, paint);
                }
            }
            canvas.restore();
        }
        if (alive) {
            postInvalidateOnAnimation();
        } else {
            post(() -> {
                if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
            });
        }
    }
}

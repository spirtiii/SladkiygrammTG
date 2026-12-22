package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.widget.FrameLayout;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyBurst;
import org.telegram.messenger.SladkiyCandy;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiySplashColors;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

/**
 * SladkiyGram: заставка при холодном запуске (выключается в «Анимациях»).
 * На Android 12+ конфету сначала собирает системная заставка (sg_splash_icon), эта подхватывает её на том же месте:
 * прыжок, волна в цвет темы, название — и экран сжимается в круг, открывая чаты. Нажатие пропускает.
 */
final class SladkiySplash extends FrameLayout {
    static final String KEY = "splash";

    private static final int HOLD = 800, LEAVE = 260; // мс от начала прыжка до ухода и сам уход
    private static final float RADIUS = 44, JUMP = 64; // dp, радиус как в sg_splash_icon
    private static final String NAME = "SladkiyGram";

    private static boolean shown;
    private static SladkiySplash current;
    private static final ArrayList<Runnable> waiting = new ArrayList<>();

    static void show(Activity activity) {
        if (shown) return;
        shown = true;
        if (!SladkiyFeatures.bool(KEY, true) || !SladkiyBurst.allowed()) return;
        SladkiySplash splash = new SladkiySplash(activity);
        current = splash;
        activity.addContentView(splash, new ViewGroup.LayoutParams(-1, -1));
        if (Build.VERSION.SDK_INT >= 31) {
            splash.takeOver(activity);
            splash.postDelayed(() -> splash.begin(false), 400); // системной заставки может не быть
        } else {
            splash.begin(false);
        }
        splash.postDelayed(splash::leave, 3000); // телефон очень занят: дольше не держим
    }

    /** Заставка ещё закрывает экран. */
    static boolean covers() {
        return current != null && !current.leaving;
    }

    /** Выполнить, когда заставка начнёт уходить. */
    static void whenLeaving(Runnable r) {
        waiting.add(r);
    }

    private final SladkiyCandy candy = new SladkiyCandy();
    private final Paint back = new Paint(), wave = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private float cx, cy, radius = dp(RADIUS);
    private boolean started, landed, leaving, placed;
    private float ms; // до ASSEMBLE — сборка, дальше прыжок
    private long last;
    private int[] colors; // цвета темы, известны к началу прыжка
    private int iconStripe;

    private SladkiySplash(Activity activity) {
        super(activity);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int[] start = SladkiySplashColors.shown(activity); // те же цвета, что у системной заставки
        back.setColor(start[0]);
        candy.stripe = iconStripe = start[1];
        text.setColor(0xFFFFFFFF);
        text.setTypeface(AndroidUtilities.bold());
        text.setTextSize(dp(28));
        setOnClickListener(v -> leave());
    }

    @androidx.annotation.RequiresApi(31)
    private void takeOver(Activity activity) {
        activity.getSplashScreen().setOnExitAnimationListener(system -> {
            long wait = 0;
            if (system.getIconAnimationStart() != null && system.getIconAnimationDuration() != null) {
                long passed = System.currentTimeMillis() - system.getIconAnimationStart().toEpochMilli();
                wait = Math.max(0, Math.min(600, system.getIconAnimationDuration().toMillis() - passed));
            }
            // не View.postDelayed: если наш экран уже убран, системную заставку всё равно надо снять
            AndroidUtilities.runOnUIThread(() -> {
                View icon = system.getIconView();
                boolean ready = icon != null && icon.getWidth() > 0;
                if (ready && !leaving && isAttachedToWindow()) {
                    int[] a = new int[2], b = new int[2];
                    icon.getLocationInWindow(a);
                    getLocationInWindow(b);
                    cx = a[0] - b[0] + icon.getWidth() / 2f;
                    cy = a[1] - b[1] + icon.getHeight() / 2f;
                    float scale = icon.getWidth() / (float) dp(192); // видимая часть значка без подложки
                    if (scale > 0.5f && scale < 2f) radius = dp(RADIUS) * scale;
                    placed = true;
                    started = false;
                    begin(true);
                }
                system.remove();
            }, wait);
        });
    }

    private void begin(boolean assembled) {
        if (started || leaving) return;
        started = true;
        landed = false;
        ms = assembled ? SladkiyCandy.ASSEMBLE : 0;
        last = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (!placed) {
            cx = w / 2f;
            cy = h / 2f;
        }
        colors = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), back);
        if (!started) return;
        long now = SystemClock.uptimeMillis();
        // при запуске кадры пропадают: не перескакиваем, а чуть растягиваем
        ms += Math.min(34, now - last);
        last = now;

        float m = ms - SladkiyCandy.ASSEMBLE, land = SladkiyCandy.LAND, far = far();
        if (m < 0) candy.assemble(ms);
        else candy.jump(m);
        if (m >= 0) {
            if (colors == null) {
                colors = SladkiyCandy.palette(Theme.getColor(Theme.key_featuredStickers_addButton));
                wave.setShader(SladkiyCandy.gradient(getWidth(), getHeight(), colors[0], colors[1]));
            }
            // системная заставка могла остаться в цвете прошлой темы: полоски перекрашиваются в полёте
            candy.stripe = ColorUtils.blendARGB(iconStripe, colors[2], SladkiyCandy.part(m, 90, land));
        }

        if (m > land - 20) {
            wave.setAlpha(115);
            canvas.drawCircle(cx, cy, far * SladkiyCandy.easeOut(SladkiyCandy.part(m, land - 20, land + 380)), wave);
            wave.setAlpha(255);
            if (m > land + 50) canvas.drawCircle(cx, cy, far * SladkiyCandy.easeOut(SladkiyCandy.part(m, land + 50, land + 430)), wave);
        }
        candy.draw(canvas, cx, cy, radius, dp(JUMP));
        drawName(canvas, m - land - 20);

        if (!landed && m >= land) {
            landed = true;
            post(() -> {
                if (!leaving) SladkiyBurst.add(this, cx, cy, SladkiyBurst.CANDY, 18, radius * 1.5f);
            });
        }
        if (m >= HOLD && !leaving) post(this::leave);
        if (m < HOLD + LEAVE) postInvalidateOnAnimation();
    }

    private void drawName(Canvas canvas, float t) {
        if (t <= 0) return;
        float x = cx - text.measureText(NAME) / 2f, y = cy + radius * 1.55f + dp(62);
        for (int i = 0; i < NAME.length(); i++) {
            float p = SladkiyCandy.part(t, i * 16, 220 + i * 16);
            if (p > 0) {
                text.setAlpha((int) (255 * Math.min(1f, p * 2f)));
                canvas.drawText(NAME, i, i + 1, x, y + dp(22) * (1f - SladkiyCandy.overshoot(p, 1.8f)), text);
            }
            x += text.measureText(NAME, i, i + 1);
        }
    }

    private float far() {
        return (float) Math.hypot(Math.max(cx, getWidth() - cx), Math.max(cy, getHeight() - cy));
    }

    /** Сжаться в круг вокруг конфеты: под ним уже список чатов. */
    private void leave() {
        if (leaving) return;
        leaving = true;
        runWaiting();
        if (!isAttachedToWindow() || getWidth() == 0) {
            remove();
            return;
        }
        Animator hide = ViewAnimationUtils.createCircularReveal(this, (int) cx, (int) cy, far(), 0);
        hide.setDuration(LEAVE);
        hide.setInterpolator(new AccelerateInterpolator(1.2f));
        hide.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                remove();
            }
        });
        hide.start();
    }

    private void remove() {
        setVisibility(GONE);
        post(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
        });
        if (current == this) current = null;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        leaving = true;
        if (current == this) current = null;
        runWaiting();
    }

    private static void runWaiting() {
        ArrayList<Runnable> now = new ArrayList<>(waiting);
        waiting.clear();
        for (Runnable r : now) r.run();
    }
}

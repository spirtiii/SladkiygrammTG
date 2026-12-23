package org.telegram.messenger;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import org.telegram.ui.Components.CubicBezierInterpolator;

/**
 * SladkiyGram: экран блокировки в духе темы. Живой рисунок на весь экран, а цифры лежат на кнопках из её материала и вдавливаются.
 * Только вид: код, отпечаток и «Двойное дно» проверяет сам PasscodeView.
 */
public class SladkiyLock {

    public static final String KEY = "themeLock";

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true);
    }

    /** @return null — тема не сладкая или выключено, экран остаётся как в Telegram */
    public static SladkiyLock create() {
        SladkiyThemes.Sweet theme = enabled() ? SladkiyThemes.current() : null;
        Drawable picture = theme == null ? null : SladkiyThemes.picture(theme);
        return picture == null ? null : new SladkiyLock(theme, picture);
    }

    private final Drawable picture;
    private final SladkiyLive live = new SladkiyLive();
    private final Paint shade = new Paint();
    private final int dark;
    private int shaded;

    private SladkiyLock(SladkiyThemes.Sweet theme, Drawable picture) {
        this.picture = picture;
        picture.setColorFilter(SladkiyCallScene.tone(theme));
        dark = ColorUtils.blendARGB(SladkiyCallScene.deep(theme), 0xFF000000, theme.dark ? 0 : 0.45f);
    }

    /** {@code keyboard} — сколько снизу закрыла клавиатура: рисунок от неё не сжимается. */
    public void draw(View view, Canvas canvas, int keyboard) {
        int w = view.getMeasuredWidth(), h = view.getMeasuredHeight() + keyboard, pw = picture.getIntrinsicWidth(), ph = picture.getIntrinsicHeight();
        float k = Math.max(w / (float) pw, h / (float) ph);
        int nw = (int) Math.ceil(pw * k), nh = (int) Math.ceil(ph * k);
        picture.setBounds((w - nw) / 2, (h - nh) / 2, (w - nw) / 2 + nw, (h - nh) / 2 + nh);
        picture.draw(canvas);
        live.drawBehind(view, canvas, picture, 0.32f);
        if (shaded != h) { // сверху замок и надпись, под ними потемнее
            shaded = h;
            shade.setShader(new LinearGradient(0, 0, 0, h, new int[]{ColorUtils.setAlphaComponent(dark, 170), ColorUtils.setAlphaComponent(dark, 120), ColorUtils.setAlphaComponent(dark, 40), ColorUtils.setAlphaComponent(dark, 110)},
                    new float[]{0, 0.3f, 0.6f, 1}, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, w, h, shade);
    }

    /** Предметы качаются, а под пальцем сыплется мелочь. Нажатия на цифры сюда не приходят. */
    public void touch(MotionEvent e) {
        live.touch(e, true);
    }

    /** Кнопка: светлый верх, тёмный бок и тень. От нажатия верх уходит вниз вместе с цифрой. */
    public Drawable key(ViewGroup view) {
        return new Key(view);
    }

    private static class Key extends Drawable {
        private final ViewGroup view;
        private final Paint side = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator animator;
        private float press;
        private boolean pressed;

        Key(ViewGroup view) {
            this.view = view;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            float deep = AndroidUtilities.dpf2(4), r = getBounds().width() / 2f - AndroidUtilities.dpf2(1), cx = getBounds().exactCenterX(), cy = getBounds().exactCenterY() - deep / 2;
            side.setColor(0x33000000);
            canvas.drawCircle(cx, cy + deep + AndroidUtilities.dpf2(2) * (1 - press), r, side);
            SladkiyIcons.button(canvas, cx, cy + deep, r, 1);
            side.setColor(0x66000000);
            canvas.drawCircle(cx, cy + deep, r, side);
            SladkiyIcons.button(canvas, cx, cy + deep * 0.85f * press, r, 1);
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(@NonNull int[] state) {
            boolean now = false;
            for (int s : state) now |= s == android.R.attr.state_pressed;
            if (now == pressed) return false;
            pressed = now;
            if (animator != null) animator.cancel();
            animator = ValueAnimator.ofFloat(press, now ? 1 : 0);
            animator.setDuration(now ? 70 : 260);
            animator.setInterpolator(now ? CubicBezierInterpolator.EASE_OUT : CubicBezierInterpolator.EASE_OUT_BACK);
            animator.addUpdateListener(a -> {
                press = (float) a.getAnimatedValue();
                for (int i = 0; i < view.getChildCount(); i++) view.getChildAt(i).setTranslationY(shift());
                invalidateSelf();
            });
            animator.start();
            return true;
        }

        private float shift() {
            return AndroidUtilities.dpf2(4) * (0.85f * press - 0.5f);
        }

        @Override
        protected void onBoundsChange(@NonNull android.graphics.Rect bounds) {
            for (int i = 0; i < view.getChildCount(); i++) view.getChildAt(i).setTranslationY(shift()); // цифра стоит посреди верха
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}

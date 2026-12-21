package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.SladkiyBurst;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram: живой пример анимаций в настройках. Нажатие повторяет показ. */
public class SladkiyAnimPreview extends FrameLayout {

    private final Bubble in, out;
    private final Runnable showOut = this::showOut;

    public SladkiyAnimPreview(Context context) {
        super(context);
        setClipChildren(true);
        in = new Bubble(context, "Привет! Как тебе?", false);
        out = new Bubble(context, "Красота", true);
        addView(in, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 38, Gravity.LEFT | Gravity.TOP, 16, 18, 16, 0));
        addView(out, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 38, Gravity.RIGHT | Gravity.BOTTOM, 16, 0, 16, 18));
        // точка, из которой летят конфеты: хвостик своего пузыря
        addView(out.tail, LayoutHelper.createFrame(1, 1, Gravity.RIGHT | Gravity.BOTTOM, 0, 0, 24, 30));
        setContentDescription("Пример анимации. Нажми, чтобы повторить");
        setOnClickListener(v -> replay());
    }

    public void replay() {
        removeCallbacks(showOut);
        out.animate().cancel();
        SladkiyFeatures.resetAppear(out);
        out.setAlpha(0f);
        appear(in, false);
        postDelayed(showOut, 420);
    }

    private void showOut() {
        appear(out, true);
        SladkiyBurst.onSend(out.tail);
    }

    private static void appear(Bubble b, boolean mine) {
        int style = SladkiyFeatures.appearStyle();
        b.animate().setListener(null).cancel();
        SladkiyFeatures.resetAppear(b);
        if (style == 0) { // обычное появление Telegram: снизу
            b.setTranslationY(dp(40));
            b.setAlpha(0f);
            b.animate().translationY(0).alpha(1f).setDuration(250).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
            return;
        }
        SladkiyFeatures.prepareAppear(b, style, mine);
        SladkiyFeatures.runAppear(b.animate(), style).setDuration(SladkiyFeatures.appearDuration(style))
                .setInterpolator(SladkiyFeatures.appearInterpolator(style, CubicBezierInterpolator.DEFAULT)).start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(showOut);
        for (Bubble b : new Bubble[]{in, out}) {
            b.animate().cancel();
            SladkiyFeatures.resetAppear(b);
        }
    }

    private static class Bubble extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final String label;
        private final boolean mine;
        final View tail;

        Bubble(Context context, String label, boolean mine) {
            super(context);
            this.label = label;
            this.mine = mine;
            tail = new View(context);
            text.setTextSize(dp(16));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension((int) Math.ceil(text.measureText(label)) + dp(28), dp(38));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            // в чужом пузыре фон темы, чтобы его было видно на белой карточке
            fill.setColor(Theme.getColor(mine ? Theme.key_featuredStickers_addButton : Theme.key_windowBackgroundGray));
            text.setColor(Theme.getColor(mine ? Theme.key_featuredStickers_buttonText : Theme.key_windowBackgroundWhiteBlackText));
            rect.set(0, 0, getWidth(), getHeight());
            canvas.drawRoundRect(rect, dp(19), dp(19), fill);
            canvas.drawText(label, dp(14), getHeight() / 2f - (text.ascent() + text.descent()) / 2f, text);
        }
    }
}

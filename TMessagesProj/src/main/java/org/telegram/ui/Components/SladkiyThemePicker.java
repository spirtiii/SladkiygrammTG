package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyThemes;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram: выбор сладкой темы. Каждая карточка показывает рисунок темы и её пузыри. */
public class SladkiyThemePicker extends LinearLayout {

    private static final int COLUMNS = 5;
    private static final int CARD = 92, CELL = CARD + 41;
    public static final int HEIGHT = CELL * (1 + (SladkiyThemes.ALL.length - 1 + COLUMNS - 1) / COLUMNS) + 16;

    private Runnable onPick;

    public SladkiyThemePicker(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout row = null;
        for (SladkiyThemes.Sweet theme : SladkiyThemes.ALL) {
            // сезонная тема занимает весь ряд, остальные по пять
            if (row == null || row.getChildCount() == COLUMNS || row.getChildAt(0).getTag() == SladkiyThemes.NEW_YEAR) {
                row = new LinearLayout(context);
                addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, CELL));
            }
            Card card = new Card(context, theme);
            card.setTag(theme);
            row.addView(card, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        }
        while (row != null && row.getChildCount() > 1 && row.getChildCount() < COLUMNS) { // неполный ряд не растягиваем
            View gap = new View(context);
            row.addView(gap, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        }
    }

    public void setOnPick(Runnable onPick) {
        this.onPick = onPick;
    }

    /** Перерисовать: сменились цвета или выбранная тема. */
    public void refresh() {
        for (int i = 0; i < getChildCount(); i++) {
            LinearLayout row = (LinearLayout) getChildAt(i);
            for (int j = 0; j < row.getChildCount(); j++) row.getChildAt(j).invalidate();
        }
    }

    /** Подпись под карточкой: длинная делится по пробелу на две строки, если и так не влезает — мельчает. */
    static void title(Canvas canvas, String text, float x, float y, float max, TextPaint paint) {
        paint.setTextSize(dp(12));
        int first = text.indexOf(' '); // «Замок в облаках»: предлог остаётся со вторым словом
        if (paint.measureText(text) <= max || first < 0) {
            fit(canvas, text, x, y, max, paint);
            return;
        }
        fit(canvas, text.substring(0, first), x, y - dp(1), max, paint);
        fit(canvas, text.substring(first + 1), x, y + dp(12), max, paint);
    }

    private static void fit(Canvas canvas, String text, float x, float y, float max, TextPaint paint) {
        paint.setTextSize(dp(12));
        float width = paint.measureText(text);
        if (width > max) paint.setTextSize(dp(12) * max / width);
        canvas.drawText(text, x, y, paint);
    }

    private class Card extends View {
        private final SladkiyThemes.Sweet theme;
        private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mine = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private Bitmap bitmap;

        Card(Context context, SladkiyThemes.Sweet theme) {
            super(context);
            this.theme = theme;
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(dp(2));
            label.setTextAlign(Paint.Align.CENTER);
            label.setTypeface(AndroidUtilities.bold());
            setContentDescription("Тема «" + theme.name + "»");
            StateListAnimator press = new StateListAnimator();
            press.addState(new int[]{android.R.attr.state_pressed}, scale(0.95f));
            press.addState(new int[]{}, scale(1f));
            setStateListAnimator(press);
            setOnClickListener(v -> {
                if (selected()) return;
                SladkiyThemes.apply(theme, this);
                refresh();
                if (onPick != null) onPick.run();
            });
            Utilities.globalQueue.postRunnable(() -> {
                Bitmap b = SladkiyThemes.card(theme);
                AndroidUtilities.runOnUIThread(() -> {
                    bitmap = b;
                    shade();
                    invalidate();
                });
            });
        }

        private ObjectAnimator scale(float to) {
            return ObjectAnimator.ofPropertyValuesHolder(this, PropertyValuesHolder.ofFloat(SCALE_X, to), PropertyValuesHolder.ofFloat(SCALE_Y, to)).setDuration(120);
        }

        private boolean selected() {
            return SladkiyThemes.currentId() == theme.id;
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.RadioButton");
            info.setCheckable(true);
            info.setChecked(selected());
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            shade();
        }

        private void shade() {
            if (getWidth() == 0) return;
            rect.set(dp(5), dp(5), getWidth() - dp(5), dp(5 + CARD));
            mine.setShader(new LinearGradient(0, rect.bottom - dp(27), 0, rect.bottom - dp(10), theme.out1, theme.out2, Shader.TileMode.CLAMP));
            if (bitmap == null) return;
            BitmapShader shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            float k = Math.max(rect.width() / bitmap.getWidth(), rect.height() / bitmap.getHeight());
            m.setScale(k, k);
            m.postTranslate(rect.centerX() - bitmap.getWidth() * k / 2f, rect.centerY() - bitmap.getHeight() * k / 2f);
            shader.setLocalMatrix(m);
            art.setShader(shader);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean selected = selected();
            fill.setColor(theme.in);
            canvas.drawRoundRect(rect, dp(12), dp(12), bitmap != null ? art : fill);
            // на широкой карточке пузыри стоят посередине, между домиком и ёлкой
            float cell = Math.min(rect.width(), dp(72)), left = rect.centerX() - cell / 2 + dp(7), right = rect.centerX() + cell / 2 - dp(7), bottom = rect.bottom - dp(10);
            canvas.drawRoundRect(left, bottom - dp(38), left + cell * 0.48f, bottom - dp(21), dp(8), dp(8), fill);
            canvas.drawRoundRect(right - cell * 0.56f, bottom - dp(17), right, bottom, dp(8), dp(8), mine);
            if (selected) {
                ring.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
                canvas.drawRoundRect(rect.left - dp(3), rect.top - dp(3), rect.right + dp(3), rect.bottom + dp(3), dp(15), dp(15), ring);
            }
            label.setColor(Theme.getColor(selected ? Theme.key_windowBackgroundWhiteBlueText : Theme.key_windowBackgroundWhiteBlackText));
            title(canvas, theme.name, rect.centerX(), rect.bottom + dp(18), getWidth() - dp(4), label);
        }
    }
}

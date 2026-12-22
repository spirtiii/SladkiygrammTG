package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyRules;
import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram 7.0: одно правило — два узла «если» и «то», соединённые линией. */
public class SladkiyRuleCard extends FrameLayout {

    private static final int LEFT = 21, TEXT = 58, RIGHT = 74, TOP = 14, GAP = 18;

    private final Theme.ResourcesProvider provider;
    private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG), body = new TextPaint(Paint.ANTI_ALIAS_FLAG), small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Switch toggle;
    private String when = "", then = "", note;
    private StaticLayout whenLayout, thenLayout, noteLayout;
    private boolean on = true;

    public SladkiyRuleCard(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setWillNotDraw(false);
        label.setTextSize(dp(13));
        label.setTypeface(AndroidUtilities.bold());
        body.setTextSize(dp(15));
        small.setTextSize(dp(13));
        line.setStrokeWidth(dp(2));
        line.setStrokeCap(Paint.Cap.ROUND);
        toggle = new Switch(context, provider);
        toggle.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
        toggle.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(toggle, LayoutHelper.createFrame(37, 20, android.view.Gravity.RIGHT | android.view.Gravity.TOP, 0, 16, 21, 0));
    }

    /** toggled == null — это готовый пример, переключатель не нужен. */
    public void set(int account, SladkiyRules.Rule rule, String note, Runnable open, Runnable toggled) {
        when = SladkiyRules.describeIf(account, rule);
        then = SladkiyRules.describeThen(account, rule);
        this.note = note;
        on = rule.on || toggled == null;
        toggle.setVisibility(toggled == null ? GONE : VISIBLE);
        toggle.setChecked(rule.on, false);
        setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, provider), 2));
        setOnClickListener(v -> open.run());
        if (toggled != null) {
            // нажать можно на всю правую часть строки, а не только на сам переключатель
            setOnTouchListener((v, e) -> {
                if (e.getX() < getWidth() - dp(RIGHT) || e.getY() > dp(52)) return false;
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    toggled.run();
                    on = rule.on;
                    toggle.setChecked(rule.on, true);
                    invalidate();
                }
                return true;
            });
        }
        setContentDescription("Если: " + when + ". То: " + then + (toggled == null ? "" : rule.on ? ". Включено" : ". Выключено"));
        whenLayout = null;
        requestLayout();
        invalidate();
    }

    private StaticLayout layout(String text, TextPaint paint, int width) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, Math.max(1, width)).setLineSpacing(dp(2), 1).setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int text = width - dp(TEXT) - dp(toggle.getVisibility() == VISIBLE ? RIGHT : 21);
        if (whenLayout == null || whenLayout.getWidth() != text) {
            whenLayout = layout(when, body, text);
            thenLayout = layout(then, body, text);
            noteLayout = note == null ? null : layout(note, small, text);
        }
        int height = dp(TOP) + dp(20) + whenLayout.getHeight() + dp(GAP) + dp(20) + thenLayout.getHeight() + (noteLayout == null ? 0 : dp(8) + noteLayout.getHeight()) + dp(TOP);
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int accent = Theme.getColor(on ? Theme.key_windowBackgroundWhiteBlueHeader : Theme.key_windowBackgroundWhiteGrayText2, provider);
        label.setColor(accent);
        body.setColor(Theme.getColor(on ? Theme.key_windowBackgroundWhiteBlackText : Theme.key_windowBackgroundWhiteGrayText2, provider));
        small.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, provider));
        float x = dp(LEFT) + dp(9), y1 = dp(TOP) + dp(9);
        float second = dp(TOP) + dp(20) + whenLayout.getHeight() + dp(GAP), y2 = second + dp(9);
        line.setColor(accent);
        line.setStyle(Paint.Style.STROKE);
        canvas.drawCircle(x, y1, dp(6), line);
        canvas.drawLine(x, y1 + dp(12), x, y2 - dp(12), line);
        line.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x, y2, dp(7), line);
        canvas.drawText("Если", dp(TEXT), y1 + dp(5), label);
        canvas.drawText("То", dp(TEXT), y2 + dp(5), label);
        text(canvas, whenLayout, dp(TOP) + dp(20));
        text(canvas, thenLayout, second + dp(20));
        if (noteLayout != null) text(canvas, noteLayout, second + dp(28) + thenLayout.getHeight());
    }

    private void text(Canvas canvas, StaticLayout layout, float y) {
        canvas.save();
        canvas.translate(dp(TEXT), y);
        layout.draw(canvas);
        canvas.restore();
    }
}

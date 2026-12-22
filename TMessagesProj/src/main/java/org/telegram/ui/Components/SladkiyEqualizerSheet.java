package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyEqualizer;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram: эквалайзер. Кривую тянут пальцем, бас отдельной полоской снизу, готовые наборы над ней. */
public class SladkiyEqualizerSheet {

    /** Кривая и полоска баса. Отдельно от листа, чтобы её можно было нарисовать в проверке. */
    public static class Board extends View {
        private static final int BANDS = SladkiyEqualizer.FREQS.length;
        private final Theme.ResourcesProvider provider;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), area = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path(), under = new Path();
        private final Runnable changed;
        final float[] bands = SladkiyEqualizer.bands();
        private final float[] shown = bands.clone();
        private boolean on = SladkiyEqualizer.on();
        private float power = on ? 1 : 0;
        private int held = -1, tick;

        public Board(Context context, Theme.ResourcesProvider provider, Runnable changed) {
            super(context);
            this.provider = provider;
            this.changed = changed;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setStrokeWidth(dpf2(3));
            text.setTextAlign(Paint.Align.CENTER);
            setContentDescription("Эквалайзер, семь полос и бас");
        }

        public boolean on() {
            return on;
        }

        public void setOn(boolean value) {
            on = value;
            apply();
        }

        public void set(float[] values) {
            System.arraycopy(values, 0, bands, 0, bands.length);
            on = true;
            apply();
        }

        private void apply() {
            SladkiyEqualizer.set(on, bands);
            if (changed != null) changed.run();
            invalidate();
        }

        private float left() {
            return dp(36);
        }

        private float x(int band) {
            return left() + (getWidth() - left() - dp(28)) * band / (BANDS - 1);
        }

        private float top() {
            return dp(24);
        }

        private float bottom() {
            return getHeight() - dp(112);
        }

        private float y(float db) {
            return top() + (bottom() - top()) * (SladkiyEqualizer.RANGE - db) / (2 * SladkiyEqualizer.RANGE);
        }

        private float bassY() {
            return getHeight() - dp(32);
        }

        private static float ease(float from, float to) {
            return Math.abs(to - from) < 0.01f ? to : from + (to - from) * 0.28f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean moving = false;
            for (int i = 0; i < bands.length; i++) {
                shown[i] = i == held ? bands[i] : ease(shown[i], bands[i]);
                moving |= shown[i] != bands[i];
            }
            power = ease(power, on ? 1 : 0);
            moving |= power != (on ? 1 : 0);

            int accent = Theme.getColor(Theme.key_dialogTextBlue2, provider), gray = Theme.getColor(Theme.key_dialogTextGray3, provider), black = Theme.getColor(Theme.key_dialogTextBlack, provider);
            int live = androidx.core.graphics.ColorUtils.blendARGB(gray, accent, power);
            // сетка
            paint.setStrokeWidth(dpf2(1));
            text.setTextSize(dp(11));
            text.setColor(gray);
            for (int db = -12; db <= 12; db += 6) {
                paint.setColor(Theme.multAlpha(black, db == 0 ? 0.16f : 0.07f));
                canvas.drawLine(left(), y(db), getWidth() - dp(28), y(db), paint);
                if (db % 12 == 0) canvas.drawText(db > 0 ? "+" + db : db < 0 ? "−" + -db : "0", dp(18), y(db) + dp(4), text);
            }
            // заливка: насколько на самом деле изменится звук, вместе с басом
            under.rewind();
            float from = x(0), to = x(BANDS - 1);
            for (int i = 0; i <= 64; i++) {
                float x = from + (to - from) * i / 64f, place = (BANDS - 1) * i / 64f;
                int b = Math.min(BANDS - 2, (int) place);
                double freq = Math.exp(Math.log(SladkiyEqualizer.FREQS[b]) + (Math.log(SladkiyEqualizer.FREQS[b + 1]) - Math.log(SladkiyEqualizer.FREQS[b])) * (place - b));
                float y = y((float) Math.max(-SladkiyEqualizer.RANGE - 1, Math.min(SladkiyEqualizer.RANGE + 3, SladkiyEqualizer.response(shown, freq))));
                if (i == 0) under.moveTo(x, y);
                else under.lineTo(x, y);
            }
            under.lineTo(to, bottom());
            under.lineTo(from, bottom());
            under.close();
            area.setShader(new LinearGradient(0, top(), 0, bottom(), Theme.multAlpha(live, 0.38f), Theme.multAlpha(live, 0.02f), Shader.TileMode.CLAMP));
            canvas.drawPath(under, area);
            curve();
            line.setColor(live);
            canvas.drawPath(path, line);
            // ручки полос
            for (int i = 0; i < BANDS; i++) {
                float x = x(i), y = y(shown[i]);
                paint.setColor(Theme.multAlpha(live, 0.35f));
                canvas.drawLine(x, y(0), x, y, paint);
                paint.setColor(live);
                canvas.drawCircle(x, y, dp(i == held ? 12 : 8), paint);
                paint.setColor(Theme.getColor(Theme.key_dialogBackground, provider));
                canvas.drawCircle(x, y, dp(i == held ? 5 : 3), paint);
                text.setColor(i == held ? accent : gray);
                canvas.drawText(i == held ? sign(bands[i]) : SladkiyEqualizer.FREQ_NAMES[i], x, bottom() + dp(22), text);
            }
            // бас
            float cy = bassY(), l = dp(24), r = getWidth() - dp(24), at = l + (r - l) * shown[BANDS] / SladkiyEqualizer.RANGE;
            text.setTextSize(dp(14));
            text.setColor(black);
            text.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("Бас", l, cy - dp(18), text);
            text.setTextAlign(Paint.Align.RIGHT);
            text.setColor(gray);
            canvas.drawText(bands[BANDS] == 0 ? "обычный" : sign(bands[BANDS]) + " дБ", r, cy - dp(18), text);
            text.setTextAlign(Paint.Align.CENTER);
            paint.setColor(Theme.multAlpha(black, 0.1f));
            canvas.drawRoundRect(l, cy - dp(3), r, cy + dp(3), dp(3), dp(3), paint);
            paint.setColor(live);
            canvas.drawRoundRect(l, cy - dp(3), at, cy + dp(3), dp(3), dp(3), paint);
            canvas.drawCircle(at, cy, dp(held == BANDS ? 12 : 9), paint);
            if (moving) postInvalidateOnAnimation();
        }

        /** Плавная линия точно через ручки, без выбросов между ними. */
        private void curve() {
            path.rewind();
            path.moveTo(x(0), y(shown[0]));
            float before = tangent(0), step = (x(1) - x(0)) / 3, unit = y(1) - y(0);
            for (int i = 1; i < BANDS; i++) {
                float after = tangent(i);
                path.cubicTo(x(i - 1) + step, y(shown[i - 1]) + before * unit / 3, x(i) - step, y(shown[i]) - after * unit / 3, x(i), y(shown[i]));
                before = after;
            }
        }

        private float tangent(int i) {
            float left = i == 0 ? shown[1] - shown[0] : shown[i] - shown[i - 1], right = i == BANDS - 1 ? left : shown[i + 1] - shown[i];
            if (left * right <= 0) return 0;
            float mean = (left + right) / 2, most = 3 * Math.min(Math.abs(left), Math.abs(right));
            return Math.signum(mean) * Math.min(Math.abs(mean), most);
        }

        private static String sign(float db) {
            int v = Math.round(db);
            return v > 0 ? "+" + v : v < 0 ? "−" + -v : "0";
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    if (e.getY() > bottom() + dp(34)) held = BANDS;
                    else held = Math.max(0, Math.min(BANDS - 1, Math.round((e.getX() - left()) / (x(1) - x(0)))));
                    move(e);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    move(e);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    held = -1;
                    invalidate();
                    return true;
            }
            return false;
        }

        private void move(MotionEvent e) {
            if (held < 0) return;
            float v;
            if (held == BANDS) v = SladkiyEqualizer.RANGE * (e.getX() - dp(24)) / (getWidth() - dp(48));
            else v = SladkiyEqualizer.RANGE - 2 * SladkiyEqualizer.RANGE * (e.getY() - top()) / (bottom() - top());
            v = Math.max(held == BANDS ? 0 : -SladkiyEqualizer.RANGE, Math.min(SladkiyEqualizer.RANGE, v));
            if (Math.abs(v) < 0.7f) v = 0;
            v = Math.round(v * 2) / 2f;
            if (v == bands[held] && on) return;
            bands[held] = v;
            on = true;
            int step = Math.round(v / 3);
            if (step != tick) {
                tick = step;
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            }
            apply();
        }
    }

    /** Всё содержимое листа. */
    public static LinearLayout content(Context context, Theme.ResourcesProvider provider, Runnable changed) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(context);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText("Эквалайзер");
        title.setTypeface(AndroidUtilities.bold());
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        head.addView(title, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        Switch power = new Switch(context, provider);
        power.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_dialogBackground, Theme.key_dialogBackground);
        head.addView(power, LayoutHelper.createLinear(37, 40));
        column.addView(head, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 24, 6, 24, 4));

        LinearLayout chips = new LinearLayout(context);
        chips.setPadding(dp(20), 0, dp(20), 0);
        TextView[] names = new TextView[SladkiyEqualizer.PRESETS.length];
        Board[] board = new Board[1];
        Runnable update = () -> {
            int preset = SladkiyEqualizer.presetOf(board[0].bands), accent = Theme.getColor(Theme.key_dialogTextBlue2, provider);
            for (int i = 0; i < names.length; i++) {
                boolean now = board[0].on() && i == preset;
                GradientDrawable d = new GradientDrawable();
                d.setCornerRadius(dp(17));
                d.setColor(Theme.multAlpha(now ? accent : Theme.getColor(Theme.key_dialogTextBlack, provider), now ? 0.2f : 0.07f));
                names[i].setBackground(d);
                names[i].setTextColor(now ? accent : Theme.getColor(Theme.key_dialogTextBlack, provider));
                names[i].setSelected(now);
            }
            power.setChecked(board[0].on(), true);
            if (changed != null) changed.run();
        };
        board[0] = new Board(context, provider, update);
        for (int i = 0; i < names.length; i++) {
            int index = i;
            TextView t = names[i] = new TextView(context);
            t.setText(SladkiyEqualizer.PRESETS[i]);
            t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            t.setTypeface(AndroidUtilities.bold());
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(14), 0, dp(14), 0);
            t.setOnClickListener(v -> board[0].set(SladkiyEqualizer.preset(index)));
            ScaleStateListAnimator.apply(t, 0.05f, 1.2f);
            chips.addView(t, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 34, 4, 0, 4, 0));
        }
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(chips);
        column.addView(scroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40));
        column.addView(board[0], LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 320, 0, 4, 0, 8));
        power.setContentDescription("Эквалайзер");
        power.setOnClickListener(v -> board[0].setOn(!board[0].on()));
        update.run();
        return column;
    }

    public static void show(Context context, Theme.ResourcesProvider provider, Runnable changed) {
        BottomSheet sheet = new BottomSheet(context, false, provider);
        sheet.fixNavigationBar(Theme.getColor(Theme.key_dialogBackground, provider));
        sheet.setCustomView(content(context, provider, changed));
        sheet.show();
    }
}

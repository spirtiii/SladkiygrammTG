package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyVibration;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import java.util.ArrayList;

/** SladkiyGram 7.0: выбор рисунка вибрации и площадка, на которой его можно настучать пальцем. */
public class SladkiyVibrationSheet {

    /** Рисунок вибрации полосками: длинная полоска — долгий толчок. */
    public static class Wave extends Drawable {
        private final long[] timings;
        private final long span;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int width, height;

        /** @param span сколько миллисекунд занимает вся ширина, 0 — по самому рисунку. */
        public Wave(long[] timings, int color, int widthDp, int heightDp, long span) {
            this.timings = timings;
            long total = 0;
            if (timings != null) for (long t : timings) total += t;
            this.span = Math.max(span, Math.max(1, total));
            width = dp(widthDp);
            height = dp(heightDp);
            paint.setColor(color);
        }

        @Override
        public void draw(Canvas canvas) {
            float cy = getBounds().exactCenterY(), left = getBounds().left, w = getBounds().width(), h = getBounds().height();
            if (timings == null) {
                float r = dpf2(1.5f);
                canvas.drawRoundRect(left, cy - r, left + w, cy + r, r, r, paint);
                return;
            }
            float x = left, min = dpf2(2.5f);
            for (int i = 0; i < timings.length; i++) {
                float part = w * timings[i] / span;
                if (i % 2 == 1) {
                    float half = h * Math.min(0.5f, 0.24f + timings[i] / 700f), r = Math.min(min, Math.max(min, part)) / 2f;
                    canvas.drawRoundRect(x, cy - half, Math.min(left + w, x + Math.max(min, part)), cy + half, r, r, paint);
                }
                x += part;
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }

        @Override
        public int getIntrinsicWidth() {
            return width;
        }

        @Override
        public int getIntrinsicHeight() {
            return height;
        }
    }

    // ===================== выбор =====================

    private static class Row extends FrameLayout {
        private final RadioButton radio;
        private final boolean checked;

        Row(Context context, int id, boolean checked, Theme.ResourcesProvider provider) {
            super(context);
            this.checked = checked;
            radio = new RadioButton(context);
            radio.setSize(dp(20));
            radio.setColor(Theme.getColor(Theme.key_dialogRadioBackground, provider), Theme.getColor(Theme.key_dialogRadioBackgroundChecked, provider));
            radio.setChecked(checked, false);
            addView(radio, LayoutHelper.createFrame(22, 22, Gravity.LEFT | Gravity.CENTER_VERTICAL, 21, 0, 0, 0));
            TextView name = new TextView(context);
            name.setText(SladkiyVibration.name(id));
            name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            name.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            long[] timings = SladkiyVibration.timings(id);
            addView(name, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 64, 0, timings == null ? 21 : 132, 0));
            if (timings != null) {
                View wave = new View(context);
                wave.setBackground(new Wave(timings, Theme.getColor(checked ? Theme.key_dialogRadioBackgroundChecked : Theme.key_dialogTextGray3, provider), 100, 26, 1400));
                addView(wave, LayoutHelper.createFrame(100, 26, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 21, 0));
            }
            setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_dialogButtonSelector, provider), 2));
            setContentDescription(name.getText());
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.RadioButton");
            info.setCheckable(true);
            info.setChecked(checked);
        }
    }

    /** Нажатие сразу выбирает и даёт почувствовать рисунок, лист остаётся открытым, чтобы сравнить. */
    public static BottomSheet choose(Context context, String title, int current, Theme.ResourcesProvider provider, Utilities.Callback<Integer> done) {
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, provider);
        builder.setTitle(title, true);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        builder.setCustomView(list);
        BottomSheet sheet = builder.create();
        fill(list, sheet, current, provider, done);
        sheet.setOnHideListener(d -> SladkiyVibration.stop());
        return sheet;
    }

    private static void fill(LinearLayout list, BottomSheet sheet, int current, Theme.ResourcesProvider provider, Utilities.Callback<Integer> done) {
        Context context = list.getContext();
        list.removeAllViews();
        for (int id : SladkiyVibration.all()) {
            Row row = new Row(context, id, id == current, provider);
            row.setOnClickListener(v -> {
                SladkiyVibration.play(id);
                done.run(id);
                if (id != current) fill(list, sheet, id, provider, done);
            });
            list.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));
        }
        if (!SladkiyVibration.ownFull()) {
            TextView add = new TextView(context);
            add.setText("Настучать свой ритм");
            add.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            add.setTextColor(Theme.getColor(Theme.key_dialogTextBlue2, provider));
            add.setGravity(Gravity.CENTER_VERTICAL);
            add.setPadding(dp(64), 0, dp(21), 0);
            add.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_dialogButtonSelector, provider), 2));
            add.setOnClickListener(v -> record(context, provider, id -> {
                done.run(id);
                fill(list, sheet, id, provider, done);
            }).show());
            list.addView(add, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));
        }
    }

    // ===================== запись =====================

    /** Площадка: держишь палец — телефон гудит, отпускаешь — пауза. */
    private static class Pad extends View {
        private static final int LIMIT = 5000, SILENCE = 1500;
        private final ArrayList<Long> parts = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.text.TextPaint text = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final int base, accent, hint;
        private final Runnable changed;
        private long started, last;
        private boolean down;
        private float glow;

        Pad(Context context, Theme.ResourcesProvider provider, Runnable changed) {
            super(context);
            this.changed = changed;
            base = Theme.getColor(Theme.key_dialogTextBlack, provider);
            accent = Theme.getColor(Theme.key_featuredStickers_addButton, provider);
            hint = Theme.getColor(Theme.key_dialogTextGray3, provider);
            text.setTextSize(dp(15));
            text.setColor(hint);
            text.setTextAlign(Paint.Align.CENTER);
            setContentDescription("Площадка для ритма. Стучи по ней пальцем");
        }

        void reset() {
            parts.clear();
            started = 0;
            down = false;
            SladkiyVibration.stop();
            invalidate();
            changed.run();
        }

        boolean finished() {
            return !down && started != 0 && (SystemClock.uptimeMillis() - last > SILENCE || last - started >= LIMIT);
        }

        /** Рисунок без последней паузы. */
        long[] timings() {
            long[] out = new long[parts.size()];
            for (int i = 0; i < out.length; i++) out[i] = parts.get(i);
            return out;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            long now = SystemClock.uptimeMillis();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    if (finished()) reset(); // новый стук после паузы начинает запись заново
                    if (started == 0) {
                        started = last = now;
                        parts.add(0L);
                    } else {
                        parts.add(now - last);
                    }
                    last = now;
                    down = true;
                    SladkiyVibration.hold(true);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    release(now);
                    break;
            }
            invalidate();
            return true;
        }

        private void release(long now) {
            if (!down) return;
            down = false;
            parts.add(Math.max(15, now - last));
            last = now;
            SladkiyVibration.hold(false);
            changed.run();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            SladkiyVibration.stop();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            long now = SystemClock.uptimeMillis();
            if (down && now - started >= LIMIT) release(now);
            glow += ((down ? 1f : 0f) - glow) * 0.35f;
            float r = dp(20), w = getWidth(), h = getHeight();
            paint.setColor(Theme.multAlpha(base, 0.05f));
            canvas.drawRoundRect(0, 0, w, h, r, r, paint);
            paint.setColor(Theme.multAlpha(accent, 0.22f * glow));
            canvas.drawRoundRect(0, 0, w, h, r, r, paint);
            if (started == 0) {
                canvas.drawText("Стучи здесь пальцем", w / 2f, h / 2f - dp(4), text);
                canvas.drawText("Коротко или подольше, до 5 секунд", w / 2f, h / 2f + dp(18), text);
                return;
            }
            float pad = dp(20), scale = (w - pad * 2) / LIMIT, x = pad, cy = h / 2f;
            paint.setColor(accent);
            for (int i = 0; i < parts.size(); i++) {
                float part = parts.get(i) * scale;
                if (i % 2 == 1) bar(canvas, x, part, cy, h);
                x += part;
            }
            if (down) bar(canvas, x, (now - last) * scale, cy, h);
            if (!finished()) {
                paint.setColor(Theme.multAlpha(base, 0.35f));
                float head = Math.min(w - pad, pad + (now - started) * scale);
                canvas.drawRect(head, cy - h * 0.3f, head + dpf2(1.5f), cy + h * 0.3f, paint);
                postInvalidateOnAnimation();
            } else if (glow > 0.01f) {
                postInvalidateOnAnimation();
            }
        }

        private void bar(Canvas canvas, float x, float w, float cy, float h) {
            float width = Math.max(dpf2(4), w), r = dpf2(2);
            canvas.drawRoundRect(x, cy - h * 0.22f, x + width, cy + h * 0.22f, r, r, paint);
        }
    }

    /** Запись своего ритма. */
    public static BottomSheet record(Context context, Theme.ResourcesProvider provider, Utilities.Callback<Integer> done) {
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, provider);
        builder.setTitle("Свой ритм", true);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        ButtonWithCounterView save = new ButtonWithCounterView(context, provider).setRound();
        ButtonWithCounterView play = new ButtonWithCounterView(context, false, provider).setRound();
        Pad[] pad = new Pad[1];
        Runnable update = () -> {
            boolean ready = pad[0] != null && pad[0].parts.size() >= 2;
            save.setEnabled(ready);
            play.setEnabled(ready);
        };
        pad[0] = new Pad(context, provider, update);
        column.addView(pad[0], LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 180, 0, 16, 4, 16, 12));
        save.setText("Сохранить", false);
        play.setText("Проверить", false);
        column.addView(save, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 16, 0, 16, 4));
        column.addView(play, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 16, 0, 16, 8));
        update.run();
        builder.setCustomView(column);
        BottomSheet sheet = builder.create();
        sheet.setCanDismissWithSwipe(false); // палец на площадке не должен утаскивать лист
        play.setOnClickListener(v -> SladkiyVibration.play(pad[0].timings()));
        save.setOnClickListener(v -> {
            int id = SladkiyVibration.addOwn(freeName(), pad[0].timings());
            sheet.dismiss();
            if (id != SladkiyVibration.DEFAULT) AndroidUtilities.runOnUIThread(() -> done.run(id));
        });
        sheet.setOnHideListener(d -> SladkiyVibration.stop());
        return sheet;
    }

    private static String freeName() {
        for (int n = 1; ; n++) {
            String name = "Мой ритм " + n;
            boolean taken = false;
            for (SladkiyVibration.Own o : SladkiyVibration.own()) taken |= name.equals(o.name);
            if (!taken) return name;
        }
    }
}

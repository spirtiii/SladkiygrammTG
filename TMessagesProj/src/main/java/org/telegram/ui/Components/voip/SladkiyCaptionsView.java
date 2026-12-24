package org.telegram.ui.Components.voip;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.Layout;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyCaptions;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Dictation.DictationAsr;
import org.telegram.ui.Dictation.LiveCaptions;

import java.util.ArrayList;

/**
 * SladkiyGram: субтитры в личном звонке. Плашка над кнопками: сверху прошлая фраза, снизу та, что звучит сейчас.
 * Есть перевод — крупно он, а слова собеседника мелко над ним. Слушает, только пока экран звонка открыт.
 */
public class SladkiyCaptionsView extends FrameLayout {

    private static final int MAX_LINES = 2;       // фраз на экране
    private static final long KEEP = 7000;        // сколько висит законченная фраза
    private static final int SPACE = 132;         // столько места занимаем над кнопками, высота от текста не скачет

    private final LinearLayout list;
    private final TextView state;
    private final ArrayList<Phrase> phrases = new ArrayList<>();
    private LiveCaptions captions;
    private SladkiyCaptions.Translator translator;
    private Runnable moved;
    private boolean failed;

    public SladkiyCaptionsView(Context context) {
        super(context);
        GradientDrawable back = new GradientDrawable();
        back.setColor(0x8C0E0B14);
        back.setCornerRadius(dp(20));
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setGravity(Gravity.BOTTOM);
        list.setPadding(dp(16), dp(8), dp(16), dp(10));
        Plate plate = new Plate(context);
        plate.setBackground(back);
        plate.addView(list);
        addView(plate, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));
        state = text(context, 14);
        state.setTextColor(0xCCFFFFFF);
        state.setGravity(Gravity.CENTER);
        list.addView(state, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        setVisibility(GONE);
        setAlpha(0);
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    public static FrameLayout.LayoutParams params(int bottom) {
        FrameLayout.LayoutParams p = LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, SPACE - 12, Gravity.BOTTOM, 12, 0, 12, 0);
        p.bottomMargin = bottom + dp(104);
        return p;
    }

    private static TextView text(Context context, int size) {
        TextView t = new TextView(context);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        t.setTextColor(Color.WHITE);
        if (android.os.Build.VERSION.SDK_INT >= 23) t.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE); // строка растёт, а слова не прыгают
        return t;
    }

    public void setOnMoved(Runnable moved) {
        this.moved = moved;
    }

    /** Сколько места над кнопками звонка занято. */
    public int space() {
        return captions != null ? dp(SPACE) : 0;
    }

    public boolean isRunning() {
        return captions != null;
    }

    /** Включить или выключить: зовётся при каждом обновлении экрана звонка. */
    public void sync(boolean run, int account, long userId) {
        if (run == (captions != null)) return;
        if (run) start(account, userId);
        else stop();
    }

    private void start(int account, long userId) {
        failed = false;
        translator = new SladkiyCaptions.Translator();
        final LiveCaptions[] self = new LiveCaptions[1];
        captions = self[0] = new LiveCaptions(new LiveCaptions.Listener() {
            @Override
            public void onCaption(int ssrc, long id, String text, boolean ended) {
                if (captions == self[0] && ssrc == SladkiyCaptions.FRIEND) say(id, text, ended);
            }

            @Override
            public void onState(int s) {
                if (self[0] != null && captions != self[0]) return;
                failed = s == LiveCaptions.STATE_FAILED;
                updateState();
            }

            @Override
            public boolean isSelfMuted() {
                return true; // свой голос не подписываем
            }
        }, SladkiyCaptions.SOURCE);
        setVisibility(VISIBLE);
        animate().cancel();
        animate().alpha(1).setDuration(220).setInterpolator(CubicBezierInterpolator.DEFAULT).withEndAction(null).start();
        updateState();
        captions.start(getContext(), account, userId);
        if (moved != null) post(moved);
    }

    public void stop() {
        if (captions == null) return;
        LiveCaptions c = captions;
        captions = null;
        c.stop();
        if (translator != null) translator.stop();
        translator = null;
        removeCallbacks(clean);
        removeCallbacks(progress);
        for (Phrase p : phrases) list.removeView(p);
        phrases.clear();
        animate().cancel();
        animate().alpha(0).setDuration(160).setInterpolator(CubicBezierInterpolator.DEFAULT).withEndAction(() -> setVisibility(GONE)).start();
        if (moved != null) post(moved);
    }

    private void say(long id, String text, boolean ended) {
        Phrase phrase = null;
        for (Phrase p : phrases) if (p.id == id) phrase = p;
        if (phrase == null) {
            if (text == null || text.trim().isEmpty()) return;
            phrase = new Phrase(getContext(), id);
            phrases.add(phrase);
            list.addView(phrase, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));
            while (phrases.size() > MAX_LINES) list.removeView(phrases.remove(0));
        }
        if (text == null || text.trim().isEmpty()) { // движок передумал насчёт языка: фраза сейчас придёт заново
            phrase.update("", null);
        } else {
            phrase.update(text.trim(), phrase.translation);
            final Phrase target = phrase;
            translator.translate(id, text.trim(), captions.languageOf(SladkiyCaptions.FRIEND), ended, result -> {
                if (phrases.contains(target)) target.update(target.said, result);
            });
        }
        phrase.ended = ended;
        phrase.at = SystemClock.uptimeMillis();
        for (int i = 0; i < phrases.size(); i++) phrases.get(i).setAlpha(i == phrases.size() - 1 ? 1 : 0.6f);
        updateState();
        removeCallbacks(clean);
        postDelayed(clean, 500);
    }

    private final Runnable clean = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.uptimeMillis();
            for (Phrase p : new ArrayList<>(phrases)) {
                if (now - p.at > (p.ended ? KEEP : KEEP * 3)) {
                    phrases.remove(p);
                    list.removeView(p);
                }
            }
            updateState();
            if (!phrases.isEmpty()) postDelayed(this, 500);
        }
    };

    private final long[] loaded = new long[2];
    private final Runnable progress = this::updateState;

    /** Пока говорить нечего, плашка честно объясняет почему. */
    private void updateState() {
        removeCallbacks(progress);
        state.setVisibility(phrases.isEmpty() ? VISIBLE : GONE);
        if (!phrases.isEmpty() || captions == null) return;
        if (failed) {
            state.setText("Языка пока нет на телефоне. Скачай его: Настройки → SladkiyGram → Без Premium → Языки речи");
        } else if (DictationAsr.missingProgress(loaded)) {
            state.setText(loaded[1] > 0 ? "Скачиваю язык: " + (loaded[0] >> 20) + " из " + (loaded[1] >> 20) + " МБ" : "Скачиваю язык…");
            postDelayed(progress, 400);
        } else {
            state.setText("Слушаю собеседника…");
            postDelayed(progress, 1500);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        return false; // касания проходят насквозь, к экрану звонка
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stop();
    }

    /** Плашка держит в виду конец текста: что не поместилось, уходит вверх и тает у края. */
    private class Plate extends FrameLayout {
        private final Paint fade = new Paint();

        Plate(Context context) {
            super(context);
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            fade.setShader(new LinearGradient(0, dp(6), 0, dp(26), 0xFF000000, 0, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onMeasure(int w, int h) {
            list.measure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            setMeasuredDimension(MeasureSpec.getSize(w), Math.min(MeasureSpec.getSize(h), list.getMeasuredHeight()));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            list.layout(0, b - t - list.getMeasuredHeight(), r - l, b - t);
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (list.getTop() >= 0) {
                super.dispatchDraw(canvas);
                return;
            }
            canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
            super.dispatchDraw(canvas);
            canvas.drawRect(0, 0, getWidth(), dp(26), fade);
            canvas.restore();
        }
    }

    /** Одна фраза: слова собеседника и перевод под ними. */
    private static class Phrase extends LinearLayout {
        final long id;
        final TextView original, main;
        String said = "", translation;
        boolean ended;
        long at;

        Phrase(Context context, long id) {
            super(context);
            this.id = id;
            setOrientation(VERTICAL);
            original = text(context, 13);
            original.setTextColor(0xB3FFFFFF);
            original.setVisibility(GONE);
            main = text(context, 17);
            main.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM));
            addView(original);
            addView(main);
        }

        void update(String said, String translation) {
            this.said = said;
            this.translation = translation;
            boolean both = translation != null && !translation.isEmpty();
            original.setVisibility(both ? View.VISIBLE : View.GONE);
            if (both) set(original, said);
            set(main, both ? translation : said);
        }

        private static void set(TextView v, String text) {
            if (!text.contentEquals(v.getText())) v.setText(text);
        }
    }
}

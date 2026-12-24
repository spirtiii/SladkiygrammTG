package org.telegram.ui.Components.voip;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SladkiyCall;
import org.telegram.messenger.SladkiyCallCamera;
import org.telegram.messenger.SladkiyCamera;
import org.telegram.messenger.SladkiyCandy;
import org.telegram.messenger.SladkiyCaptions;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiyVoice;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.voip.VoIPService;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.SladkiyCameraPicker;
import org.telegram.ui.Components.TranslateAlert2;

/** SladkiyGram: панель на экране звонка: звуки, голос, камера и субтитры. Открывает её конфета вверху справа. */
public class SladkiyCallPanel extends LinearLayout {

    private static final int SOUNDS = 0, VOICE = 1, CAMERA = 2, WORDS = 3;
    private static final String[] TABS = {"Звуки", "Голос", "Камера", "Субтитры"};
    private static final int WHITE_12 = 0x1FFFFFFF;

    private final TextView[] tabs = new TextView[TABS.length];
    private final View[] pages = new View[TABS.length];
    private final Sound[] sounds = new Sound[SladkiyCall.NAMES.length];
    private final TextView[] voices = new TextView[SladkiyVoice.NAMES.length];
    private final SladkiyCameraPicker.Row[] rows = new SladkiyCameraPicker.Row[3];
    private final Switch[] words = new Switch[2];
    private final TextView hint;
    private int tab;
    private boolean open;

    public SladkiyCallPanel(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(8), dp(8), dp(8), dp(12));
        setClickable(true);
        setBackground(round(0xE61A1522, 26));
        setClipToOutline(true);

        LinearLayout bar = new LinearLayout(context);
        bar.setBackground(round(WHITE_12, 18));
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            tabs[i] = text(context, 14, TABS[i]);
            tabs[i].setTypeface(AndroidUtilities.bold());
            tabs[i].setOnClickListener(v -> select(index));
            bar.addView(tabs[i], LayoutHelper.createLinear(0, 36, 1f));
        }
        addView(bar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36, 0, 0, 0, 8));

        LinearLayout board = page(context, SOUNDS);
        for (int i = 0; i < sounds.length; i++) {
            if (i % 4 == 0) board.addView(new LinearLayout(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 82));
            sounds[i] = new Sound(context, i);
            ((LinearLayout) board.getChildAt(i / 4)).addView(sounds[i], LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        }

        LinearLayout voice = page(context, VOICE);
        for (int i = 0; i < voices.length; i++) {
            int index = i;
            if (i % 3 == 0) voice.addView(new LinearLayout(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52));
            voices[i] = text(context, 14, i == 0 ? "Обычный" : SladkiyVoice.NAMES[i]);
            voices[i].setOnClickListener(v -> {
                SladkiyVoice.callEffect = index;
                tick(v);
                update();
            });
            ScaleStateListAnimator.apply(voices[i], 0.05f, 1.2f);
            ((LinearLayout) voice.getChildAt(i / 3)).addView(voices[i], LayoutHelper.createLinear(0, 44, 1f, 4, 4, 4, 4));
        }

        LinearLayout camera = page(context, CAMERA);
        rows[0] = new SladkiyCameraPicker.Row(context, SladkiyCameraPicker.BACKGROUND, SladkiyCallCamera.BACKGROUNDS, () -> SladkiyCallCamera.background, i -> {
            SladkiyCallCamera.background = i;
            update();
        });
        rows[1] = new SladkiyCameraPicker.Row(context, SladkiyCameraPicker.MASK, SladkiyCamera.MASKS, () -> SladkiyCallCamera.mask, i -> SladkiyCallCamera.mask = i);
        rows[2] = new SladkiyCameraPicker.Row(context, SladkiyCameraPicker.FILTER, SladkiyCamera.FILTERS, () -> SladkiyCallCamera.filter, i -> SladkiyCallCamera.filter = i);
        String[] titles = {"Фон", "Маска", "Фильтр"};
        for (int i = 0; i < rows.length; i++) {
            TextView title = text(context, 12, titles[i]);
            title.setTextColor(0xB3FFFFFF);
            title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
            camera.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 18, 14, i == 0 ? 0 : 4, 14, 0));
            camera.addView(rows[i], LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 76));
        }

        LinearLayout captions = page(context, WORDS);
        words[0] = new Switch(context, "Показывать слова собеседника", () -> SladkiyCaptions.enabled(), () -> {
            SladkiyFeatures.put(SladkiyCaptions.KEY, !SladkiyCaptions.enabled());
            moved();
        });
        words[1] = new Switch(context, "Переводить", () -> SladkiyCaptions.translates(), () -> SladkiyFeatures.put(SladkiyCaptions.TRANSLATE, !SladkiyCaptions.translates()));
        for (Switch w : words) captions.addView(w, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 4, 4, 4, 0));

        hint = text(context, 12, "");
        hint.setTextColor(0xB3FFFFFF);
        hint.setSingleLine(false);
        addView(hint, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 12, 6, 12, 0));

        setVisibility(GONE);
        select(SOUNDS);
    }

    /** «русский», «немецкий»: язык, выбранный для перевода сообщений. */
    private static String language() {
        String name = TranslateAlert2.languageName(SladkiyCaptions.language(), new boolean[1]);
        return name == null ? SladkiyCaptions.language() : name;
    }

    /** Строка с переключателем. */
    private static class Switch extends FrameLayout {
        private final TextView title;
        private final org.telegram.ui.Components.Switch check;
        private final Utilities.CallbackVoidReturn<Boolean> value;

        Switch(Context context, String name, Utilities.CallbackVoidReturn<Boolean> value, Runnable click) {
            super(context);
            this.value = value;
            setBackground(round(WHITE_12, 16));
            title = text(context, 15, name);
            title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            addView(title, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT, 16, 0, 72, 0));
            check = new org.telegram.ui.Components.Switch(context);
            check.setColors(org.telegram.ui.ActionBar.Theme.key_switchTrack, org.telegram.ui.ActionBar.Theme.key_switchTrackChecked, org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhite, org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhite);
            check.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(check, LayoutHelper.createFrame(37, 20, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 16, 0));
            setOnClickListener(v -> {
                click.run();
                tick(v);
                ((SladkiyCallPanel) getParent().getParent()).update();
            });
        }

        void setText(String text) {
            title.setText(text);
        }

        void update() {
            check.setChecked(value.run(), isAttachedToWindow());
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(android.widget.Switch.class.getName());
            info.setCheckable(true);
            info.setChecked(value.run());
            info.setContentDescription(title.getText());
        }
    }

    private LinearLayout page(Context context, int index) {
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(VERTICAL);
        pages[index] = page;
        addView(page, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return page;
    }

    private static TextView text(Context context, int size, String value) {
        TextView t = new TextView(context);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setText(value);
        return t;
    }

    private static GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private static void tick(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void select(int index) {
        tab = index;
        update();
    }

    /** Что выбрано сейчас и подходит ли момент: микрофон или камера могут быть выключены. */
    public void update() {
        for (int i = 0; i < TABS.length; i++) {
            boolean on = i == tab;
            tabs[i].setBackground(on ? round(Color.WHITE, 18) : null);
            tabs[i].setTextColor(on ? 0xFF1A1522 : 0xCCFFFFFF);
            tabs[i].setSelected(on);
            pages[i].setVisibility(on ? VISIBLE : GONE);
        }
        int voice = SladkiyVoice.callEffect();
        for (int i = 0; i < voices.length; i++) {
            voices[i].setBackground(round(i == voice ? Color.WHITE : WHITE_12, 22));
            voices[i].setTextColor(i == voice ? 0xFF1A1522 : Color.WHITE);
            voices[i].setSelected(i == voice);
        }
        for (SladkiyCameraPicker.Row row : rows) row.update();
        for (Switch w : words) w.update();
        words[1].setVisibility(SladkiyCaptions.enabled() ? VISIBLE : GONE);
        words[1].setText("Переводить на " + language());
        VoIPService call = VoIPService.getSharedInstance();
        String text;
        if (tab == SOUNDS) {
            text = call != null && call.isMicMute() ? "Микрофон выключен, собеседник не услышит" : "Собеседник слышит звук вместе с твоим голосом";
        } else if (tab == VOICE) {
            text = "До конца звонка, потом голос снова как в настройках";
        } else if (tab == WORDS) {
            text = !SladkiyCaptions.available() ? "Telegram ещё не прислал языки речи. Проверь: Настройки → SladkiyGram → Без Premium → Языки речи"
                    : "Речь распознаётся и переводится на телефоне и нигде не сохраняется. В шуме возможны ошибки";
        } else if (SladkiyCallCamera.background != 0 && SladkiyCallCamera.broken) {
            text = "Телефон не смог отделить тебя от комнаты. Выбери «Нет» в строке «Фон», чтобы вернуть картинку";
        } else {
            text = call != null && call.getVideoState(false) != org.telegram.messenger.voip.Instance.VIDEO_STATE_ACTIVE
                    ? "Включи камеру, и собеседник это увидит" : "До конца звонка. Со своим фоном телефон греется сильнее";
        }
        hint.setText(text);
    }

    public boolean isOpen() {
        return open;
    }

    private Runnable moved;

    /** Панель открылась, закрылась или стала другой высоты: окошку со своей камерой пора подвинуться. */
    public void setOnMoved(Runnable moved) {
        this.moved = moved;
    }

    private void moved() {
        if (moved == null) return;
        removeCallbacks(moved);
        post(moved);
    }

    /** Сколько места над кнопками звонка занято. */
    public int space() {
        return open ? getHeight() + dp(12) : 0;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (open) moved();
    }

    public void toggle() {
        if (open) hide();
        else show();
    }

    private void show() {
        open = true;
        update();
        animate().cancel();
        if (getVisibility() != VISIBLE) {
            setAlpha(0);
            setTranslationY(dp(24));
            setVisibility(VISIBLE);
        }
        moved();
        animate().alpha(1).translationY(0).setDuration(260).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
    }

    public void hide() {
        if (!open) return;
        open = false;
        moved();
        animate().cancel();
        animate().alpha(0).translationY(dp(24)).setDuration(160).setInterpolator(CubicBezierInterpolator.DEFAULT).withEndAction(() -> setVisibility(GONE)).start();
    }

    /** Кнопка звука. Пока он играет, вокруг бежит кольцо; второе нажатие останавливает. */
    private class Sound extends View {
        private final int index;
        private final Paint circle = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private Drawable emoji;

        Sound(Context context, int index) {
            super(context);
            this.index = index;
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeCap(Paint.Cap.ROUND);
            ring.setStrokeWidth(dpf2(2.5f));
            ring.setColor(Color.WHITE);
            label.setTextAlign(Paint.Align.CENTER);
            label.setTextSize(dp(11.5f));
            label.setColor(0xE6FFFFFF);
            setContentDescription(SladkiyCall.NAMES[index]);
            setOnClickListener(v -> {
                SladkiyCall.toggle(index);
                tick(v);
                for (Sound s : sounds) s.invalidate();
            });
            ScaleStateListAnimator.apply(this, 0.08f, 1.4f);
            NotificationCenter.listenEmojiLoading(this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean on = SladkiyCall.current() == index;
            float cx = getWidth() / 2f, cy = dp(31), r = dp(26);
            circle.setColor(on ? 0x40FFFFFF : WHITE_12);
            canvas.drawCircle(cx, cy, r, circle);
            if (emoji == null) emoji = Emoji.getEmojiBigDrawable(SladkiyCall.EMOJI[index]);
            if (emoji != null) {
                int half = dp(15);
                emoji.setBounds((int) cx - half, (int) cy - half, (int) cx + half, (int) cy + half);
                emoji.draw(canvas);
            }
            if (on) {
                float in = r - dpf2(1.25f);
                bounds.set(cx - in, cy - in, cx + in, cy + in);
                canvas.drawArc(bounds, -90, 360 * SladkiyCall.progress(), false, ring);
            }
            canvas.drawText(SladkiyCall.NAMES[index], cx, dp(74), label);
            if (open && tab == SOUNDS && (on || wasOn)) postInvalidateOnAnimation();
            wasOn = on;
        }

        private boolean wasOn;

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(Button.class.getName());
        }
    }

    /** Конфета, которая открывает панель. */
    public static class CandyButton extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public CandyButton(Context context) {
            super(context);
            paint.setColor(Color.WHITE);
            paint.setShadowLayer(dp(3), 0, dpf2(0.66f), 0x4C000000);
            setContentDescription("Звуки, голос, камера и субтитры");
            ScaleStateListAnimator.apply(this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            SladkiyCandy.drawFlat(canvas, getWidth() / 2f, getHeight() / 2f, dpf2(6.4f), SladkiyCandy.REST, paint);
        }
    }

    public static FrameLayout.LayoutParams params(int bottom) {
        FrameLayout.LayoutParams p = LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM, 12, 0, 12, 0);
        p.bottomMargin = bottom + dp(104);
        return p;
    }
}

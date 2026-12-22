package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.OverScroller;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SladkiyLyrics;
import org.telegram.messenger.SladkiyLyricsText;
import org.telegram.ui.ActionBar.Theme;

import java.util.List;

/** SladkiyGram: текст песни в плеере. Строка закрашивается, пока поётся; нажатие на строку перематывает к ней. */
public class SladkiyLyricsView extends View {

    private static final int BACK_AFTER = 3500; // через сколько после прокрутки пальцем вернуться к текущей строке

    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG), note = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fade = new Paint();
    private final OverScroller scroller;
    private final int slop;
    private MessageObject message;
    private SladkiyLyrics.Song song;
    private StaticLayout[] layouts;
    private float[] tops, lit;
    private List<SladkiyLyricsText.Line> built;
    private int builtWidth, faded;
    private float scroll, downX, downY, lastY;
    private boolean dragging;
    private long touchedAt, last;
    private VelocityTracker velocity;

    public SladkiyLyricsView(Context context) {
        super(context);
        scroller = new OverScroller(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        paint.setTypeface(AndroidUtilities.bold());
        paint.setTextSize(dp(23));
        note.setTextSize(dp(16));
        fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    /** Песня играет. Пока текст закрыт, ничего не ищем: так в сеть уходит только то, что человек попросил. */
    public void set(MessageObject m) {
        if (m == null || message != null && message.getId() == m.getId() && message.getDialogId() == m.getDialogId() && song != null && song.state != SladkiyLyrics.OFFLINE) return;
        message = m;
        song = SladkiyLyrics.get(m, this::loaded);
        loaded();
        scroll = 0;
        touchedAt = 0;
        scroller.abortAnimation();
    }

    private void loaded() {
        layouts = null;
        setContentDescription(song == null || song.state != SladkiyLyrics.READY ? status() : text());
        invalidate();
    }

    private String text() {
        StringBuilder b = new StringBuilder("Текст песни. ");
        for (SladkiyLyricsText.Line l : song.lines) b.append(l.text).append('\n');
        return b.toString();
    }

    private String status() {
        switch (song == null ? SladkiyLyrics.LOADING : song.state) {
            case SladkiyLyrics.LOADING: return "Ищу текст…";
            case SladkiyLyrics.INSTRUMENTAL: return "Здесь только музыка, без слов";
            case SladkiyLyrics.OFFLINE: return "Не получилось загрузить текст.\nНажми, чтобы попробовать ещё раз";
            default: return "Текста этой песни пока нет в базе";
        }
    }

    private void build() {
        int width = getWidth() - dp(56);
        if (layouts != null && builtWidth == width && built == song.lines || width <= 0) return;
        built = song.lines;
        builtWidth = width;
        layouts = new StaticLayout[built.size()];
        tops = new float[built.size() + 1];
        lit = new float[built.size()];
        paint.setTextSize(dp(song.synced ? 23 : 18));
        for (int i = 0; i < layouts.length; i++) {
            String line = built.get(i).text;
            if (line.isEmpty()) line = song.synced ? "♪" : " ";
            layouts[i] = new StaticLayout(line, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.12f, 0, false);
            tops[i + 1] = tops[i] + layouts[i].getHeight() + dp(song.synced ? 16 : 6);
        }
    }

    private float place(int index) {
        return tops[index] + layouts[index].getHeight() / 2f - getHeight() * 0.4f;
    }

    private float most() {
        return Math.max(0, tops[layouts.length] - getHeight() * 0.55f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int text = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon);
        if (song == null || song.state != SladkiyLyrics.READY) {
            note.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            StaticLayout l = new StaticLayout(status(), note, Math.max(1, getWidth() - dp(80)), Layout.Alignment.ALIGN_CENTER, 1.2f, 0, false);
            canvas.save();
            canvas.translate(dp(40), (getHeight() - l.getHeight()) / 2f);
            l.draw(canvas);
            canvas.restore();
            return;
        }
        build();
        if (layouts == null) return;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1000f);
        last = now;
        MediaController player = MediaController.getInstance();
        boolean playing = !player.isMessagePaused() && player.getPlayingMessageObject() != null, calm = LiteMode.isPowerSaverApplied();
        int ms = (int) Math.max(0, player.getProgressMs(message)), at = song.synced ? SladkiyLyricsText.current(built, ms) : -1;
        boolean flung = scroller.computeScrollOffset(), busy = flung || dragging;
        if (flung) scroll = scroller.getCurrY();
        if (!busy && song.synced && now - touchedAt > BACK_AFTER) {
            float want = Math.max(-getHeight() * 0.12f, at < 0 ? -getHeight() * 0.12f : place(at));
            scroll += (want - scroll) * (calm ? 1 : Math.min(1, dt * 6));
            busy = Math.abs(want - scroll) > 0.5f;
        }

        int layer = canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
        for (int i = 0; i < layouts.length; i++) {
            float y = tops[i] - scroll, h = layouts[i].getHeight();
            float want = i == at ? 1 : 0;
            lit[i] = calm ? want : lit[i] + (want - lit[i]) * Math.min(1, dt * 9);
            if (Math.abs(want - lit[i]) > 0.01f) busy = true;
            if (y + h < 0 || y > getHeight()) continue;
            canvas.save();
            canvas.translate(dp(28), y);
            float grow = 1 + 0.05f * lit[i];
            canvas.scale(grow, grow, 0, h / 2);
            if (!song.synced) {
                paint.setColor(text);
                layouts[i].draw(canvas);
            } else {
                paint.setColor(Theme.multAlpha(text, i < at ? 0.42f : 0.34f + 0.12f * lit[i]));
                layouts[i].draw(canvas);
                if (lit[i] > 0.02f) sing(canvas, i, i == at ? SladkiyLyricsText.sung(built, i, ms) : 1, Theme.multAlpha(accent, lit[i]));
            }
            canvas.restore();
        }
        if (faded != getHeight()) {
            faded = getHeight();
            fade.setShader(new LinearGradient(0, 0, 0, faded, new int[]{0, 0xFF000000, 0xFF000000, 0}, new float[]{0, 0.13f, 0.84f, 1}, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, getWidth(), getHeight(), fade);
        canvas.restoreToCount(layer);

        if (busy || playing && song.synced && !calm) postInvalidateOnAnimation();
        else if (playing && song.synced) postInvalidateDelayed(250);
        else last = 0;
        if (!busy && touchedAt != 0 && now - touchedAt <= BACK_AFTER) postInvalidateDelayed(BACK_AFTER + 20 - (now - touchedAt));
    }

    /** Закрашенная часть строки. Строка может переноситься, тогда закрашиваем ряд за рядом. */
    private void sing(Canvas canvas, int index, float part, int color) {
        StaticLayout l = layouts[index];
        float total = 0;
        for (int r = 0; r < l.getLineCount(); r++) total += l.getLineWidth(r);
        float left = total * part;
        paint.setColor(color);
        for (int r = 0; r < l.getLineCount() && left > 0; r++) {
            float width = l.getLineWidth(r);
            boolean rtl = l.getParagraphDirection(r) == Layout.DIR_RIGHT_TO_LEFT;
            float done = Math.min(width, left), from = rtl ? l.getLineRight(r) - done : l.getLineLeft(r);
            left -= width;
            canvas.save();
            canvas.clipRect(from - (rtl ? 0 : dp(2)), l.getLineTop(r), from + done + (rtl ? dp(2) : 0), l.getLineBottom(r) + dpf2(2));
            l.draw(canvas);
            canvas.restore();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (song == null || song.state != SladkiyLyrics.READY || layouts == null) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP && song != null && song.state == SladkiyLyrics.OFFLINE) {
                MessageObject again = message;
                message = null;
                set(again);
            }
            return true;
        }
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = !scroller.isFinished();
                scroller.abortAnimation();
                downX = e.getX();
                downY = lastY = e.getY();
                getParent().requestDisallowInterceptTouchEvent(true); // иначе лист плеера уедет вниз
                break;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(e.getY() - downY) > slop) {
                    dragging = true;
                    lastY = e.getY();
                }
                if (dragging) {
                    float move = lastY - e.getY();
                    boolean out = scroll < 0 && move < 0 || scroll > most() && move > 0;
                    scroll += out ? move * 0.35f : move;
                    lastY = e.getY();
                    touchedAt = SystemClock.uptimeMillis();
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean tap = !dragging && e.getActionMasked() == MotionEvent.ACTION_UP && Math.hypot(e.getX() - downX, e.getY() - downY) < slop;
                if (dragging) {
                    velocity.computeCurrentVelocity(1000);
                    touchedAt = SystemClock.uptimeMillis();
                    scroller.fling(0, (int) scroll, 0, (int) -velocity.getYVelocity(), 0, 0, 0, (int) most(), 0, dp(40));
                }
                dragging = false;
                velocity.recycle();
                velocity = null;
                if (tap) jump(e.getY());
                invalidate();
                break;
        }
        return true;
    }

    private void jump(float y) {
        if (!song.synced || message == null) return;
        for (int i = 0; i < layouts.length; i++) {
            if (y + scroll < tops[i] - dp(8) || y + scroll >= tops[i + 1] - dp(8)) continue;
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            touchedAt = 0;
            MediaController.getInstance().seekToProgressMs(message, built.get(i).at);
            return;
        }
    }
}

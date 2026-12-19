package org.telegram.messenger;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;

import java.lang.ref.WeakReference;
import java.util.Random;

/** SladkiyGram: питомец-маскот в углу списка чатов. Покачивается, реагирует на сообщения и на касание. */
public class SladkiyPet extends View {

    public static final String[] KIND_NAMES = {"🐱 Котик", "🐶 Пёсик", "🐰 Зайка", "🦊 Лисичка", "🐼 Панда", "🐸 Лягушонок"};
    private static final String[][] FACES = {
            {"🐱", "😺", "😸", "😻", "😴"},
            {"🐶", "🐕", "🐶", "🥰", "😴"},
            {"🐰", "🐇", "🐰", "🥰", "😴"},
            {"🦊", "🦊", "🦊", "🥰", "😴"},
            {"🐼", "🐼", "🐼", "🥰", "😴"},
            {"🐸", "🐸", "🐸", "🥰", "😴"},
    };
    private static final String[][] SAYS = {
            {"мяу!", "мур~", "мяу?", "мрр 💜"},
            {"гав!", "тяф!", "гав?", "ура!"},
            {"хрум!", "пип!", "морковка?", "прыг!"},
            {"фыр!", "тяв!", "хи-хи", "ой!"},
            {"ням!", "бамбук?", "обнимашки!", "ой!"},
            {"ква!", "ква-ква!", "квак?", "ква 💚"},
    };

    private static WeakReference<SladkiyPet> current = new WeakReference<>(null);

    private final TextPaint emoji = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint bubbleText = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubble = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Random rnd = new Random();
    private final long born = System.currentTimeMillis();
    private long jumpAt, lastTouch = System.currentTimeMillis();
    private String say;
    private long sayUntil;
    private int mood; // 0 обычный, 1 радость, 2 любовь

    public SladkiyPet(Context context) {
        super(context);
        emoji.setTextAlign(Paint.Align.CENTER);
        emoji.setTextSize(AndroidUtilities.dp(34));
        bubbleText.setTextSize(AndroidUtilities.dp(12));
        bubbleText.setTextAlign(Paint.Align.CENTER);
        current = new WeakReference<>(this);
    }

    public static int kind() {
        return Math.max(0, Math.min(KIND_NAMES.length - 1, SladkiyFeatures.integer(SladkiyFeatures.PET_KIND, 0)));
    }

    /** Новое сообщение: питомец подпрыгивает. */
    public static void onMessage(boolean out) {
        if (!SladkiyFeatures.pet()) return;
        AndroidUtilities.runOnUIThread(() -> {
            SladkiyPet p = current.get();
            if (p != null && p.isAttachedToWindow()) p.react(out ? 1 : 0);
        });
    }

    private void react(int newMood) {
        jumpAt = System.currentTimeMillis();
        lastTouch = jumpAt;
        mood = newMood;
        String[] s = SAYS[kind()];
        say = s[rnd.nextInt(s.length)];
        sayUntil = jumpAt + 1800;
        invalidate();
    }

    // реагировать на входящие, пока список чатов на экране
    private int observedAccount = -1;
    private final NotificationCenter.NotificationCenterDelegate observer = (id, account, args) -> {
        if (id != NotificationCenter.didReceiveNewMessages || args.length < 3 || (Boolean) args[2]) return;
        @SuppressWarnings("unchecked")
        java.util.ArrayList<MessageObject> arr = (java.util.ArrayList<MessageObject>) args[1];
        if (arr == null) return;
        for (MessageObject m : arr) {
            if (m != null && !m.isOut()) {
                react(0);
                return;
            }
        }
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        observedAccount = UserConfig.selectedAccount;
        NotificationCenter.getInstance(observedAccount).addObserver(observer, NotificationCenter.didReceiveNewMessages);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (observedAccount >= 0) {
            NotificationCenter.getInstance(observedAccount).removeObserver(observer, NotificationCenter.didReceiveNewMessages);
            observedAccount = -1;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (event.getAction() == MotionEvent.ACTION_UP) {
            react(2);
            AndroidUtilities.vibrateCursor(this);
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(AndroidUtilities.dp(96), AndroidUtilities.dp(92));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = System.currentTimeMillis();
        float t = (now - born) / 1000f;
        float jump = 0;
        if (now - jumpAt < 600) {
            float k = (now - jumpAt) / 600f;
            jump = (float) Math.sin(Math.PI * k) * AndroidUtilities.dp(18);
        }
        boolean sleepy = now - lastTouch > 60_000;
        float bob = (float) Math.sin(t * (sleepy ? 1.2f : 2.4f)) * AndroidUtilities.dp(sleepy ? 1.5f : 3);
        String[] faces = FACES[kind()];
        String face = sleepy ? faces[4] : now - jumpAt < 1800 ? faces[mood == 2 ? 3 : mood == 1 ? 2 : 1] : faces[0];
        float cx = getWidth() / 2f;
        float baseY = getHeight() - AndroidUtilities.dp(10);
        canvas.save();
        float squash = now - jumpAt < 600 ? 1f : 1f + (float) Math.sin(t * 2.4f) * 0.03f;
        canvas.scale(1f / squash, squash, cx, baseY);
        canvas.drawText(face, cx, baseY - jump + bob, emoji);
        canvas.restore();
        if (say != null && now < sayUntil) {
            float w = bubbleText.measureText(say) + AndroidUtilities.dp(14);
            float top = AndroidUtilities.dp(2);
            rect.set(cx - w / 2, top, cx + w / 2, top + AndroidUtilities.dp(22));
            bubble.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            bubble.setShadowLayer(AndroidUtilities.dp(2), 0, AndroidUtilities.dp(1), 0x33000000);
            canvas.drawRoundRect(rect, AndroidUtilities.dp(11), AndroidUtilities.dp(11), bubble);
            bubbleText.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            canvas.drawText(say, cx, rect.centerY() + AndroidUtilities.dp(4), bubbleText);
        } else if (sleepy) {
            bubbleText.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            canvas.drawText("z z", cx + AndroidUtilities.dp(24), AndroidUtilities.dp(30) - bob * 2, bubbleText);
        }
        invalidateDelayed();
    }

    private void invalidateDelayed() {
        // плавно, но без лишней нагрузки: 30 кадров/с
        postInvalidateDelayed(33);
    }
}

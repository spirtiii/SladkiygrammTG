package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewOutlineProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.SladkiyYear;
import org.telegram.messenger.Utilities;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;

/** SladkiyGram: открытка «Итоги года». На экране и в картинке, которой делятся, рисуется одним и тем же кодом. */
public class SladkiyYearCard extends View {

    /** Размер картинки. Все числа ниже — в её пикселях. */
    public static final int W = 1080, H = 1920;

    private static final int GOLD = 0xFFFFCB52, TEXT = 0xFFFFFFFF, SUB = 0xFFBCD3CF, PANEL = 0xD10A2326, BAR = 0xFF6FA39C, INK = 0xFF17484B;
    private static final String[] IN_MONTH = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"};
    private static final String[] MONTH = {"Я", "Ф", "М", "А", "М", "И", "И", "А", "С", "О", "Н", "Д"};

    private final SladkiyYear.Result data;
    private boolean names = true;
    private Bitmap art;
    private float shown = 1f;
    private ValueAnimator animator;

    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public SladkiyYearCard(Context context, SladkiyYear.Result data) {
        super(context);
        this.data = data;
        setContentDescription("Итоги " + data.year + ": " + SladkiyYear.messages(data.total));
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), AndroidUtilities.dp(20));
            }
        });
        setClipToOutline(true);
        Utilities.globalQueue.postRunnable(() -> {
            Bitmap b = loadArt();
            AndroidUtilities.runOnUIThread(() -> {
                art = b;
                appear();
            });
        });
    }

    private static Bitmap loadArt() {
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("sladkiy_themes/year.webp")) {
            return BitmapFactory.decodeStream(in);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Имя того, кому писали чаще всего. */
    public void setNames(boolean show) {
        names = show;
        invalidate();
    }

    private void appear() {
        shown = 0;
        animator = ValueAnimator.ofFloat(0, 1).setDuration(1100);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) animator.end();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec), h = MeasureSpec.getSize(heightMeasureSpec);
        if (w * H > h * W) w = h * W / H;
        else h = w * H / W;
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(getWidth() / (float) W, getHeight() / (float) H);
        paint(canvas, shown);
        canvas.restore();
    }

    /** Готовая картинка. */
    public Bitmap render() {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        paint(new Canvas(b), 1f);
        return b;
    }

    private void paint(Canvas c, float progress) {
        c.drawColor(0xFF0B2B30);
        if (art != null) {
            rect.set(0, 0, W, H);
            c.drawBitmap(art, null, rect, picture);
        }
        write(c, "Мой " + data.year, 60, 394, 46, GOLD, true, W);
        write(c, SladkiyYear.number(Math.round(data.total * progress)), 54, 552, 168, TEXT, true, W - 108);
        write(c, SladkiyYear.plural(data.total, "сообщение отправлено", "сообщения отправлено", "сообщений отправлено"), 60, 616, 42, SUB, false, W);

        ArrayList<String[]> tiles = tiles();
        int rows = (tiles.size() + 1) / 2;
        for (int i = 0; i < tiles.size(); i++) {
            boolean wide = i == tiles.size() - 1 && i % 2 == 0; // последняя без пары — во всю ширину
            float x = 60 + (i % 2) * 490, y = 668 + (i / 2) * 184;
            tile(c, tiles.get(i), x, y, wide ? 960 : 470);
        }
        chart(c, 668 + rows * 184, progress);

        text.setTextAlign(Paint.Align.CENTER);
        write(c, "SladkiyGram", 470, 1884, 36, INK, true, W);
        text.setTextAlign(Paint.Align.LEFT);
    }

    /** Подпись, главное, уточнение. */
    private ArrayList<String[]> tiles() {
        ArrayList<String[]> t = new ArrayList<>();
        if (data.person != null) {
            t.add(new String[]{"Главный собеседник", names ? data.person : "секрет", SladkiyYear.messages(data.personCount)});
        }
        if (data.emoji != null) t.add(new String[]{"Любимый смайлик", data.emoji, SladkiyYear.number(data.emojiCount) + " " + SladkiyYear.plural(data.emojiCount, "раз", "раза", "раз")});
        if (data.day != 0) {
            Calendar d = Calendar.getInstance();
            d.setTimeInMillis(data.day);
            t.add(new String[]{"Самый болтливый день", d.get(Calendar.DAY_OF_MONTH) + " " + IN_MONTH[d.get(Calendar.MONTH)], SladkiyYear.messages(data.dayCount)});
        }
        if (data.voiceSeconds >= 60) {
            t.add(new String[]{"Наговорено голосом", duration(data.voiceSeconds), SladkiyYear.number(data.voices) + " " + SladkiyYear.plural(data.voices, "голосовое", "голосовых", "голосовых")});
        }
        if (t.size() < 4 && data.streak > 1) {
            t.add(new String[]{"На связи без перерыва", data.streak + " " + SladkiyYear.plural(data.streak, "день", "дня", "дней"), "подряд"});
        }
        return t;
    }

    private static String duration(int seconds) {
        int h = seconds / 3600, m = seconds % 3600 / 60;
        return h == 0 ? m + " мин" : m == 0 ? h + " ч" : h + " ч " + m + " мин";
    }

    private void panel(Canvas c, float x, float y, float w, float h) {
        fill.setColor(PANEL);
        rect.set(x, y, x + w, y + h);
        c.drawRoundRect(rect, 32, 32, fill);
    }

    private void tile(Canvas c, String[] t, float x, float y, float w) {
        panel(c, x, y, w, 164);
        write(c, t[0], x + 28, y + 46, 29, SUB, false, w - 56);
        write(c, t[1], x + 28, y + 97, 44, TEXT, true, w - 56);
        write(c, t[2], x + 28, y + 139, 29, SUB, false, w - 56);
    }

    /** Двенадцать месяцев. Цветом выделен только самый болтливый, у него же и число. */
    private void chart(Canvas c, float y, float progress) {
        panel(c, 60, y, 960, 262);
        write(c, "Сообщения по месяцам", 88, y + 46, 29, SUB, false, 860);
        int best = 0;
        for (int i = 1; i < 12; i++) if (data.months[i] > data.months[best]) best = i;
        float base = y + 212, step = 904f / 12, tall = 104, bar = 46;
        text.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 12; i++) {
            float cx = 88 + step * (i + 0.5f), h = data.months[best] == 0 ? 0 : tall * data.months[i] / data.months[best] * progress;
            fill.setColor(i == best ? GOLD : BAR);
            if (h >= 1) {
                c.save();
                c.clipRect(cx - bar / 2, base - h, cx + bar / 2, base);
                rect.set(cx - bar / 2, base - h, cx + bar / 2, base + 20); // скругляем только верх
                c.drawRoundRect(rect, 8, 8, fill);
                c.restore();
            }
            write(c, MONTH[i], cx, y + 244, 26, i == best ? TEXT : SUB, i == best, step);
            if (i == best && progress > 0.6f) write(c, SladkiyYear.number(data.months[i]), cx, base - h - 12, 28, TEXT, true, 300);
        }
        fill.setColor(0x33FFFFFF);
        c.drawRect(88, base, 992, base + 2, fill);
        text.setTextAlign(Paint.Align.LEFT);
    }

    private void write(Canvas c, String s, float x, float y, float size, int color, boolean bold, float max) {
        text.setTextSize(size);
        text.setColor(color);
        text.setTypeface(bold ? AndroidUtilities.bold() : null);
        c.drawText(TextUtils.ellipsize(s, text, max, TextUtils.TruncateAt.END).toString(), x, y, text);
    }
}

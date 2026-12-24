package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyClean;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

/**
 * SladkiyGram: экран «Чистое фото». Показывает, что нашлось, и даёт поправить: касание пятна открывает место обратно,
 * касание фото закрывает ещё одно, а если провести пальцем — прямоугольник. В фото попадает только то, что закрыто на экране.
 */
public class SladkiyCleanSheet extends Dialog {

    private final Bitmap photo;
    private final Utilities.Callback<Bitmap> done;
    private final ArrayList<SladkiyClean.Spot> spots = new ArrayList<>();
    private final Picture picture;
    private final TextView status, ready;
    private boolean searching = true, closed;

    /** {@code photo} остаётся у вызвавшего; {@code done} получает новую картинку, если что-то закрыли. */
    public SladkiyCleanSheet(Context context, Bitmap photo, Utilities.Callback<Bitmap> done) {
        super(context, R.style.TransparentDialog);
        this.photo = photo;
        this.done = done;

        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Color.BLACK);

        TextView title = text(context, 20, Color.WHITE, true);
        title.setText("Чистое фото");
        root.addView(title, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 20, 14, 20, 0));
        status = text(context, 15, 0xB3FFFFFF, false);
        status.setMaxLines(2);
        status.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(status, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 20, 42, 20, 0));

        picture = new Picture(context);
        root.addView(picture, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL, 0, 92, 0, 132));

        TextView hint = text(context, 14, 0x99FFFFFF, false);
        hint.setGravity(Gravity.CENTER);
        hint.setText("Коснись пятна, чтобы открыть его. Коснись фото или проведи пальцем, чтобы закрыть ещё");
        root.addView(hint, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM, 24, 0, 24, 76));

        TextView cancel = button(context, "Отмена", 0x1FFFFFFF, Color.WHITE);
        cancel.setOnClickListener(v -> dismiss());
        ready = button(context, "Готово", Color.WHITE, 0xFF111111);
        ready.setOnClickListener(v -> finish());
        LinearLayout buttons = new LinearLayout(context);
        buttons.addView(cancel, LayoutHelper.createLinear(0, 48, 1f, 0, 0, 4, 0));
        buttons.addView(ready, LayoutHelper.createLinear(0, 48, 1f, 4, 0, 0, 0));
        root.addView(buttons, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.BOTTOM, 16, 0, 16, 16));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(root);
        update();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window window = getWindow();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        setOnDismissListener(d -> closed = true);
        Utilities.globalQueue.postRunnable(() -> {
            ArrayList<SladkiyClean.Spot> found = SladkiyClean.find(photo);
            AndroidUtilities.runOnUIThread(() -> {
                if (!closed) found(found);
            });
        });
    }

    /** Найденное встаёт под то, что человек успел закрыть руками. */
    void found(ArrayList<SladkiyClean.Spot> found) {
        searching = false;
        spots.addAll(0, found);
        update();
    }

    private void update() {
        boolean any = false;
        for (SladkiyClean.Spot s : spots) any |= s.on;
        String names = SladkiyClean.names(spots);
        status.setText(searching ? "Ищу лица, карты, документы и пароли…" : !TextUtils.isEmpty(names) ? "Закрыто: " + names + ". Проверь, всё ли" : any ? "Закрыто то, что отмечено на фото" : spots.isEmpty() ? "Личного не нашлось. Проверь фото глазами" : "Всё открыто");
        ready.setEnabled(any);
        ready.animate().cancel();
        ready.setAlpha(any ? 1 : 0.4f);
        picture.invalidate();
    }

    private void finish() {
        ready.setEnabled(false);
        ArrayList<SladkiyClean.Spot> now = new ArrayList<>(spots);
        Utilities.globalQueue.postRunnable(() -> {
            Bitmap out = null;
            try {
                out = SladkiyClean.clean(photo, now);
            } catch (Throwable e) {
                FileLog.e(e);
            }
            Bitmap result = out;
            AndroidUtilities.runOnUIThread(() -> {
                if (closed) return;
                if (result == null) {
                    status.setText("Не хватило памяти на это фото");
                    ready.setEnabled(true);
                    return;
                }
                dismiss();
                done.run(result);
            });
        });
    }

    private static TextView text(Context context, int size, int color, boolean bold) {
        TextView v = new TextView(context);
        v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        v.setTextColor(color);
        if (bold) v.setTypeface(AndroidUtilities.bold());
        return v;
    }

    private static TextView button(Context context, String text, int back, int color) {
        TextView v = text(context, 16, color, true);
        v.setText(text);
        v.setGravity(Gravity.CENTER);
        v.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12), back, Theme.multAlpha(color, 0.12f)));
        return v;
    }

    /** Само фото с пятнами. */
    private class Picture extends View {
        private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private float scale, left, top, downX, downY;
        private SladkiyClean.Spot drawn; // прямоугольник под пальцем

        Picture(Context context) {
            super(context);
            line.setStyle(Paint.Style.STROKE);
            line.setColor(Color.WHITE);
            setContentDescription("Фото. Коснись места, чтобы закрыть или открыть его");
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            scale = Math.min((float) w / photo.getWidth(), (float) h / photo.getHeight());
            left = (w - photo.getWidth() * scale) / 2;
            top = (h - photo.getHeight() * scale) / 2;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.translate(left, top);
            canvas.scale(scale, scale);
            canvas.clipRect(0, 0, photo.getWidth(), photo.getHeight());
            canvas.drawBitmap(photo, 0, 0, image);
            for (SladkiyClean.Spot s : spots) if (s.on) SladkiyClean.draw(canvas, photo, s);
            for (SladkiyClean.Spot s : spots) if (!s.on) outline(canvas, s, true);
            if (drawn != null) outline(canvas, drawn, false);
            canvas.restore();
        }

        private void outline(Canvas canvas, SladkiyClean.Spot s, boolean dashed) {
            line.setStrokeWidth(dp(1.66f) / scale);
            line.setPathEffect(dashed ? new DashPathEffect(new float[]{dp(5) / scale, dp(4) / scale}, 0) : null);
            canvas.save();
            canvas.translate(s.cx, s.cy);
            canvas.rotate(s.angle);
            box.set(-s.w / 2, -s.h / 2, s.w / 2, s.h / 2);
            canvas.drawPath(SladkiyClean.shape(s, box), line);
            canvas.restore();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = (e.getX() - left) / scale, y = (e.getY() - top) / scale;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = x;
                    downY = y;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (drawn == null && Math.hypot(x - downX, y - downY) * scale < dp(12)) return true;
                    x = Math.max(0, Math.min(photo.getWidth(), x));
                    y = Math.max(0, Math.min(photo.getHeight(), y));
                    drawn = SladkiyClean.spot(SladkiyClean.OWN, Math.min(x, downX), Math.min(y, downY), Math.max(x, downX), Math.max(y, downY));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    if (drawn != null) {
                        if (Math.min(drawn.w, drawn.h) * scale > dp(6)) spots.add(drawn);
                        drawn = null;
                    } else {
                        tap(x, y);
                    }
                    performClick();
                    update();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    drawn = null;
                    invalidate();
                    return true;
            }
            return false;
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }

        private void tap(float x, float y) {
            for (int i = spots.size() - 1; i >= 0; i--) {
                SladkiyClean.Spot s = spots.get(i);
                if (!s.contains(x, y, dp(6) / scale)) continue;
                if (s.kind == SladkiyClean.OWN) spots.remove(i);
                else s.on = !s.on;
                return;
            }
            if (x < 0 || y < 0 || x > photo.getWidth() || y > photo.getHeight()) return;
            float r = dp(26) / scale;
            spots.add(SladkiyClean.spot(SladkiyClean.OWN, x - r, y - r, x + r, y + r));
        }
    }
}

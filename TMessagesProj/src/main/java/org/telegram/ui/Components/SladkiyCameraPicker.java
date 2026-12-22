package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyCallCamera;
import org.telegram.messenger.SladkiyCamera;
import org.telegram.messenger.SladkiyMaskEngine;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.Utilities;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** SladkiyGram: панель фильтров и масок поверх камеры. Выбор применяется сразу. */
public class SladkiyCameraPicker extends LinearLayout {

    private final Row filters, masks;

    public SladkiyCameraPicker(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(0, dp(10), 0, dp(8));
        setClickable(true); // касания не уходят в камеру
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xCC1C1C1E);
        background.setCornerRadius(dp(22));
        setBackground(background);
        setClipToOutline(true);
        filters = new Row(context, FILTER, SladkiyCamera.FILTERS, SladkiyCamera::filter, i -> SladkiyFeatures.put(SladkiyCamera.KEY_FILTER, i));
        masks = new Row(context, MASK, SladkiyCamera.MASKS, SladkiyCamera::mask, i -> SladkiyFeatures.put(SladkiyCamera.KEY_MASK, i));
        addView(filters, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 76));
        addView(masks, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 76, 0, 4, 0, 0));
        setVisibility(GONE);
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE && getTag() != null;
    }

    public void toggle() {
        if (isOpen()) hide(true);
        else show();
    }

    /** Для экрана настроек: панель видна всегда. */
    public void embed() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFF1C1C1E);
        setBackground(background);
        filters.update();
        masks.update();
        setVisibility(VISIBLE);
    }

    private void show() {
        setTag(1);
        filters.update();
        masks.update();
        animate().cancel();
        if (getVisibility() != VISIBLE) {
            setAlpha(0f);
            setTranslationY(dp(16));
            setVisibility(VISIBLE);
        }
        animate().alpha(1f).translationY(0).setDuration(200).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
    }

    public void hide(boolean animated) {
        if (getVisibility() != VISIBLE) return;
        setTag(null);
        animate().cancel();
        if (!animated) {
            setVisibility(GONE);
            return;
        }
        animate().alpha(0f).translationY(dp(16)).setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT)
                .withEndAction(() -> setVisibility(GONE)).start();
    }

    public static final int FILTER = 0, MASK = 1, BACKGROUND = 2;

    /** Строка с кружочками: фильтры, маски или фоны. Она же в панели звонка. */
    public static class Row extends HorizontalScrollView {
        private final IntSupplier current;
        private final LinearLayout list;

        public Row(Context context, int kind, String[] names, IntSupplier current, IntConsumer pick) {
            super(context);
            this.current = current;
            setHorizontalScrollBarEnabled(false);
            setClipToPadding(false);
            setPadding(dp(8), 0, dp(8), 0);
            list = new LinearLayout(context);
            addView(list);
            for (int i = 0; i < names.length; i++) {
                int index = i;
                Item item = new Item(context, kind, i, i == 0 ? "Нет" : names[i]);
                item.setContentDescription(names[i]);
                item.setOnClickListener(v -> {
                    pick.accept(index);
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    update();
                });
                list.addView(item, LayoutHelper.createLinear(64, LayoutHelper.MATCH_PARENT));
            }
        }

        public void update() {
            int now = current.getAsInt();
            for (int i = 0; i < list.getChildCount(); i++) list.getChildAt(i).setSelected(i == now);
        }
    }

    private static class Item extends LinearLayout {
        private final TextView label;
        private final Thumb thumb;

        Item(Context context, int kind, int index, String name) {
            super(context);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            thumb = new Thumb(context, kind, index);
            addView(thumb, LayoutHelper.createLinear(54, 54));
            label = new TextView(context);
            label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 11);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            label.setText(name);
            addView(label, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
            setSelected(false);
        }

        @Override
        public void setSelected(boolean selected) {
            super.setSelected(selected);
            label.setTextColor(selected ? 0xFFFFFFFF : 0xB3FFFFFF);
            thumb.invalidate();
        }
    }

    /** Кружок-образец: лицо на фоне заката, к нему применён фильтр или маска. */
    private static class Thumb extends View {
        private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int kind, index;
        private Bitmap bitmap, back;

        Thumb(Context context, int kind, int index) {
            super(context);
            this.kind = kind;
            this.index = index;
            ring.setStyle(Paint.Style.STROKE);
            ring.setColor(0xFFFFFFFF);
            ring.setStrokeWidth(dp(2));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            if (w <= 0) return;
            if (bitmap == null || bitmap.getWidth() != w) bitmap = sample(w);
            canvas.drawBitmap(bitmap, 0, 0, image);
            if (((View) getParent()).isSelected()) {
                canvas.drawCircle(w / 2f, w / 2f, w / 2f - dp(1), ring);
            }
        }

        private void drawBack(Canvas c, int w, Paint p) {
            if (index == 1) { // размытая комната
                p.setShader(new LinearGradient(0, 0, w, w, new int[]{0xFF6E7FA8, 0xFFCDB9D8, 0xFFE7C9A8}, null, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, w, p);
            } else if (index == 0) {
                p.setShader(null);
                p.setColor(0xFFCBD3DE);
                c.drawRect(0, 0, w, w, p);
                p.setColor(0xFF9FB4CF);
                c.drawRect(w * 0.16f, w * 0.16f, w * 0.42f, w * 0.5f, p); // окно
                p.setColor(0xFFB08D6E);
                c.drawRect(w * 0.6f, w * 0.3f, w * 0.95f, w * 0.36f, p); // полка
            } else if (back != null) {
                float h = w * back.getHeight() / (float) back.getWidth();
                c.drawBitmap(back, null, new RectF(0, (w - h) * 0.3f, w, (w - h) * 0.3f + h), image);
            } else {
                p.setShader(null);
                p.setColor(0x33FFFFFF);
                c.drawRect(0, 0, w, w, p);
                Utilities.globalQueue.postRunnable(() -> {
                    Bitmap b = SladkiyCallCamera.thumb(index);
                    AndroidUtilities.runOnUIThread(() -> {
                        if (b == null) return;
                        back = b;
                        bitmap = null;
                        invalidate();
                    });
                });
            }
        }

        /** Готовая картинка маски на кукле. */
        private void drawFace(Canvas c, int w) {
            if (back != null) {
                c.drawBitmap(back, null, new RectF(0, 0, w, w), image);
                return;
            }
            c.drawColor(0x33FFFFFF);
            Utilities.globalQueue.postRunnable(() -> {
                Bitmap b = SladkiyMaskEngine.thumb(index);
                AndroidUtilities.runOnUIThread(() -> {
                    if (b == null) return;
                    back = b;
                    bitmap = null;
                    invalidate();
                });
            });
        }

        private Bitmap sample(int w) {
            Bitmap b = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Path circle = new Path();
            circle.addCircle(w / 2f, w / 2f, w / 2f - dp(4), Path.Direction.CW);
            c.clipPath(circle);
            ColorMatrix matrix = kind != FILTER ? null : SladkiyCamera.colorMatrix(index);
            ColorFilter filter = matrix == null ? null : new ColorMatrixColorFilter(matrix);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColorFilter(filter);
            p.setShader(new LinearGradient(0, 0, 0, w, 0xFF6FB6E8, 0xFFF2B07C, Shader.TileMode.CLAMP));
            if (kind == MASK && index != 0) {
                drawFace(c, w);
                return b;
            }
            if (kind == BACKGROUND) drawBack(c, w, p);
            else c.drawRect(0, 0, w, w, p);
            p.setShader(null);
            float cx = w / 2f, cy = w * 0.55f, d = w * 0.18f;
            p.setColor(0xFF3E7D5A);
            c.drawOval(cx - w * 0.4f, w * 0.8f, cx + w * 0.4f, w * 1.3f, p);
            p.setColor(0xFFE8B08D);
            c.drawOval(cx - d * 1.25f, cy - d * 1.3f, cx + d * 1.25f, cy + d * 1.8f, p);
            p.setColor(0xFF33261F);
            c.drawCircle(cx - d / 2, cy, d * 0.12f, p);
            c.drawCircle(cx + d / 2, cy, d * 0.12f, p);
            return b;
        }
    }
}

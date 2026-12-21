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
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.SladkiyCamera;
import org.telegram.messenger.SladkiyFeatures;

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
        filters = new Row(context, false);
        masks = new Row(context, true);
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

    private static class Row extends HorizontalScrollView {
        private final boolean mask;
        private final LinearLayout list;

        Row(Context context, boolean mask) {
            super(context);
            this.mask = mask;
            setHorizontalScrollBarEnabled(false);
            setClipToPadding(false);
            setPadding(dp(8), 0, dp(8), 0);
            list = new LinearLayout(context);
            addView(list);
            String[] names = mask ? SladkiyCamera.MASKS : SladkiyCamera.FILTERS;
            for (int i = 0; i < names.length; i++) {
                int index = i;
                Item item = new Item(context, mask, i, i == 0 ? "Нет" : names[i]);
                item.setContentDescription(names[i]);
                item.setOnClickListener(v -> {
                    SladkiyFeatures.put(mask ? SladkiyCamera.KEY_MASK : SladkiyCamera.KEY_FILTER, index);
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    update();
                });
                list.addView(item, LayoutHelper.createLinear(64, LayoutHelper.MATCH_PARENT));
            }
        }

        void update() {
            int current = mask ? SladkiyCamera.mask() : SladkiyCamera.filter();
            for (int i = 0; i < list.getChildCount(); i++) list.getChildAt(i).setSelected(i == current);
        }
    }

    private static class Item extends LinearLayout {
        private final TextView label;
        private final Thumb thumb;

        Item(Context context, boolean mask, int index, String name) {
            super(context);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            thumb = new Thumb(context, mask, index);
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
        private final boolean mask;
        private final int index;
        private Bitmap bitmap;

        Thumb(Context context, boolean mask, int index) {
            super(context);
            this.mask = mask;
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

        private Bitmap sample(int w) {
            Bitmap b = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Path circle = new Path();
            circle.addCircle(w / 2f, w / 2f, w / 2f - dp(4), Path.Direction.CW);
            c.clipPath(circle);
            ColorMatrix matrix = mask ? null : SladkiyCamera.colorMatrix(index);
            ColorFilter filter = matrix == null ? null : new ColorMatrixColorFilter(matrix);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColorFilter(filter);
            p.setShader(new LinearGradient(0, 0, 0, w, 0xFF6FB6E8, 0xFFF2B07C, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, w, p);
            p.setShader(null);
            float cx = w / 2f, cy = w * 0.55f, d = w * 0.18f;
            p.setColor(0xFF3E7D5A);
            c.drawOval(cx - w * 0.4f, w * 0.8f, cx + w * 0.4f, w * 1.3f, p);
            p.setColor(0xFFE8B08D);
            c.drawOval(cx - d * 1.25f, cy - d * 1.3f, cx + d * 1.25f, cy + d * 1.8f, p);
            p.setColor(0xFF33261F);
            c.drawCircle(cx - d / 2, cy, d * 0.12f, p);
            c.drawCircle(cx + d / 2, cy, d * 0.12f, p);
            if (mask) SladkiyCamera.drawMask(c, index, cx, cy, d);
            return b;
        }
    }
}

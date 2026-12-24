package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.LauncherIconController;

import java.util.ArrayList;

/** SladkiyGram: выбор иконки приложения. Сверху та, что подходит к теме, потом все остальные. */
public final class SladkiyIconSheet {

    private static final int COLUMNS = 4, SIDE = 60, CELL = SIDE + 46;

    public static void show(BaseFragment fragment, Runnable changed) {
        Context context = fragment.getParentActivity();
        if (context == null) return;
        BottomSheet[] sheet = new BottomSheet[1];
        NestedScrollView scroll = new NestedScrollView(context);
        scroll.addView(content(context, icon -> {
            sheet[0].dismiss();
            if (LauncherIconController.isEnabled(icon)) return;
            LauncherIconController.setIcon(icon);
            if (changed != null) changed.run();
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_APP_ICON, icon);
        }), LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));
        sheet[0] = new BottomSheet.Builder(context, false, fragment.getResourceProvider()).setCustomView(scroll).create();
        fragment.showDialog(sheet[0]);
    }

    private static View content(Context context, Utilities.Callback<LauncherIconController.LauncherIcon> pick) {
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12), 0, dp(12), dp(12));

        TextView title = new TextView(context);
        title.setText("Иконка приложения");
        title.setTextSize(20);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        list.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 10, 18, 10, 4));

        TextView note = new TextView(context);
        note.setText("После смены ярлык может пропасть с рабочего стола. Тогда достань его снова из списка приложений.");
        note.setTextSize(14);
        note.setTextColor(Theme.getColor(Theme.key_dialogTextGray3));
        list.addView(note, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 10, 0, 10, 14));

        ArrayList<LauncherIconController.LauncherIcon> icons = new ArrayList<>();
        LauncherIconController.LauncherIcon fits = LauncherIconController.ofTheme();
        if (fits != null) icons.add(fits);
        for (LauncherIconController.LauncherIcon icon : LauncherIconController.LauncherIcon.values()) {
            if (icon != fits) icons.add(icon);
        }

        LinearLayout row = null;
        for (LauncherIconController.LauncherIcon icon : icons) {
            if (row == null || row.getChildCount() == COLUMNS) {
                row = new LinearLayout(context);
                list.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, CELL));
            }
            Cell cell = new Cell(context, icon);
            cell.setOnClickListener(v -> pick.run(icon));
            row.addView(cell, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        }
        while (row != null && row.getChildCount() < COLUMNS) {
            row.addView(new View(context), LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        }

        return list;
    }

    /** Видимая часть слоёв иконки: у адаптивной иконки она в середине, две трети стороны. */
    private static Bitmap compose(Resources res, LauncherIconController.LauncherIcon icon, int side) {
        Bitmap result = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF to = new RectF(-side / 4f, -side / 4f, side * 1.25f, side * 1.25f);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        for (int layer : new int[]{icon.background, icon.foreground}) {
            Bitmap b = BitmapFactory.decodeResource(res, layer, options);
            if (b == null) continue;
            canvas.drawBitmap(b, null, to, paint);
            b.recycle();
        }
        return result;
    }

    private static class Cell extends View {
        private final LauncherIconController.LauncherIcon icon;
        private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final boolean selected;
        private Bitmap bitmap;

        Cell(Context context, LauncherIconController.LauncherIcon icon) {
            super(context);
            this.icon = icon;
            selected = LauncherIconController.isEnabled(icon);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(dp(2));
            label.setTextAlign(Paint.Align.CENTER);
            label.setTypeface(AndroidUtilities.bold());
            setContentDescription("Иконка «" + icon.sgName() + "»");
            StateListAnimator press = new StateListAnimator();
            press.addState(new int[]{android.R.attr.state_pressed}, scale(0.95f));
            press.addState(new int[]{}, scale(1f));
            setStateListAnimator(press);
            Resources res = context.getResources();
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    Bitmap b = compose(res, icon, dp(SIDE));
                    AndroidUtilities.runOnUIThread(() -> {
                        bitmap = b;
                        shade();
                        invalidate();
                    });
                } catch (Throwable e) {
                    FileLog.e(e);
                }
            });
        }

        private ObjectAnimator scale(float to) {
            return ObjectAnimator.ofPropertyValuesHolder(this, PropertyValuesHolder.ofFloat(SCALE_X, to), PropertyValuesHolder.ofFloat(SCALE_Y, to)).setDuration(120);
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.RadioButton");
            info.setCheckable(true);
            info.setChecked(selected);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            shade();
        }

        private void shade() {
            if (getWidth() == 0) return;
            float left = (getWidth() - dp(SIDE)) / 2f;
            rect.set(left, dp(6), left + dp(SIDE), dp(6 + SIDE));
            if (bitmap == null) return;
            BitmapShader shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setTranslate(rect.left, rect.top);
            shader.setLocalMatrix(m);
            art.setShader(shader);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (bitmap == null) art.setColor(Theme.getColor(Theme.key_dialogSearchBackground));
            canvas.drawRoundRect(rect, dp(18), dp(18), art);
            int color = Theme.getColor(selected ? Theme.key_dialogTextBlue2 : Theme.key_dialogTextBlack);
            if (selected) {
                ring.setColor(color);
                canvas.drawRoundRect(rect.left - dp(4), rect.top - dp(4), rect.right + dp(4), rect.bottom + dp(4), dp(22), dp(22), ring);
            }
            label.setColor(color);
            SladkiyThemePicker.title(canvas, icon.sgName(), rect.centerX(), rect.bottom + dp(20), getWidth() - dp(4), label);
        }
    }
}

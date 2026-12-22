package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.SladkiyHome;
import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram: кусочек главного экрана в настройках: обои темы и три чата с украшениями, всё как будет на самом деле. */
public class SladkiyHomePreview extends FrameLayout {

    private static final int ROW = 66;
    public static final int HEIGHT = ROW * 3 + 28;

    private static final String[][] CHATS = {
            {"Маша", "Скинула рецепт пирога", "14:20"},
            {"Друзья", "Лёша: кто сегодня за чипсы?", "13:05"},
            {"Мама", "Не забудь шапку", "Вчера"}};
    private static final int[][] AVATARS = {{0xFFFF885E, 0xFFFF516A}, {0xFF82B1FF, 0xFF665FFF}, {0xFFA0DE7E, 0xFF54CB68}};

    private final Rows rows;

    public SladkiyHomePreview(Context context) {
        super(context);
        FrameLayout screen = new FrameLayout(context);
        screen.setClipToOutline(true);
        screen.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
            }
        });
        screen.addView(new SladkiyHome(context), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        screen.addView(rows = new Rows(context), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        addView(screen, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, 0, 16, 10, 16, 10));
        setContentDescription("Пример главного экрана");
    }

    private static class Rows extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint name = new TextPaint(Paint.ANTI_ALIAS_FLAG), text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF avatar = new RectF();

        Rows(Context context) {
            super(context);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(dp(1));
            name.setTypeface(AndroidUtilities.bold());
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean rtl = LocaleController.isRTL;
            int decor = SladkiyHome.decor();
            float w = getWidth(), row = dp(ROW);
            name.setColor(Theme.getColor(Theme.key_chats_name));
            for (int i = 0; i < CHATS.length; i++) {
                String[] chat = CHATS[i];
                canvas.save();
                canvas.translate(0, dp(4) + i * row);
                if (decor == 2) SladkiyHome.behind(canvas, w, row, i + 4, rtl);
                float size = dp(48), x = rtl ? w - dp(11) - size : dp(11), y = (row - size) / 2;
                avatar.set(x, y, x + size, y + size);
                fill.setShader(new LinearGradient(0, y, 0, y + size, AVATARS[i][0], AVATARS[i][1], Shader.TileMode.CLAMP));
                canvas.drawOval(avatar, fill);
                text.setTextAlign(Paint.Align.CENTER);
                text.setTypeface(AndroidUtilities.bold());
                text.setTextSize(dp(20));
                text.setColor(0xFFFFFFFF);
                canvas.drawText(chat[0].substring(0, 1), avatar.centerX(), avatar.centerY() + dp(7), text);
                if (decor == 1) SladkiyHome.sticker(canvas, avatar, i + 4, rtl, 0);
                float left = dp(72);
                name.setTextSize(dp(16));
                text.setTextSize(dp(14));
                text.setTypeface(null);
                name.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
                text.setTextAlign(name.getTextAlign());
                text.setColor(Theme.getColor(Theme.key_chats_message));
                canvas.drawText(chat[0], rtl ? w - left : left, dp(28), name);
                canvas.drawText(chat[1], rtl ? w - left : left, dp(50), text);
                text.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT);
                text.setTextSize(dp(12));
                text.setColor(Theme.getColor(Theme.key_chats_date));
                canvas.drawText(chat[2], rtl ? dp(12) : w - dp(12), dp(27), text);
                if (i < CHATS.length - 1) {
                    line.setColor(Theme.getColor(Theme.key_divider));
                    canvas.drawLine(rtl ? 0 : left, row, rtl ? w - left : w, row, line);
                }
                canvas.restore();
            }
            line.setColor(Theme.getColor(Theme.key_divider));
            canvas.drawRoundRect(dp(0.5f), dp(0.5f), w - dp(0.5f), getHeight() - dp(0.5f), dp(16), dp(16), line);
        }
    }
}

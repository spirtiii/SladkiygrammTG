package org.telegram.messenger;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;

/** SladkiyGram: надпись в шапке вместо логотипа Telegram (свой текст и цвет — в настройках). */
public class SladkiyLogoDrawable extends Drawable {

    private final TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private String text;
    private int version = -1;
    private int shaderFor = -1;

    public SladkiyLogoDrawable() {
        paint.setTypeface(AndroidUtilities.bold());
        paint.setTextSize(AndroidUtilities.dp(20));
        paint.setColor(0xFFFFFFFF);
        refresh();
    }

    private void refresh() {
        if (version == SladkiyCustom.cacheVersion && text != null) return;
        version = SladkiyCustom.cacheVersion;
        text = SladkiyCustom.headerTitle();
        shaderFor = -1;
    }

    @Override
    public void draw(Canvas canvas) {
        refresh();
        Rect b = getBounds();
        int c = SladkiyCustom.logoColor();
        int[] colors = SladkiyCustom.LOGO_COLORS[c];
        float w = paint.measureText(text);
        paint.setColorFilter(colors == null ? themeFilter : null);
        if (colors == null) {
            paint.setShader(null);
        } else if (shaderFor != c * 100000 + (int) w + b.left) {
            shaderFor = c * 100000 + (int) w + b.left;
            paint.setShader(new LinearGradient(b.left, 0, b.left + w, 0, colors, null, Shader.TileMode.CLAMP));
        }
        float y = b.exactCenterY() - (paint.descent() + paint.ascent()) / 2f;
        canvas.drawText(text, b.left, y, paint);
    }

    @Override
    public int getIntrinsicWidth() {
        refresh();
        return (int) Math.ceil(paint.measureText(text));
    }

    @Override
    public int getIntrinsicHeight() {
        return AndroidUtilities.dp(22);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        themeFilter = colorFilter;
    }

    private ColorFilter themeFilter;

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

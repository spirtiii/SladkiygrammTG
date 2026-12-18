package org.telegram.messenger;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;

/** SladkiyGram: надпись «SladkiyGram» вместо картинки-логотипа Telegram. */
public class SladkiyLogoDrawable extends Drawable {

    private static final String TEXT = "SladkiyGram";
    private final TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);

    public SladkiyLogoDrawable() {
        paint.setTypeface(AndroidUtilities.bold());
        paint.setTextSize(AndroidUtilities.dp(20));
        paint.setColor(0xFFFFFFFF);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float y = b.exactCenterY() - (paint.descent() + paint.ascent()) / 2f;
        canvas.drawText(TEXT, b.left, y, paint);
    }

    @Override
    public int getIntrinsicWidth() {
        return (int) Math.ceil(paint.measureText(TEXT));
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
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

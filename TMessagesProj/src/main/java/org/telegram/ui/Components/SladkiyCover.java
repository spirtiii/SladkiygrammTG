package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SladkiyCandy;
import org.telegram.messenger.SladkiyMusic;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram: обложка песни. Пока картинки нет, вместо неё конфета на фоне в цвет темы, у каждой песни свой оттенок. */
public class SladkiyCover {

    private final ImageReceiver image;
    private final Paint back = new Paint(Paint.ANTI_ALIAS_FLAG), candy = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme.ResourcesProvider provider;
    private MessageObject message;
    private long id;
    private int shadeOf;
    private float shadeSize;

    public SladkiyCover(View parent, Theme.ResourcesProvider provider) {
        this.provider = provider;
        image = new ImageReceiver(parent);
        candy.setColor(0xE6FFFFFF);
    }

    public MessageObject message() {
        return message;
    }

    /** big — картинка для большой обложки: из самого файла, если песня играет. */
    public void set(MessageObject m, boolean big) {
        AudioInfo info = big && m != null && MediaController.getInstance().isPlayingMessage(m) ? MediaController.getInstance().getAudioInfo() : null;
        Bitmap own = info == null ? null : info.getCover();
        if (m == message && own == null && image.getImageLocation() != null) return;
        message = m;
        id = SladkiyMusic.id(m);
        if (m == null) {
            image.setImageBitmap((Drawable) null);
            return;
        }
        if (own != null) {
            image.setImageBitmap(own);
            return;
        }
        TLRPC.Document document = m.getDocument();
        TLRPC.PhotoSize size = document == null ? null : FileLoader.getClosestPhotoSizeWithSize(document.thumbs, big ? 360 : 90);
        ImageLocation thumb = size instanceof TLRPC.TL_photoSize || size instanceof TLRPC.TL_photoSizeProgressive ? ImageLocation.getForDocument(size, document) : null;
        String art = m.getArtworkUrl(!big), small = m.getArtworkUrl(true);
        if (thumb == null && big && small != null) thumb = ImageLocation.getForPath(small);
        String filter = big ? null : "48_48";
        if (big && art != null) image.setImage(ImageLocation.getForPath(art), null, thumb, null, null, 0, null, m, 1);
        else if (thumb != null) image.setImage(thumb, filter, null, null, null, 0, null, m, 1);
        else if (art != null) image.setImage(ImageLocation.getForPath(art), filter, null, null, null, 0, null, m, 1);
        else image.setImageBitmap((Drawable) null);
    }

    public void attach() {
        image.onAttachedToWindow();
    }

    public void detach() {
        image.onDetachedFromWindow();
    }

    public void draw(Canvas canvas, RectF at, float radius, float alpha) {
        if (alpha <= 0) return;
        if (!image.hasBitmapImage() || image.getCurrentAlpha() < 1 || alpha < 1) fallback(canvas, at, radius, alpha);
        if (!image.hasBitmapImage()) return;
        image.setRoundRadius((int) radius);
        image.setImageCoords(at.left, at.top, at.width(), at.height());
        image.setAlpha(alpha);
        image.draw(canvas);
    }

    private void fallback(Canvas canvas, RectF at, float radius, float alpha) {
        int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon, provider);
        if (shadeOf != accent || shadeSize != at.width()) {
            shadeOf = accent;
            shadeSize = at.width();
            int[] p = SladkiyCandy.palette(accent);
            back.setShader(new LinearGradient(0, 0, at.width(), at.height(), p[0], p[1], Shader.TileMode.CLAMP));
        }
        int n = (int) ((id * 0x9E3779B97F4A7C15L) >>> 40);
        canvas.save();
        canvas.translate(at.left, at.top);
        back.setAlpha((int) (255 * alpha));
        canvas.drawRoundRect(0, 0, at.width(), at.height(), radius, radius, back);
        candy.setAlpha((int) (230 * alpha));
        SladkiyCandy.drawFlat(canvas, at.width() / 2, at.height() / 2, at.width() * 0.145f, SladkiyCandy.REST + n % 50 - 25, candy);
        canvas.restore();
    }

    /** Полоски поверх обложки: эта песня сейчас играет. */
    public static void bars(Canvas canvas, RectF at, float radius, Paint paint, boolean playing, long time) {
        paint.setColor(0x80000000);
        canvas.drawRoundRect(at, radius, radius, paint);
        paint.setColor(0xFFFFFFFF);
        float w = dp(3), gap = dp(3), x = at.centerX() - (w * 3 + gap * 2) / 2, base = at.centerY() + dp(8);
        for (int i = 0; i < 3; i++) {
            float h = playing ? dp(5) + dp(11) * (float) (0.5 + 0.5 * Math.sin(time / (170.0 + i * 37) + i * 2.1)) : dp(4) + dp(3) * (i % 2);
            canvas.drawRoundRect(x, base - h, x + w, base, w / 2, w / 2, paint);
            x += w + gap;
        }
    }
}

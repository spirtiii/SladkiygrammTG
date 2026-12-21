package org.telegram.messenger.camera;

import android.graphics.*;
import android.content.SharedPreferences;
import android.util.AtomicFile;
import org.telegram.messenger.MessagesController;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Fixed, centre-aligned masks. Video effects are compiled into the existing GPU pass. */
public final class SladkiyCamera {
    public static final String[] FILTERS = {"Оригинал", "Тёплый свет", "Прохлада", "Монохром"};
    public static final String[] MASKS = {"Без маски", "Котик", "Сердечки"};
    private final int filter, mask;

    public SladkiyCamera() {
        filter = choice(false);
        mask = choice(true);
    }

    public static int choice(boolean mask) {
        SharedPreferences p = MessagesController.getGlobalMainSettings();
        int i = p.getInt(mask ? "sgMask" : "sgFilter", 0);
        return i >= 0 && i < (mask ? MASKS : FILTERS).length ? i : 0;
    }

    public static void select(boolean mask, int index) {
        MessagesController.getGlobalMainSettings().edit().putInt(mask ? "sgMask" : "sgFilter", index).apply();
    }

    public boolean active() { return mask != 0 || filter != 0; }

    public static String shader(String source, String coords) {
        SladkiyCamera settings = new SladkiyCamera();
        if (!settings.active()) return source;
        String effect = "";
        if (settings.filter == 1) effect = "c = c * vec3(1.06,1.01,0.92) + vec3(0.028,0.012,0.0);";
        if (settings.filter == 2) effect = "c = c * vec3(0.91,1.02,1.07) + vec3(0.0,0.012,0.028);";
        if (settings.filter == 3) effect = "c = vec3(dot(c,vec3(0.299,0.587,0.114)));";
        if (settings.mask != 0) {
            effect += "mediump vec2 p = " + coords + " - vec2(.5); p.x = abs(p.x);";
            if (settings.mask == 1) {
                effect += "mediump float x = p.x - .20; mediump float y = p.y + .10;"
                        + "mediump float w = min(abs(y),min(abs(y-.033-.2*x),abs(y+.033+.2*x)));"
                        + "c=mix(c,vec3(1.0,.92,.97),(1.-smoothstep(.002,.006,w))*(1.-smoothstep(.092,.096,abs(x))));"
                        + "c=mix(c,vec3(1.,.51,.67),1.-smoothstep(.033,.037,length((p+vec2(0.,.062))*vec2(1.,1.4))));";
            } else {
                effect += "mediump vec2 h=(p-vec2(.225,-.09))*16.;"
                        + "h.y-=.65*sqrt(h.x);"
                        + "c=mix(c,vec3(1.,.24,.49),.88*(1.-smoothstep(.8,.87,length(h))));";
            }
        }
        int end = source.lastIndexOf('}');
        if ("vScreenTextureCoord".equals(coords) && !source.contains("varying vec2 vScreenTextureCoord")) {
            source = source.replace("void main()", "varying vec2 vScreenTextureCoord;\nvoid main()");
            end = source.lastIndexOf('}');
        }
        return source.substring(0, end) + "\n{ mediump vec3 c = gl_FragColor.rgb;" + effect + "gl_FragColor.rgb = clamp(c,0.,1.); }\n}\n";
    }

    /** Bake rotation, reflection, colour and mask into one output bitmap off the UI thread. */
    void save(byte[] jpeg, File output, int degrees, boolean mirror) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, opts);
        opts.inSampleSize = 1;
        while ((long) opts.outWidth * opts.outHeight / opts.inSampleSize / opts.inSampleSize > 6000000L) opts.inSampleSize *= 2;
        opts.inJustDecodeBounds = false;
        Bitmap input = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, opts);
        if (input == null) throw new IOException("Cannot decode photo");
        boolean rotate = degrees == 90 || degrees == 270;
        int w = rotate ? input.getHeight() : input.getWidth(), h = rotate ? input.getWidth() : input.getHeight();
        Bitmap target = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(target);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            if (filter != 0) {
                ColorMatrix colors = new ColorMatrix();
                if (filter == 1) colors.set(new float[]{1.06f,0,0,0,7, 0,1.01f,0,0,3, 0,0,.92f,0,0, 0,0,0,1,0});
                if (filter == 2) colors.set(new float[]{.91f,0,0,0,0, 0,1.02f,0,0,3, 0,0,1.07f,0,7, 0,0,0,1,0});
                if (filter == 3) colors.setSaturation(0);
                paint.setColorFilter(new ColorMatrixColorFilter(colors));
            }
            canvas.save();
            canvas.translate(w / 2f, h / 2f);
            if (mirror) canvas.scale(-1, 1);
            if (degrees > 0) canvas.rotate(degrees);
            canvas.drawBitmap(input, -input.getWidth()/2f, -input.getHeight()/2f, paint);
            canvas.restore();
            paint.setColorFilter(null);
            canvas.scale(w, h);
            paint.setStrokeWidth(.007f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (int side = 0; side < 2; side++) {
                if (mask == 1) {
                    paint.setColor(0xffff83ab);
                    canvas.drawOval(new RectF(.465f,.537f,.535f,.587f), paint);
                    paint.setColor(0xffffebf7);
                    for (int i = -1; i <= 1; i++) canvas.drawLine(.61f,.6f+i*.015f,.79f,.6f+i*.052f,paint);
                } else if (mask == 2) {
                    paint.setColor(0xe0ff3d7d);
                    Path heart = new Path();
                    heart.moveTo(.725f,.644f);
                    heart.cubicTo(.606f,.56f,.697f,.516f,.725f,.553f);
                    heart.cubicTo(.753f,.516f,.844f,.56f,.725f,.644f);
                    canvas.drawPath(heart, paint);
                }
                canvas.scale(-1,1,.5f,.5f);
            }
            AtomicFile file = new AtomicFile(output);
            FileOutputStream stream = file.startWrite();
            try {
                if (!target.compress(Bitmap.CompressFormat.JPEG, 94, stream)) throw new IOException("Cannot save photo");
                file.finishWrite(stream);
            } catch (IOException | RuntimeException e) {
                file.failWrite(stream);
                throw e;
            }
        } finally {
            input.recycle();
            target.recycle();
        }
    }
}

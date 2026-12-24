package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * SladkiyGram: перевод текста прямо на фото. Текст находит и переводит телефон (ML Kit), в сеть картинка не уходит.
 * Каждая надпись закрашивается цветом фона вокруг неё, а сверху ложится перевод того же размера, цвета и наклона.
 * Понимает латиницу: немецкий, английский, французский, польский, турецкий и другие.
 */
public final class SladkiyPhotoText {

    private static final int SIDE = 2560; // больше читать незачем, а мелкий текст ещё виден
    private static final Pattern LETTERS = Pattern.compile("\\p{L}{2,}"), LINK = Pattern.compile("^(https?://|www\\.)?[\\w.-]+\\.[a-z]{2,}(/\\S*)?$|^\\S+@\\S+$", Pattern.CASE_INSENSITIVE);

    private SladkiyPhotoText() {
    }

    /** Надпись на фото: середина, размер и наклон в пикселях картинки. */
    static final class Label {
        String text, translation;
        float cx, cy, w, h, angle;
        int rows = 1;
    }

    public interface Done {
        /** Главный поток. Либо картинка с переводом, либо причина, почему её нет. */
        void done(Bitmap picture, String problem);
    }

    // ===================== чтение =====================

    private static volatile TextRecognizer recognizer;

    /** Весь текст на картинке. Главный поток; {@code null} — прочитать не вышло. */
    public static void read(Bitmap picture, Utilities.Callback<Text> done) {
        try {
            if (recognizer == null) recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            recognizer.process(InputImage.fromBitmap(picture, 0)).addOnSuccessListener(done::run).addOnFailureListener(e -> {
                FileLog.e(e);
                done.run(null);
            });
        } catch (Throwable e) {
            FileLog.e(e);
            done.run(null);
        }
    }

    /** То же самое, но сразу и не в главном потоке: для «Чистого фото». */
    static Text readNow(Bitmap picture) throws Exception {
        if (recognizer == null) recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        return Tasks.await(recognizer.process(InputImage.fromBitmap(picture, 0)));
    }

    /** {@code path} — файл фото, если он есть на телефоне; {@code shown} — то, что сейчас на экране. */
    public static void translate(String path, Bitmap shown, Done done) {
        String to = SladkiyCaptions.language();
        Utilities.globalQueue.postRunnable(() -> {
            Bitmap picture = null;
            try {
                Bitmap from = path != null ? ImageLoader.loadBitmap(path, null, SIDE, SIDE, true) : null;
                if (from == null) from = shown;
                if (from != null && !from.isRecycled()) picture = from.copy(Bitmap.Config.ARGB_8888, true);
            } catch (Throwable e) {
                FileLog.e(e);
            }
            Bitmap ready = picture;
            AndroidUtilities.runOnUIThread(() -> {
                if (ready == null) {
                    done.done(null, "Фото ещё не загрузилось");
                    return;
                }
                read(ready, text -> {
                    List<Label> labels = text == null ? new ArrayList<>() : labels(text);
                    if (labels.isEmpty()) {
                        done.done(null, "Не вижу здесь текста. Понимаю латиницу: немецкий, английский, польский и другие");
                        return;
                    }
                    StringBuilder all = new StringBuilder();
                    for (Label l : labels) all.append(l.text).append('\n');
                    LanguageDetector.detectLanguage(all.toString(), lng -> {
                        String from = SladkiyCaptions.norm(lng);
                        if (from == null || "und".equals(from)) done.done(null, "Не узнал язык. Попробуй фото почётче");
                        else if (from.equals(to)) done.done(null, "Этот текст уже на твоём языке");
                        else translate(ready, labels, from, to, done);
                    }, e -> done.done(null, "Не узнал язык. Попробуй фото почётче"));
                });
            });
        });
    }

    private static void translate(Bitmap picture, List<Label> labels, String from, String to, Done done) {
        int[] left = {labels.size()};
        for (Label l : labels) {
            SladkiyTranslate.onDevice(l.text, from, to, result -> {
                l.translation = result;
                if (--left[0] > 0) return;
                boolean any = false;
                for (Label x : labels) any |= x.translation != null;
                if (!any) {
                    done.done(null, "Не получилось перевести. Один раз нужен интернет, чтобы скачать язык");
                    return;
                }
                Utilities.globalQueue.postRunnable(() -> {
                    Bitmap drawn = null;
                    try {
                        drawn = draw(picture, labels);
                    } catch (Throwable e) {
                        FileLog.e(e);
                    }
                    Bitmap out = drawn;
                    AndroidUtilities.runOnUIThread(() -> done.done(out, out == null ? "Не хватило памяти на эту картинку" : null));
                });
            });
        }
    }

    // ===================== разбор =====================

    private static List<Label> labels(Text text) {
        ArrayList<Label> out = new ArrayList<>();
        for (Text.TextBlock block : text.getTextBlocks()) {
            List<Text.Line> lines = block.getLines();
            if (lines.size() > 1 && isParagraph(lines)) {
                StringBuilder s = new StringBuilder();
                for (Text.Line line : lines) join(s, line.getText());
                add(out, s.toString(), corners(lines), lines.get(0).getAngle(), lines.size());
            } else {
                for (Text.Line line : lines) add(out, line.getText(), points(line.getCornerPoints()), line.getAngle(), 1);
            }
        }
        return out;
    }

    private static void add(ArrayList<Label> out, String text, float[] xy, float angle, int rows) {
        text = text.trim();
        if (xy == null || !worth(text)) return;
        out.add(place(text, xy, angle, rows));
    }

    /** Цены, номера, адреса сайтов и одиночные буквы переводить незачем. */
    static boolean worth(String text) {
        return LETTERS.matcher(text).find() && !LINK.matcher(text).matches();
    }

    /** Слово, перенесённое по слогам, собираем обратно. */
    static void join(StringBuilder s, String line) {
        line = line.trim();
        int n = s.length();
        if (n > 1 && s.charAt(n - 1) == '-' && Character.isLetter(s.charAt(n - 2)) && !line.isEmpty() && Character.isLowerCase(line.charAt(0))) {
            s.setLength(n - 1);
        } else if (n > 0) {
            s.append(' ');
        }
        s.append(line);
    }

    /** Сплошной текст переводим целиком, а строки меню, списка или таблицы — каждую отдельно. */
    private static boolean isParagraph(List<Text.Line> lines) {
        float[] width = new float[lines.size()];
        String[] text = new String[lines.size()];
        for (int i = 0; i < width.length; i++) {
            Point[] p = lines.get(i).getCornerPoints();
            width[i] = p == null || p.length < 4 ? 0 : (float) Math.hypot(p[1].x - p[0].x, p[1].y - p[0].y);
            text[i] = lines.get(i).getText();
        }
        return isParagraph(width, text);
    }

    static boolean isParagraph(float[] width, String[] text) {
        float max = 0;
        for (float w : width) max = Math.max(max, w);
        int flows = 0;
        for (int i = 0; i + 1 < width.length; i++) {
            String next = text[i + 1].trim(), now = text[i].trim();
            if (next.isEmpty() || now.isEmpty()) return false;
            char last = now.charAt(now.length() - 1);
            if (Character.isDigit(last) || last == '€' || last == '$' || last == ':') return false; // цена или заголовок в конце строки
            if (Character.isLowerCase(next.charAt(0)) || last == '-' || last == ',' || width[i] > max * 0.8f) flows++;
        }
        return flows >= (width.length - 1) * 0.7f;
    }

    private static float[] points(Point[] p) {
        if (p == null || p.length < 4) return null;
        float[] xy = new float[8];
        for (int i = 0; i < 4; i++) {
            xy[i * 2] = p[i].x;
            xy[i * 2 + 1] = p[i].y;
        }
        return xy;
    }

    private static float[] corners(List<Text.Line> lines) {
        float[] xy = new float[lines.size() * 8];
        for (int i = 0; i < lines.size(); i++) {
            float[] p = points(lines.get(i).getCornerPoints());
            if (p == null) return null;
            System.arraycopy(p, 0, xy, i * 8, 8);
        }
        return xy;
    }

    /** Прямоугольник с наклоном {@code angle}, в который помещаются все точки. */
    static Label place(String text, float[] xy, float angle, int rows) {
        double a = Math.toRadians(-angle), cos = Math.cos(a), sin = Math.sin(a);
        float l = Float.MAX_VALUE, t = Float.MAX_VALUE, r = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
        for (int i = 0; i < xy.length; i += 2) {
            float x = (float) (xy[i] * cos - xy[i + 1] * sin), y = (float) (xy[i] * sin + xy[i + 1] * cos);
            l = Math.min(l, x);
            r = Math.max(r, x);
            t = Math.min(t, y);
            b = Math.max(b, y);
        }
        float x = (l + r) / 2, y = (t + b) / 2;
        Label out = new Label();
        out.text = text;
        out.angle = angle;
        out.rows = rows;
        out.w = r - l;
        out.h = b - t;
        out.cx = (float) (x * cos + y * sin);
        out.cy = (float) (-x * sin + y * cos);
        return out;
    }

    // ===================== рисование =====================

    static Bitmap draw(Bitmap source, List<Label> labels) {
        // мелкую картинку увеличиваем: иначе новые буквы выйдут мыльными
        float scale = Math.max(1, Math.min(3, 1800f / Math.max(source.getWidth(), source.getHeight())));
        Bitmap out = scale > 1.05f ? Bitmap.createScaledBitmap(source, Math.round(source.getWidth() * scale), Math.round(source.getHeight() * scale), true).copy(Bitmap.Config.ARGB_8888, true) : source.copy(Bitmap.Config.ARGB_8888, true);
        if (scale <= 1.05f) scale = 1;
        Canvas canvas = new Canvas(out);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        RectF box = new RectF();
        int[] colors = new int[4];
        // сначала все заплатки, потом все слова: соседняя заплатка не закроет готовый перевод
        for (int pass = 0; pass < 2; pass++) {
            for (Label l : labels) {
                if (l.translation == null || l.w < 2 || l.h < 2) continue;
                float w = l.w * scale, h = l.h * scale, line = h / l.rows, pad = line * 0.12f;
                canvas.save();
                canvas.translate(l.cx * scale, l.cy * scale);
                canvas.rotate(l.angle);
                colors(source, l, colors);
                if (pass == 0) {
                    box.set(-w / 2 - pad * 1.6f, -h / 2 - pad, w / 2 + pad * 1.6f, h / 2 + pad);
                    fill.setShader(new LinearGradient(box.left, 0, box.right, 0, colors[2], colors[3], Shader.TileMode.CLAMP));
                    canvas.drawRoundRect(box, line * 0.18f, line * 0.18f, fill);
                } else {
                    paint.setColor(colors[1]);
                    StaticLayout text = fit(l.translation, paint, w * (1 + free(source, l, colors[0])) + pad * 2, h + pad * 1.6f, line * 0.86f, l.rows);
                    canvas.translate(-w / 2 - pad, -text.getHeight() / 2f);
                    text.draw(canvas);
                }
                canvas.restore();
            }
        }
        return out;
    }

    /** Русские слова длиннее немецких: если справа от строки пусто, перевод может занять до трети её длины там. */
    private static float free(Bitmap source, Label l, int back) {
        if (l.rows > 1) return 0;
        double a = Math.toRadians(l.angle);
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a), room = 0;
        int[] one = new int[1];
        for (int i = 1; i <= 12; i++) {
            for (int j = -3; j <= 3; j++) {
                // чуть дальше, чем займём: у соседнего слова должен остаться отступ
                if (sample(source, l, l.w * (0.5f + i / 36f) + l.h * 0.6f, l.h * j / 6f, cos, sin, one, 0) == 0 || distance(one[0], back) > 9000) return room;
            }
            room = i / 36f;
        }
        return room;
    }

    /** Самый крупный размер, с которым перевод ещё помещается на место исходного текста. */
    private static StaticLayout fit(String text, TextPaint paint, float w, float h, float size, int rows) {
        StaticLayout layout = null;
        for (float s = size; s > size * 0.3f; s *= 0.94f) {
            paint.setTextSize(s);
            if (rows == 1 && s > size * 0.55f && paint.measureText(text) > w) continue; // строке лучше остаться строкой
            layout = new StaticLayout(text, paint, Math.max(1, (int) Math.ceil(w)), Layout.Alignment.ALIGN_NORMAL, 0.98f, 0, false);
            boolean whole = layout.getHeight() <= h;
            for (int i = 0; whole && i + 1 < layout.getLineCount(); i++) { // слово не должно рваться посередине
                int end = layout.getLineEnd(i);
                whole = Character.isWhitespace(text.charAt(end - 1)) || text.charAt(end - 1) == '-';
            }
            if (whole) return layout;
        }
        return layout != null ? layout : new StaticLayout(text, paint, Math.max(1, (int) Math.ceil(w)), Layout.Alignment.ALIGN_NORMAL, 0.98f, 0, false);
    }

    /** Цвет фона — середина цветов вокруг надписи, цвет букв — то, что внутри сильнее всего от него отличается. */
    static void colors(Bitmap source, Label l, int[] out) {
        double a = Math.toRadians(l.angle);
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a), hw = l.w / 2, hh = l.h / 2, gap = Math.max(2, l.h / l.rows * 0.16f);
        int n = 0;
        int[] edge = new int[96];
        for (int i = 0; i < 24; i++) {
            float k = (i + 0.5f) / 12 - 1;
            n = sample(source, l, hw * k, -hh - gap, cos, sin, edge, n);
            n = sample(source, l, hw * k, hh + gap, cos, sin, edge, n);
            n = sample(source, l, -hw - gap, hh * k, cos, sin, edge, n);
            n = sample(source, l, hw + gap, hh * k, cos, sin, edge, n);
        }
        int back = n == 0 ? Color.WHITE : median(edge, n);
        out[2] = side(source, l, -1, cos, sin, back);
        out[3] = side(source, l, 1, cos, sin, back);
        int[] inside = new int[24 * 24];
        int m = 0;
        for (int y = 0; y < 24; y++) {
            for (int x = 0; x < 24; x++) m = sample(source, l, hw * ((x + 0.5f) / 12 - 1), hh * ((y + 0.5f) / 12 - 1) * 0.8f, cos, sin, inside, m);
        }
        long[] far = new long[m];
        for (int i = 0; i < m; i++) far[i] = ((long) distance(inside[i], back) << 32) | (inside[i] & 0xFFFFFFFFL);
        Arrays.sort(far);
        int top = Math.max(1, m / 12), front = back;
        if (m > 0) {
            int[] best = new int[top];
            for (int i = 0; i < top; i++) best[i] = (int) far[m - 1 - i];
            front = median(best, top);
        }
        float light = AndroidUtilities.computePerceivedBrightness(back);
        if (Math.abs(AndroidUtilities.computePerceivedBrightness(front) - light) < 0.35f) front = light > 0.55f ? 0xFF1A1A1A : Color.WHITE;
        out[0] = back;
        out[1] = front;
    }

    /** Фон у левого или правого края: на бумаге с тенью заплатка так не видна. */
    private static int side(Bitmap source, Label l, int to, float cos, float sin, int back) {
        int[] c = new int[36];
        int n = 0;
        float hw = l.w / 2, hh = l.h / 2, gap = Math.max(2, l.h / l.rows * 0.16f);
        for (int i = 0; i < 12; i++) {
            n = sample(source, l, to * (hw + gap), hh * ((i + 0.5f) / 6 - 1), cos, sin, c, n);
            n = sample(source, l, to * hw * (1 - i / 40f), -hh - gap, cos, sin, c, n);
            n = sample(source, l, to * hw * (1 - i / 40f), hh + gap, cos, sin, c, n);
        }
        int color = n == 0 ? back : median(c, n);
        return distance(color, back) > 9000 ? back : color; // рядом другая вещь, а не тень
    }

    private static int sample(Bitmap b, Label l, float dx, float dy, float cos, float sin, int[] to, int n) {
        int x = Math.round(l.cx + dx * cos - dy * sin), y = Math.round(l.cy + dx * sin + dy * cos);
        if (x < 0 || y < 0 || x >= b.getWidth() || y >= b.getHeight()) return n;
        to[n] = b.getPixel(x, y);
        return n + 1;
    }

    private static int distance(int a, int b) {
        int r = Color.red(a) - Color.red(b), g = Color.green(a) - Color.green(b), c = Color.blue(a) - Color.blue(b);
        return r * r * 3 + g * g * 6 + c * c;
    }

    private static int median(int[] colors, int n) {
        int[] r = new int[n], g = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            r[i] = Color.red(colors[i]);
            g[i] = Color.green(colors[i]);
            b[i] = Color.blue(colors[i]);
        }
        Arrays.sort(r);
        Arrays.sort(g);
        Arrays.sort(b);
        return Color.rgb(r[n / 2], g[n / 2], b[n / 2]);
    }
}

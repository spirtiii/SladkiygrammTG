package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.SparseArray;

import androidx.exifinterface.media.ExifInterface;

import com.google.android.gms.tasks.Tasks;
import com.google.android.gms.vision.Frame;
import com.google.android.gms.vision.face.Face;
import com.google.android.gms.vision.face.FaceDetector;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.facemesh.FaceMesh;
import com.google.mlkit.vision.facemesh.FaceMeshDetection;
import com.google.mlkit.vision.facemesh.FaceMeshDetector;
import com.google.mlkit.vision.facemesh.FaceMeshDetectorOptions;
import com.google.mlkit.vision.text.Text;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.ResultPoint;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.multi.qrcode.QRCodeMultiReader;

import java.io.File;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SladkiyGram: «Чистое фото». Находит на снимке лица, номера карт и счетов, строку документа, телефоны, почту, пароли и QR
 * и закрывает их размытием, которое нельзя вернуть обратно. Всё на телефоне. Экран — {@link org.telegram.ui.Components.SladkiyCleanSheet}.
 * Отсюда же файлы с фото уходят без места съёмки и серийных номеров ({@link #withoutPlace}).
 */
public final class SladkiyClean {

    public static final String BUTTON = "cleanPhoto", STRIP = "stripPlace"; // флаги SladkiyFeatures

    public static final int FACE = 0, CARD = 1, IBAN = 2, DOCUMENT = 3, QR = 4, PHONE = 5, MAIL = 6, PASSWORD = 7, OWN = 8;

    private SladkiyClean() {
    }

    public static boolean button() {
        return SladkiyFeatures.bool(BUTTON, true);
    }

    public static boolean strips() {
        return SladkiyFeatures.bool(STRIP, true);
    }

    /** Место, которое надо закрыть: середина, размер и наклон в пикселях картинки. */
    public static final class Spot {
        public int kind;
        public float cx, cy, w, h, angle;
        public boolean on = true;
        Bitmap cover;

        public boolean contains(float x, float y, float more) {
            double a = Math.toRadians(-angle);
            float dx = x - cx, dy = y - cy;
            float rx = (float) (dx * Math.cos(a) - dy * Math.sin(a)), ry = (float) (dx * Math.sin(a) + dy * Math.cos(a));
            return Math.abs(rx) <= w / 2 + more && Math.abs(ry) <= h / 2 + more;
        }
    }

    public static Spot spot(int kind, float l, float t, float r, float b) {
        Spot s = new Spot();
        s.kind = kind;
        s.cx = (l + r) / 2;
        s.cy = (t + b) / 2;
        s.w = r - l;
        s.h = b - t;
        return s;
    }

    // ===================== поиск =====================

    /** Долго, вызывать не из главного потока. */
    public static ArrayList<Spot> find(Bitmap b) {
        ArrayList<Spot> out = new ArrayList<>();
        faces(b, out);
        codes(b, out);
        try {
            text(SladkiyPhotoText.readNow(b), out);
        } catch (Throwable e) {
            FileLog.e(e);
        }
        return out;
    }

    private static void faces(Bitmap b, ArrayList<Spot> out) {
        FaceDetector google = null;
        try { // видит мелкие лица, но живёт в сервисах Google и есть не у всех
            google = new FaceDetector.Builder(ApplicationLoader.applicationContext).setMode(FaceDetector.ACCURATE_MODE).setProminentFaceOnly(false)
                    .setLandmarkType(FaceDetector.NO_LANDMARKS).setMinFaceSize(0.02f).setTrackingEnabled(false).build();
            if (google.isOperational()) {
                SparseArray<Face> found = google.detect(new Frame.Builder().setBitmap(b).build());
                for (int i = 0; i < found.size(); i++) {
                    Face f = found.valueAt(i);
                    face(out, f.getPosition().x, f.getPosition().y, f.getPosition().x + f.getWidth(), f.getPosition().y + f.getHeight());
                }
            }
        } catch (Throwable e) {
            FileLog.e(e);
        } finally {
            try {
                if (google != null) google.release();
            } catch (Throwable ignore) {
            }
        }
        FaceMeshDetector near = null;
        try { // свой, без Google: видит лица поближе, поэтому смотрим и картинку целиком, и её части
            near = FaceMeshDetection.getClient(new FaceMeshDetectorOptions.Builder().setUseCase(FaceMeshDetectorOptions.BOUNDING_BOX_ONLY).build());
            int w = b.getWidth(), h = b.getHeight();
            for (int parts = 1; parts <= 3; parts++) {
                float share = parts == 1 ? 1 : 1.5f / parts;
                int tw = Math.round(w * share), th = Math.round(h * share);
                for (int i = 0; i < parts * parts; i++) {
                    int x = parts == 1 ? 0 : (w - tw) * (i % parts) / (parts - 1), y = parts == 1 ? 0 : (h - th) * (i / parts) / (parts - 1);
                    Bitmap tile = parts == 1 ? b : Bitmap.createBitmap(b, x, y, tw, th);
                    for (FaceMesh m : Tasks.await(near.process(InputImage.fromBitmap(tile, 0)))) {
                        Rect r = m.getBoundingBox();
                        face(out, r.left + x, r.top + y, r.right + x, r.bottom + y);
                    }
                    if (tile != b) tile.recycle();
                }
            }
        } catch (Throwable e) {
            FileLog.e(e);
        } finally {
            if (near != null) near.close();
        }
    }

    /** Лицо, найденное дважды, остаётся одним пятном. */
    static void face(ArrayList<Spot> out, float l, float t, float r, float b) {
        for (Spot s : out) {
            if (s.kind != FACE) continue;
            float cx = (l + r) / 2, cy = (t + b) / 2;
            boolean same = s.contains(cx, cy, 0) || s.cx > l && s.cx < r && s.cy > t && s.cy < b;
            if (!same) continue;
            float nl = Math.min(l, s.cx - s.w / 2), nr = Math.max(r, s.cx + s.w / 2), nt = Math.min(t, s.cy - s.h / 2), nb = Math.max(b, s.cy + s.h / 2);
            if ((nr - nl) * (nb - nt) > 2.2f * Math.max(s.w * s.h, (r - l) * (b - t))) return; // маленькое внутри большого уже закрыто
            s.cx = (nl + nr) / 2;
            s.cy = (nt + nb) / 2;
            s.w = nr - nl;
            s.h = nb - nt;
            return;
        }
        float w = r - l, h = b - t;
        out.add(spot(FACE, l - w * 0.08f, t - h * 0.12f, r + w * 0.08f, b + h * 0.08f));
    }

    private static void codes(Bitmap b, ArrayList<Spot> out) {
        try {
            float scale = Math.min(1, 1400f / Math.max(b.getWidth(), b.getHeight()));
            Bitmap small = scale < 1 ? Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * scale), Math.round(b.getHeight() * scale), true) : b;
            int w = small.getWidth(), h = small.getHeight();
            int[] pixels = new int[w * h];
            small.getPixels(pixels, 0, w, 0, 0, w, h);
            for (Result r : new QRCodeMultiReader().decodeMultiple(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, pixels))))) {
                Spot s = code(r.getResultPoints(), scale);
                if (s != null) out.add(s);
            }
        } catch (com.google.zxing.NotFoundException ignore) {
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    /** ZXing отдаёт середины трёх больших квадратов: весь код шире них примерно на треть. */
    private static Spot code(ResultPoint[] p, float scale) {
        if (p == null || p.length < 3) return null;
        float cx = (p[0].getX() + p[2].getX()) / 2 / scale, cy = (p[0].getY() + p[2].getY()) / 2 / scale;
        float side = Math.max(ResultPoint.distance(p[0], p[1]), ResultPoint.distance(p[1], p[2])) / scale * 1.42f;
        Spot s = spot(QR, cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2);
        s.angle = (float) Math.toDegrees(Math.atan2(p[2].getY() - p[1].getY(), p[2].getX() - p[1].getX()));
        return s;
    }

    // ===================== текст =====================

    private static final Pattern NUMBER = Pattern.compile("(?<![\\d])\\d(?:[ -]?\\d){12,18}(?![\\d])");
    private static final Pattern ACCOUNT = Pattern.compile("(?<![A-Z0-9])[A-Z]{2}\\d{2}(?: ?[A-Z0-9]{4}){2,7}(?: ?[A-Z0-9]{1,3})?(?![A-Z0-9])");
    private static final Pattern CALL = Pattern.compile("(?<![\\d.,])(?:\\+|00|0|8)\\d?[\\d ()/.-]{7,17}\\d(?![\\d])");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");
    private static final Pattern SECRET = Pattern.compile("(?i)(?:passwor[dt]|kennwort|wpa2?(?:-?psk)?|wlan-?schl[uü]ssel|netzwerkschl[uü]ssel|wi-?fi key|pin|puk)\\b\\s*[:=]?\\s*(\\S*\\d\\S*|\\S{6,}.*)$");
    private static final Pattern EXPIRES = Pattern.compile("(?<!\\d)(?:0[1-9]|1[0-2]) ?/ ?\\d{2}(?:\\d{2})?(?!\\d)");
    private static final Pattern CODE = Pattern.compile("^\\D{0,4}\\d{3}$");

    /** Подпись есть, а сам пароль записан строкой ниже: так пишут на бумажках с Wi-Fi. */
    private static final Pattern LABEL = Pattern.compile("(?i)(?:passwor[dt]|kennwort|wpa2?(?:-?psk)?|wlan-?schl[uü]ssel|netzwerkschl[uü]ssel|wi-?fi key|(?<!\\p{L})(?:pin|puk))\\s*[:=]?\\s*$");
    private static final Pattern VALUE = Pattern.compile("\\S*\\d\\S*(?:\\s\\S+)*|\\S{6,}");

    static boolean isLabel(String line) {
        return line != null && LABEL.matcher(line.trim()).find();
    }

    static boolean isValue(String line) {
        return line != null && VALUE.matcher(line.trim()).matches();
    }

    /** Что нашлось в строке: вид и границы в тексте. */
    static ArrayList<int[]> secrets(String line) {
        ArrayList<int[]> out = new ArrayList<>();
        String packed = line.replace(" ", "").replace('«', '<');
        if (packed.length() >= 28 && packed.matches("[A-Z0-9<]+") && packed.indexOf("<<") >= 0) {
            out.add(new int[]{DOCUMENT, 0, line.length()});
            return out;
        }
        Matcher m = ACCOUNT.matcher(line);
        while (m.find()) if (isAccount(m.group()) || line.toUpperCase(Locale.US).contains("IBAN")) add(out, IBAN, m.start(), m.end());
        m = NUMBER.matcher(line);
        while (m.find()) if (isCard(m.group())) add(out, CARD, m.start(), m.end());
        m = EMAIL.matcher(line);
        while (m.find()) add(out, MAIL, m.start(), m.end());
        m = SECRET.matcher(line);
        while (m.find()) add(out, PASSWORD, m.start(1), m.end(1));
        m = CALL.matcher(line);
        while (m.find()) {
            int digits = m.group().replaceAll("\\D", "").length();
            if (digits >= 9 && digits <= 15 && !m.group().matches(".*\\d\\d\\.\\d\\d\\.\\d{4}.*")) add(out, PHONE, m.start(), m.end());
        }
        return out;
    }

    private static void add(ArrayList<int[]> out, int kind, int from, int to) {
        for (int[] x : out) if (from < x[2] && to > x[1]) return;
        out.add(new int[]{kind, from, to});
    }

    /** Проверка Луна: случайные длинные числа картой не считаем. */
    static boolean isCard(String s) {
        s = s.replaceAll("\\D", "");
        if (s.length() < 13 || s.length() > 19 || s.charAt(0) == '0') return false;
        int sum = 0;
        for (int i = 0; i < s.length(); i++) {
            int d = s.charAt(s.length() - 1 - i) - '0';
            if (i % 2 == 1 && (d *= 2) > 9) d -= 9;
            sum += d;
        }
        return sum % 10 == 0;
    }

    static boolean isAccount(String s) {
        s = s.replace(" ", "");
        if (s.length() < 15 || s.length() > 34) return false;
        StringBuilder n = new StringBuilder();
        for (char c : (s.substring(4) + s.substring(0, 4)).toCharArray()) n.append(Character.digit(c, 36));
        return new BigInteger(n.toString()).mod(BigInteger.valueOf(97)).intValue() == 1;
    }

    static void text(Text text, ArrayList<Spot> out) {
        if (text == null) return;
        ArrayList<Text.Line> lines = new ArrayList<>();
        boolean card = false;
        for (Text.TextBlock block : text.getTextBlocks()) {
            List<Text.Line> rows = block.getLines();
            // на новых картах номер стоит столбиком по четыре цифры
            for (int i = 0; i + 3 < rows.size(); i++) {
                StringBuilder n = new StringBuilder();
                boolean fours = true;
                for (int j = i; j < i + 4; j++) {
                    fours &= rows.get(j).getText().trim().matches("\\d{4}");
                    n.append(rows.get(j).getText().trim());
                }
                if (fours && isCard(n.toString())) {
                    for (int j = i; j < i + 4; j++) cover(out, CARD, rows.get(j), 0, rows.get(j).getText().length());
                    card = true;
                }
            }
            lines.addAll(rows);
        }
        for (Text.Line line : lines) {
            for (int[] x : secrets(line.getText())) {
                cover(out, x[0], line, x[1], x[2]);
                card |= x[0] == CARD;
            }
            Text.Line value = isLabel(line.getText()) ? below(line, lines) : null;
            if (value != null && isValue(value.getText())) cover(out, PASSWORD, value, 0, value.getText().length());
        }
        if (!card) return;
        for (Text.Line line : lines) { // рядом с номером карты прячем и срок, и код с обратной стороны
            Matcher m = EXPIRES.matcher(line.getText());
            while (m.find()) cover(out, CARD, line, m.start(), m.end());
            if (CODE.matcher(line.getText().trim()).matches()) cover(out, CARD, line, 0, line.getText().length());
        }
    }

    /** Ближайшая строка под этой. */
    private static Text.Line below(Text.Line line, ArrayList<Text.Line> lines) {
        Rect a = line.getBoundingBox();
        if (a == null) return null;
        Text.Line best = null;
        int near = Math.round(a.height() * 3.2f);
        for (Text.Line other : lines) {
            Rect b = other.getBoundingBox();
            if (other == line || b == null || b.left > a.right || b.right < a.left) continue;
            int down = b.centerY() - a.centerY();
            if (down > a.height() / 3 && down < near) {
                near = down;
                best = other;
            }
        }
        return best;
    }

    /** Кусок строки от {@code from} до {@code to}: берём слова, которые он задел. */
    private static void cover(ArrayList<Spot> out, int kind, Text.Line line, int from, int to) {
        ArrayList<Point> points = new ArrayList<>();
        int at = 0;
        for (Text.Element e : line.getElements()) {
            int start = line.getText().indexOf(e.getText(), at);
            if (start < 0) start = at;
            int end = start + e.getText().length();
            at = end;
            Point[] p = e.getCornerPoints();
            if (p != null && start < to && end > from) points.addAll(java.util.Arrays.asList(p));
        }
        if (points.isEmpty() && line.getCornerPoints() != null) points.addAll(java.util.Arrays.asList(line.getCornerPoints()));
        if (points.isEmpty()) return;
        float[] xy = new float[points.size() * 2];
        for (int i = 0; i < points.size(); i++) {
            xy[i * 2] = points.get(i).x;
            xy[i * 2 + 1] = points.get(i).y;
        }
        SladkiyPhotoText.Label l = SladkiyPhotoText.place("", xy, line.getAngle(), 1);
        Spot s = new Spot();
        s.kind = kind;
        s.cx = l.cx;
        s.cy = l.cy;
        s.w = l.w + l.h * 0.5f;
        s.h = l.h * 1.3f;
        s.angle = l.angle;
        for (Spot x : out) if (x.kind == kind && x.contains(s.cx, s.cy, 0) && x.w >= s.w * 0.9f) return;
        out.add(s);
    }

    // ===================== размытие =====================

    /** Закрытая картинка. Исходную не меняет. */
    public static Bitmap clean(Bitmap source, List<Spot> spots) {
        Bitmap out = source.copy(Bitmap.Config.ARGB_8888, true);
        Canvas canvas = new Canvas(out);
        for (Spot s : spots) if (s.on) draw(canvas, source, s);
        return out;
    }

    private static final Paint smooth = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

    /** Пятно в пикселях картинки: так же рисуется и на экране, и в готовом фото. */
    public static void draw(Canvas canvas, Bitmap source, Spot s) {
        if (s.w < 2 || s.h < 2) return;
        if (s.cover == null) s.cover = cover(source, s);
        RectF box = new RectF(-s.w / 2, -s.h / 2, s.w / 2, s.h / 2);
        canvas.save();
        canvas.translate(s.cx, s.cy);
        canvas.rotate(s.angle);
        canvas.clipPath(shape(s, box));
        canvas.drawBitmap(s.cover, null, box, smooth);
        canvas.restore();
    }

    public static Path shape(Spot s, RectF box) {
        Path path = new Path();
        if (s.kind == FACE) path.addOval(box, Path.Direction.CW);
        else path.addRoundRect(box, Math.min(s.w, s.h) * 0.22f, Math.min(s.w, s.h) * 0.22f, Path.Direction.CW);
        return path;
    }

    /**
     * От места остаётся горстка крупных пятен цвета, да ещё со случайным сдвигом: ни букв, ни черт лица в файле больше нет,
     * поэтому «расшумить» его обратно не из чего.
     */
    private static Bitmap cover(Bitmap b, Spot s) {
        boolean tall = s.h > s.w;
        int small = s.kind == FACE || s.kind == QR || s.kind == OWN ? 5 : 2;
        int large = Math.max(small, Math.min(small * 6, Math.round(small * Math.max(s.w, s.h) / Math.min(s.w, s.h))));
        int cols = tall ? small : large, rows = tall ? large : small;
        double a = Math.toRadians(s.angle);
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        Random random = new Random();
        int[] colors = new int[cols * rows];
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                long r = 0, g = 0, bl = 0;
                int n = 0;
                for (int k = 0; k < 144; k++) {
                    float dx = ((x + (k % 12 + 0.5f) / 12) / cols - 0.5f) * s.w, dy = ((y + (k / 12 + 0.5f) / 12) / rows - 0.5f) * s.h;
                    int px = Math.round(s.cx + dx * cos - dy * sin), py = Math.round(s.cy + dx * sin + dy * cos);
                    if (px < 0 || py < 0 || px >= b.getWidth() || py >= b.getHeight()) continue;
                    int c = b.getPixel(px, py);
                    r += Color.red(c);
                    g += Color.green(c);
                    bl += Color.blue(c);
                    n++;
                }
                if (n == 0) n = 1;
                int shift = random.nextInt(29) - 14;
                colors[y * cols + x] = Color.rgb(limit(r / n + shift), limit(g / n + shift), limit(bl / n + shift));
            }
        }
        Bitmap tiny = Bitmap.createBitmap(colors, cols, rows, Bitmap.Config.ARGB_8888);
        Bitmap out = Bitmap.createScaledBitmap(tiny, cols * 4, rows * 4, true); // в два шага пятна выходят мягче
        if (out != tiny) tiny.recycle();
        return out;
    }

    private static int limit(long v) {
        return (int) Math.max(0, Math.min(255, v));
    }

    private static final String[][] NAMES = {{"лицо", "лица", "лиц"}, {"данные карты"}, {"номер счёта"}, {"строку документа"}, {"QR-код", "QR-кода", "QR-кодов"}, {"телефон", "телефона", "телефонов"}, {"почту"}, {"пароль", "пароля", "паролей"}};

    /** «2 лица, данные карты, QR-код». */
    public static String names(List<Spot> spots) {
        int[] n = new int[NAMES.length];
        for (Spot s : spots) if (s.on && s.kind < n.length) n[s.kind]++;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n.length; i++) {
            if (n[i] == 0) continue;
            if (out.length() > 0) out.append(", ");
            String[] w = NAMES[i];
            if (w.length < 3 || n[i] == 1) out.append(w[0]);
            else out.append(n[i]).append(' ').append(n[i] % 10 == 1 && n[i] % 100 != 11 ? w[0] : n[i] % 10 >= 2 && n[i] % 10 <= 4 && (n[i] % 100 < 10 || n[i] % 100 > 20) ? w[1] : w[2]);
        }
        return out.toString();
    }

    // ===================== место съёмки =====================

    private static final String[] TAGS = {
            ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF, ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_PROCESSING_METHOD, ExifInterface.TAG_GPS_AREA_INFORMATION, ExifInterface.TAG_GPS_IMG_DIRECTION, ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
            ExifInterface.TAG_GPS_DEST_LATITUDE, ExifInterface.TAG_GPS_DEST_LATITUDE_REF, ExifInterface.TAG_GPS_DEST_LONGITUDE, ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
            ExifInterface.TAG_GPS_DEST_BEARING, ExifInterface.TAG_GPS_DEST_BEARING_REF, ExifInterface.TAG_GPS_DEST_DISTANCE, ExifInterface.TAG_GPS_DEST_DISTANCE_REF,
            ExifInterface.TAG_GPS_SATELLITES, ExifInterface.TAG_GPS_STATUS, ExifInterface.TAG_GPS_MEASURE_MODE, ExifInterface.TAG_GPS_DOP, ExifInterface.TAG_GPS_SPEED,
            ExifInterface.TAG_GPS_SPEED_REF, ExifInterface.TAG_GPS_TRACK, ExifInterface.TAG_GPS_TRACK_REF, ExifInterface.TAG_GPS_MAP_DATUM, ExifInterface.TAG_GPS_DIFFERENTIAL,
            ExifInterface.TAG_GPS_H_POSITIONING_ERROR, ExifInterface.TAG_GPS_VERSION_ID,
            ExifInterface.TAG_CAMERA_OWNER_NAME, ExifInterface.TAG_BODY_SERIAL_NUMBER, ExifInterface.TAG_LENS_SERIAL_NUMBER, ExifInterface.TAG_IMAGE_UNIQUE_ID,
            ExifInterface.TAG_XMP, ExifInterface.TAG_MAKER_NOTE, ExifInterface.TAG_USER_COMMENT,
    };

    /** Копии старше трёх дней уже отправлены. */
    private static void sweep() {
        File[] dirs = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), "sg_clean").listFiles();
        if (dirs == null) return;
        for (File dir : dirs) {
            if (System.currentTimeMillis() - dir.lastModified() < 3 * 24 * 60 * 60 * 1000L) continue;
            File[] files = dir.listFiles();
            if (files != null) for (File f : files) f.delete();
            dir.delete();
        }
    }

    /**
     * Путь к копии без места съёмки, серийных номеров и имени владельца. Если убирать нечего или формат не поддаётся, вернёт тот же путь.
     * Сам снимок в галерее не меняется.
     */
    public static String withoutPlace(String path) {
        if (path == null || !strips()) return path;
        String low = path.toLowerCase(Locale.US);
        if (!low.endsWith(".jpg") && !low.endsWith(".jpeg") && !low.endsWith(".png") && !low.endsWith(".webp")) return path;
        File copy = null;
        try {
            sweep();
            ExifInterface exif = new ExifInterface(path);
            boolean any = false;
            for (String tag : TAGS) any |= exif.getAttributeBytes(tag) != null || exif.getAttribute(tag) != null;
            if (!any) return path;
            File from = new File(path), dir = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), "sg_clean/" + Integer.toHexString((path + from.lastModified() + from.length()).hashCode()));
            if (!dir.isDirectory() && !dir.mkdirs()) return path;
            copy = new File(dir, from.getName()); // имя файла видно собеседнику, поэтому оно прежнее
            if (!AndroidUtilities.copyFile(from, copy)) throw new java.io.IOException("copy");
            exif = new ExifInterface(copy.getAbsolutePath());
            for (String tag : TAGS) exif.setAttribute(tag, null);
            exif.saveAttributes();
            // проверяем, что вышла целая картинка и места в ней правда нет
            BitmapFactory.Options size = new BitmapFactory.Options();
            size.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(copy.getAbsolutePath(), size);
            if (size.outWidth <= 0 || new ExifInterface(copy.getAbsolutePath()).getLatLong() != null) throw new java.io.IOException("exif");
            return copy.getAbsolutePath();
        } catch (Throwable e) {
            FileLog.e(e);
            if (copy != null) copy.delete();
            return path;
        }
    }
}

package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * SladkiyGram: «Картинка из переписки». Раскладывает сообщения и рисует их пузырями на рисунке темы. Что взять из чата, решает
 * {@link org.telegram.ui.SladkiyShotActivity}. Без имён вместо людей рисуются питомцы. Близнец в вебе — shot.ts.
 */
public final class SladkiyShot {

    /** Ширина картинки. Высота — сколько понадобится. */
    public static final int W = 1080, MOST = 40;
    private static final int MIN_H = 1080, MAX_H = 9000;
    private static final float U = 2.7f; // картинка шириной в 400 «точек телефона»

    public static final int TEXT = 0, PICTURE = 1, STICKER = 2, ROUND = 3, VOICE = 4, FILE = 5;

    public static class Item {
        public int kind;
        public boolean out;
        public long author;
        public String name = "", time = "", day = "";
        /** masked — тот же текст без ников, телефонов и ссылок на людей. */
        public CharSequence text, masked;
        /** Длительность, название файла и уточнение под ним. */
        public String info, title, note;
        public boolean song;
        public ImageReceiver image, avatar;
        /** Ширина к высоте. */
        public float ratio = 1;
        public float[] wave;
        public boolean reply, forwarded;
        public long replyAuthor;
        public String replyName, from;
        public CharSequence replyText, replyMasked;

        private float x, y, w, h, textX, textY, timeX, timeY, imageTop, imageHeight, bodyTop, replyTop;
        private boolean first, last, chip;
        private StaticLayout layout;
        private String top, reposted, quoted;
        private CharSequence quote;
    }

    private final ArrayList<Item> items = new ArrayList<>();
    private final ArrayList<Long> people = new ArrayList<>();
    private final ArrayList<float[]> days = new ArrayList<>(); // y подписи дня и номер сообщения
    private final boolean group;
    private final String title;
    private final ImageReceiver titleAvatar;

    private SladkiyThemes.Sweet theme;
    private Bitmap art, faces[];
    private int[] faceOf = new int[0];
    private boolean names, time;
    private int height = MIN_H, shown;

    private final TextPaint body = paint(16, false), small = paint(13, false), strong = paint(13.5f, true), head = paint(16, true), clock = paint(11, false);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();

    /** @param title имя собеседника и его аватарка: в личном чате стоят сверху. В группе имена у самих сообщений. */
    public SladkiyShot(List<Item> all, boolean group, String title, ImageReceiver titleAvatar) {
        items.addAll(all.subList(0, Math.min(MOST, all.size())));
        this.group = group;
        this.title = title;
        this.titleAvatar = titleAvatar;
        for (Item i : items) {
            if (!i.out && !people.contains(i.author)) people.add(i.author);
        }
    }

    /** С какой темы начать: с той, что на экране, а без сладкой темы — с первой. */
    public static SladkiyThemes.Sweet startTheme() {
        SladkiyThemes.Sweet now = SladkiyThemes.current();
        return now != null ? now : SladkiyThemes.ALL[0];
    }

    /** Обычный текст сообщения этим шрифтом: по нему подбирают размер смайликов. */
    public static TextPaint textPaint() {
        return paint(16, false);
    }

    private static TextPaint paint(float size, boolean bold) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size * U);
        if (bold) p.setTypeface(AndroidUtilities.bold());
        return p;
    }

    /** Рисунок темы и питомцы вместо людей. Читает файлы, звать не из главного потока. */
    public static class Look {
        final SladkiyThemes.Sweet theme;
        final Bitmap art;
        final Bitmap[] faces;
        final int[] faceOf;

        public Look(SladkiyThemes.Sweet theme, SladkiyShot shot) {
            this.theme = theme;
            art = SladkiyThemes.full(theme);
            int n = shot.group ? shot.people.size() : 0;
            faces = new Bitmap[n];
            faceOf = new int[n];
            for (int i = 0; i < n; i++) { // первым — питомец самой темы, дальше по порядку
                faceOf[i] = SladkiyPet.neighbour(theme.art, i);
                faces[i] = SladkiyPet.face(faceOf[i]);
            }
        }
    }

    public void set(Look look, boolean names, boolean time) {
        theme = look.theme;
        art = look.art;
        faces = look.faces;
        faceOf = look.faceOf;
        this.names = names;
        this.time = time;
        place();
    }

    public int height() {
        return height;
    }

    /** Сколько сообщений поместилось. */
    public int shown() {
        return shown;
    }

    public ArrayList<Item> items() {
        return items;
    }

    // ---------- раскладка ----------

    private String nameOf(long author, String real, boolean own) {
        if (names) return real;
        int n = people.indexOf(author);
        return own || !group || n < 0 || n >= faceOf.length ? null : SladkiyPet.nameOf(faceOf[n]);
    }

    private boolean hasHeader() {
        return !group && names && !TextUtils.isEmpty(title);
    }

    private void place() {
        float y = (hasHeader() ? 74 : 24) * U;
        days.clear();
        shown = 0;
        String day = null;
        for (int n = 0; n < items.size(); n++) {
            Item i = items.get(n), before = n > 0 ? items.get(n - 1) : null, after = n + 1 < items.size() ? items.get(n + 1) : null;
            if (time && !i.day.equals(day)) {
                if (n > 0) y += 8 * U;
                days.add(new float[]{y + 13 * U, n});
                y += 34 * U;
            }
            i.first = before == null || before.out != i.out || before.author != i.author || time && !i.day.equals(day);
            i.last = after == null || after.out != i.out || after.author != i.author || time && !after.day.equals(i.day);
            day = i.day;
            if (n > 0) y += (i.first ? 9 : 3) * U;
            measure(i);
            if (y + i.h > MAX_H && n > 0) break;
            i.y = y;
            float edge = (group ? 52 : 12) * U;
            i.x = i.out ? W - 12 * U - i.w : edge;
            y += i.h;
            shown++;
        }
        while (!days.isEmpty() && days.get(days.size() - 1)[1] >= shown) days.remove(days.size() - 1);
        float end = y + 46 * U;
        height = (int) Math.max(MIN_H, end);
        float down = (height - end) / 2; // короткая переписка стоит посередине
        if (down > 0) {
            for (Item i : items) i.y += down;
            for (float[] d : days) d[0] += down;
        }
    }

    private void measure(Item i) {
        float pad = 11 * U, most = (group && !i.out ? 292 : 300) * U, wide = 0, y = 0;
        boolean bare = i.kind == STICKER || i.kind == ROUND;
        String clockText = time ? i.time : "";
        float clockWidth = clockText.isEmpty() ? 0 : clock.measureText(clockText);
        CharSequence said = names ? i.text : i.masked;
        i.top = group && !i.out && i.first && !bare ? nameOf(i.author, i.name, false) : null;
        i.reposted = !i.forwarded || bare ? null : names && !TextUtils.isEmpty(i.from) ? "Переслано от " + i.from : "Переслано";
        i.layout = null;
        i.chip = false;

        if (bare) {
            float size = (i.kind == ROUND ? 200 : 170) * U;
            i.w = i.kind == STICKER ? size * Math.min(1, i.ratio) : size;
            i.h = i.kind == STICKER ? size / Math.max(1, i.ratio) : size;
            i.imageTop = 0;
            i.imageHeight = i.h;
            i.chip = clockWidth > 0;
            i.timeX = i.out ? i.w - clockWidth - 10 * U : 10 * U;
            i.timeY = i.h - 9 * U;
            return;
        }
        boolean photo = i.kind == PICTURE;
        if (i.top != null || i.reposted != null || i.reply || !photo) y = 8 * U;
        if (i.top != null) {
            wide = Math.max(wide, Math.min(most, strong.measureText(i.top)));
            y += 18 * U;
        }
        if (i.reposted != null) {
            wide = Math.max(wide, Math.min(most, small.measureText(i.reposted)));
            y += 18 * U;
        }
        if (i.reply) {
            i.quoted = nameOf(i.replyAuthor, i.replyName, i.replyAuthor == 0 || !people.contains(i.replyAuthor));
            i.quote = names ? i.replyText : i.replyMasked;
            if (i.quote == null) i.quote = "";
            i.replyTop = y + 2 * U;
            float inner = Math.max(i.quoted == null ? 0 : strong.measureText(i.quoted), small.measureText(i.quote, 0, i.quote.length()));
            wide = Math.max(wide, Math.min(most, inner + 18 * U));
            y += (i.quoted == null ? 28 : 42) * U;
        }
        i.bodyTop = y;
        if (photo) {
            float ratio = Math.max(0.62f, Math.min(1.9f, i.ratio));
            float width = Math.min(most + pad * 2, Math.max(230 * U, Math.min(1, ratio) * (most + pad * 2)));
            wide = Math.max(wide, width - pad * 2);
            i.imageTop = y;
            i.imageHeight = width / ratio;
            y += i.imageHeight;
        } else if (i.kind == VOICE || i.kind == FILE) {
            float width = i.kind == VOICE ? 214 * U : (52 + 8) * U + Math.min(210 * U, Math.max(head.measureText(clip(i.title, head, 210 * U)), small.measureText(clip(i.note, small, 210 * U)) + (clockWidth > 0 ? clockWidth + 10 * U : 0)));
            wide = Math.max(wide, width);
            y += 46 * U;
        }
        if (!TextUtils.isEmpty(said)) {
            if (i.kind != TEXT) y += 7 * U;
            StaticLayout l = lines(said, (int) most);
            float line = 0;
            for (int n = 0; n < l.getLineCount(); n++) line = Math.max(line, l.getLineWidth(n));
            i.layout = l = lines(said, (int) Math.ceil(Math.min(most, Math.max(line, wide)) + 1));
            wide = Math.max(wide, line);
            i.textY = y;
            y += l.getHeight();
            float tail = l.getLineWidth(l.getLineCount() - 1);
            if (clockWidth > 0) {
                if (tail + 10 * U + clockWidth <= most) {
                    wide = Math.max(wide, tail + 10 * U + clockWidth);
                    i.timeY = y - 2.5f * U;
                } else {
                    y += 14 * U;
                    i.timeY = y - 1.5f * U;
                }
            }
            y += 8 * U;
        } else if (photo) {
            i.chip = clockWidth > 0;
            i.timeY = y - 11 * U;
        } else {
            y += 6 * U;
            if (clockWidth > 0) i.timeY = y - 8 * U;
        }
        i.textX = pad;
        i.w = wide + pad * 2;
        i.h = y;
        i.timeX = i.w - pad - clockWidth;
    }

    private StaticLayout lines(CharSequence said, int width) {
        return new StaticLayout(said, body, width, Layout.Alignment.ALIGN_NORMAL, 1.06f, 0, false);
    }

    private static String clip(CharSequence s, TextPaint p, float max) {
        return s == null ? "" : TextUtils.ellipsize(s, p, max, TextUtils.TruncateAt.END).toString();
    }

    // ---------- рисунок ----------

    public Bitmap render() {
        Bitmap b = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888);
        draw(new Canvas(b));
        return b;
    }

    /** Рисует в пикселях картинки: масштаб — забота того, кто зовёт. */
    public void draw(Canvas c) {
        if (theme == null) return;
        c.drawColor(theme.bg);
        if (art != null) {
            float k = Math.max(W / (float) art.getWidth(), height / (float) art.getHeight()), w = art.getWidth() * k, h = art.getHeight() * k;
            rect.set((W - w) / 2, (height - h) / 2, (W + w) / 2, (height + h) / 2);
            c.drawBitmap(art, null, rect, picture);
        }
        if (hasHeader()) header(c);
        for (float[] d : days) pill(c, items.get((int) d[1]).day, W / 2f, d[0], small, theme.text);
        Shader own = new LinearGradient(0, 0, 0, height, theme.out1, theme.out2, Shader.TileMode.CLAMP);
        for (int n = 0; n < shown; n++) {
            Item i = items.get(n);
            c.save();
            c.translate(i.x, i.y);
            one(c, i, own);
            c.restore();
            if (group && !i.out && i.last) avatar(c, i);
        }
        pill(c, "SladkiyGram", W / 2f, height - 22 * U, strong, theme.sub);
    }

    private void header(Canvas c) {
        String name = clip(title, head, 240 * U);
        float w = head.measureText(name) + 58 * U, x = (W - w) / 2, y = 16 * U, h = 42 * U;
        shade(theme.bar, 244);
        rect.set(x, y, x + w, y + h);
        c.drawRoundRect(rect, h / 2, h / 2, fill);
        fill.clearShadowLayer();
        if (titleAvatar != null) round(c, titleAvatar, x + 5 * U, y + 5 * U, 32 * U);
        head.setColor(theme.text);
        c.drawText(name, x + 45 * U, y + 26.5f * U, head);
    }

    private void pill(Canvas c, String s, float cx, float cy, TextPaint p, int color) {
        float w = p.measureText(s) + 22 * U, h = 23 * U;
        fill.setShader(null);
        fill.setColor(ColorUtils.setAlphaComponent(theme.bar, 214));
        rect.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        c.drawRoundRect(rect, h / 2, h / 2, fill);
        p.setColor(color);
        c.drawText(s, cx - w / 2 + 11 * U, cy + p.getTextSize() * 0.35f, p);
    }

    private void shade(int color, int alpha) {
        fill.setShader(null);
        fill.setColor(ColorUtils.setAlphaComponent(color, alpha));
        fill.setShadowLayer(2.2f * U, 0, 0.9f * U, 0x30000000);
    }

    private void avatar(Canvas c, Item i) {
        float size = 34 * U, x = 12 * U, y = i.y + i.h - size;
        int n = people.indexOf(i.author);
        if (names) {
            if (i.avatar != null) round(c, i.avatar, x, y, size);
            return;
        }
        shade(theme.in, 255);
        c.drawCircle(x + size / 2, y + size / 2, size / 2, fill);
        fill.clearShadowLayer();
        if (n < 0 || n >= faces.length || faces[n] == null) return;
        Bitmap face = faces[n];
        BitmapShader shader = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        float k = size * 1.02f / face.getWidth();
        m.setScale(k, k);
        m.postTranslate(x - size * 0.01f, y + size * 0.01f);
        shader.setLocalMatrix(m);
        picture.setShader(shader);
        c.drawCircle(x + size / 2, y + size / 2, size / 2, picture);
        picture.setShader(null);
    }

    private static void round(Canvas c, ImageReceiver image, float x, float y, float size) {
        image.setRoundRadius((int) (size / 2));
        image.setImageCoords(x, y, size, size);
        image.draw(c);
    }

    private void one(Canvas c, Item i, Shader own) {
        int text = i.out ? Color.WHITE : theme.text, accent = i.out ? Color.WHITE : theme.accent, sub = i.out ? theme.outSub : theme.sub;
        float pad = 11 * U;
        if (i.kind == STICKER || i.kind == ROUND) {
            if (i.image != null) {
                i.image.setRoundRadius(i.kind == ROUND ? (int) (i.h / 2) : 0);
                i.image.setImageCoords(0, 0, i.w, i.h);
                i.image.draw(c);
            }
            if (i.chip) chip(c, i);
            return;
        }
        float big = 17 * U, near = 6 * U;
        float topLeft = i.out || i.first ? big : near, bottomLeft = i.out ? big : i.last ? near * 0.6f : near;
        float topRight = !i.out || i.first ? big : near, bottomRight = !i.out ? big : i.last ? near * 0.6f : near;
        path.rewind();
        rect.set(0, 0, i.w, i.h);
        path.addRoundRect(rect, new float[]{topLeft, topLeft, topRight, topRight, bottomRight, bottomRight, bottomLeft, bottomLeft}, Path.Direction.CW);
        shade(theme.in, 255);
        if (i.out) {
            fill.setColor(theme.out1);
            Matrix m = new Matrix();
            m.setTranslate(0, -i.y);
            own.setLocalMatrix(m); // переход цвета общий на всю картинку
            fill.setShader(own);
        }
        c.drawPath(path, fill);
        fill.setShader(null);
        fill.clearShadowLayer();

        float y = 8 * U, inner = i.w - pad * 2;
        if (i.top != null) {
            strong.setColor(accent);
            c.drawText(clip(i.top, strong, inner), pad, y + 12.5f * U, strong);
            y += 18 * U;
        }
        if (i.reposted != null) {
            small.setColor(accent);
            c.drawText(clip(i.reposted, small, inner), pad, y + 12 * U, small);
        }
        if (i.reply) reply(c, i, pad, inner, accent, text);
        if (i.kind == PICTURE) photo(c, i, topLeft, topRight, bottomRight, bottomLeft);
        else if (i.kind == VOICE) voice(c, i, pad, accent, sub);
        else if (i.kind == FILE) file(c, i, pad, inner, accent, text, sub);
        if (i.layout != null) {
            body.setColor(text);
            body.linkColor = accent;
            c.save();
            c.translate(i.textX, i.textY);
            i.layout.draw(c);
            c.restore();
        }
        if (i.chip) {
            chip(c, i);
        } else if (time) {
            clock.setColor(sub);
            c.drawText(i.time, i.timeX, i.timeY, clock);
        }
    }

    private void chip(Canvas c, Item i) {
        fill.setColor(0x66000000);
        rect.set(i.timeX - 6 * U, i.timeY - 12 * U, i.timeX + clock.measureText(i.time) + 6 * U, i.timeY + 4.5f * U);
        c.drawRoundRect(rect, 9 * U, 9 * U, fill);
        clock.setColor(Color.WHITE);
        c.drawText(i.time, i.timeX, i.timeY, clock);
    }

    private void reply(Canvas c, Item i, float x, float inner, int accent, int text) {
        float h = (i.quoted == null ? 22 : 36) * U, y = i.replyTop;
        fill.setColor(ColorUtils.setAlphaComponent(accent, 34));
        rect.set(x, y, x + inner, y + h);
        c.drawRoundRect(rect, 5 * U, 5 * U, fill);
        c.save();
        c.clipRect(x, y, x + 3 * U, y + h);
        fill.setColor(accent);
        c.drawRoundRect(rect, 5 * U, 5 * U, fill);
        c.restore();
        if (i.quoted != null) {
            strong.setColor(accent);
            c.drawText(clip(i.quoted, strong, inner - 18 * U), x + 9 * U, y + 14.5f * U, strong);
        }
        small.setColor(text);
        CharSequence line = TextUtils.ellipsize(i.quote, small, inner - 18 * U, TextUtils.TruncateAt.END);
        c.drawText(line.toString(), x + 9 * U, y + (i.quoted == null ? 15.5f : 29.5f) * U, small);
    }

    private void photo(Canvas c, Item i, float topLeft, float topRight, float bottomRight, float bottomLeft) {
        boolean above = i.imageTop > 0, below = i.layout != null; // к тексту картинка прилегает ровным краем
        fill.setColor(ColorUtils.setAlphaComponent(i.out ? Color.WHITE : theme.accent, 40));
        path.rewind();
        rect.set(0, i.imageTop, i.w, i.imageTop + i.imageHeight);
        float a = above ? 0 : topLeft, b = above ? 0 : topRight, e = below ? 0 : bottomRight, f = below ? 0 : bottomLeft;
        path.addRoundRect(rect, new float[]{a, a, b, b, e, e, f, f}, Path.Direction.CW);
        c.drawPath(path, fill);
        if (i.image != null) {
            i.image.setRoundRadius((int) a, (int) b, (int) e, (int) f);
            i.image.setImageCoords(0, i.imageTop, i.w, i.imageHeight);
            i.image.draw(c);
        }
        float cx = i.w / 2, cy = i.imageTop + i.imageHeight / 2;
        if (i.title != null) { // фото под спойлером
            small.setColor(i.out ? Color.WHITE : theme.text);
            c.drawText(i.title, cx - small.measureText(i.title) / 2, cy + 4 * U, small);
        } else if (i.info != null) {
            fill.setColor(0x66000000);
            c.drawCircle(cx, cy, 24 * U, fill);
            play(c, cx, cy, 24 * U, Color.WHITE);
        }
    }

    private void play(Canvas c, float cx, float cy, float r, int color) {
        path.rewind();
        path.moveTo(cx - r * 0.26f, cy - r * 0.42f);
        path.lineTo(cx + r * 0.46f, cy);
        path.lineTo(cx - r * 0.26f, cy + r * 0.42f);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    /** Значок на круге. В тёмных темах акцент светлый, поэтому и значок тёмный. */
    private int ink(Item i) {
        return i.out ? theme.out1 : theme.dark ? theme.in : Color.WHITE;
    }

    private float disc(Canvas c, Item i, float x, int accent) {
        float r = 22 * U, cy = i.bodyTop + 23 * U;
        fill.setColor(accent);
        c.drawCircle(x + r, cy, r, fill);
        return cy;
    }

    private void voice(Canvas c, Item i, float x, int accent, int sub) {
        float cy = disc(c, i, x, accent), left = x + 53 * U, step = 4 * U, mid = i.bodyTop + 16 * U;
        play(c, x + 22 * U, cy, 22 * U, ink(i));
        fill.setColor(accent);
        for (int n = 0; n < 40; n++) {
            float at = i.wave == null || i.wave.length == 0 ? 0.1f : i.wave[n * i.wave.length / 40], half = (1 + 9.5f * at) * U;
            rect.set(left + n * step, mid - half, left + n * step + 2.2f * U, mid + half);
            c.drawRoundRect(rect, 1.1f * U, 1.1f * U, fill);
        }
        small.setColor(sub);
        if (i.info != null) c.drawText(i.info, left, i.bodyTop + 41 * U, small);
    }

    private void file(Canvas c, Item i, float x, float inner, int accent, int text, int sub) {
        float cy = disc(c, i, x, accent), cx = x + 22 * U;
        int ink = ink(i);
        if (i.song) {
            play(c, cx, cy, 22 * U, ink);
        } else {
            fill.setColor(ink);
            for (int n = 0; n < 3; n++) {
                rect.set(cx - 9 * U, cy + (n * 6 - 7) * U, cx + (n == 2 ? 3 : 9) * U, cy + (n * 6 - 4.6f) * U);
                c.drawRoundRect(rect, 1.2f * U, 1.2f * U, fill);
            }
        }
        boolean two = !TextUtils.isEmpty(i.note);
        head.setColor(text);
        c.drawText(clip(i.title, head, inner - 53 * U), x + 53 * U, i.bodyTop + (two ? 20 : 28) * U, head);
        small.setColor(sub);
        float free = inner - 53 * U - (time && i.layout == null ? clock.measureText(i.time) + 10 * U : 0); // справа внизу стоит время
        if (two) c.drawText(clip(i.note, small, free), x + 53 * U, i.bodyTop + 38 * U, small);
    }
}

package org.telegram.messenger;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.ui.ActionBar.Theme;

import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;

/**
 * SladkiyGram: питомец темы. Живёт внизу списка чатов: гуляет, плавает или летает, радуется сообщениям и касанию, засыпает от скуки.
 * Ленты кадров (6 в ряд: 12 спокойных, 6 спящих, 6 радостных) и pets.json рисует sladkiy/art/pets.js, веб берёт те же файлы.
 */
public class SladkiyPet extends View {

    public static final int WIDTH = 96, HEIGHT = 112;
    private static final int COLUMNS = 6, ROWS = 4;
    private static final int IDLE = 0, SLEEP = 12, HAPPY = 18;
    private static final long SLEEP_AFTER = 60_000, HAPPY_TIME = 1800;

    private static class Kind {
        String art, name, move;
        String[] says;
        int look; // куда смотрит на рисунке: 1 вправо, -1 влево, 0 прямо на нас
    }

    private static Kind[] kinds;
    private static final HashMap<String, SoftReference<Bitmap>> sheets = new HashMap<>();
    private static WeakReference<SladkiyPet> current = new WeakReference<>(null);

    private static synchronized Kind[] kinds() {
        if (kinds != null) return kinds;
        try (java.io.InputStream in = ApplicationLoader.applicationContext.getAssets().open("sladkiy_themes/pets.json")) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            JSONArray list = new JSONArray(out.toString("UTF-8"));
            Kind[] found = new Kind[list.length()];
            for (int i = 0; i < found.length; i++) {
                JSONObject o = list.getJSONObject(i);
                Kind k = found[i] = new Kind();
                k.art = o.getString("id");
                k.name = o.getString("name");
                k.move = o.getString("move");
                k.look = o.optInt("look");
                JSONArray says = o.getJSONArray("says");
                k.says = new String[says.length()];
                for (int j = 0; j < k.says.length; j++) k.says[j] = says.getString(j);
            }
            return kinds = found;
        } catch (Exception e) {
            FileLog.e(e);
            return kinds = new Kind[0];
        }
    }

    /** Имена для выбора: первым — «Из темы». */
    public static String[] names() {
        Kind[] all = kinds();
        String[] names = new String[all.length + 1];
        names[0] = "Из темы";
        for (int i = 0; i < all.length; i++) names[i + 1] = all[i].name;
        return names;
    }

    /** Кто живёт в теме, а с {@code step} — следующие по порядку. Нужны, когда вместо людей рисуют питомцев. */
    static int neighbour(String art, int step) {
        Kind[] all = kinds();
        int from = 0;
        for (int i = 0; i < all.length; i++) if (all[i].art.equals(art)) from = i;
        return all.length == 0 ? -1 : (from + step * 5) % all.length; // шаг 5: соседи по списку бывают похожи
    }

    static String nameOf(int index) {
        Kind[] all = kinds();
        return index < 0 || index >= all.length ? null : all[index].name;
    }

    /** Питомец целиком в квадрате, чтобы влез и в круг. Читает файл. */
    static Bitmap face(int index) {
        Kind[] all = kinds();
        if (index < 0 || index >= all.length) return null;
        Bitmap sheet = SladkiyThemes.load(all[index].art + "-pet", 1);
        if (sheet == null) return null;
        int cell = sheet.getWidth() / COLUMNS;
        int tall = sheet.getHeight() / ROWS, left = cell, right = 0, top = tall, bottom = 0;
        int[] row = new int[cell];
        for (int y = 0; y < tall; y += 2) {
            sheet.getPixels(row, 0, cell, 0, y, cell, 1);
            for (int x = 0; x < cell; x += 2) {
                if (row[x] >>> 24 < 120) continue; // тень и блёстки не в счёт
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
            }
        }
        if (right <= left) return null;
        float half = Math.max(right - left, bottom - top) * 0.56f, cx = (left + right) / 2f, cy = (top + bottom) / 2f;
        int side = Math.min(256, Math.round(half * 2));
        Bitmap face = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(face);
        c.scale(side / (half * 2), side / (half * 2));
        c.translate(half - cx, half - cy);
        c.clipRect(0, 0, cell, tall);
        c.drawBitmap(sheet, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        sheet.recycle();
        return face;
    }

    public static int kind() {
        return Math.max(0, Math.min(kinds().length, SladkiyFeatures.integer(SladkiyFeatures.PET_KIND, 0)));
    }

    /** Кто сейчас: выбранный или тот, что живёт в теме. Без сладкой темы приходит единорожек. */
    private static Kind now() {
        Kind[] all = kinds();
        if (all.length == 0) return null;
        int picked = kind();
        if (picked > 0) return all[picked - 1];
        int id = SladkiyThemes.currentId();
        String art = "candy";
        if (id == SladkiyThemes.NEW_YEAR.id) art = SladkiyThemes.NEW_YEAR.art;
        for (SladkiyThemes.Sweet s : SladkiyThemes.ALL) if (s.id == id) art = s.art;
        for (Kind k : all) if (k.art.equals(art)) return k;
        return all[0];
    }

    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path heart = new Path();
    private final RectF rect = new RectF();
    private final Rect from = new Rect();
    private final Random rnd = new Random();
    private final boolean preview;

    private Kind who;
    private Bitmap sheet;
    private long checkedAt, bornAt = SystemClock.elapsedRealtime(), shownAt;

    private String say;
    private long touchedAt = SystemClock.elapsedRealtime(), happyUntil, jumpAt, sayUntil;

    private float x, targetX = -1, turn = 1;
    private long lastFrame, nextWalk;

    private final ArrayList<float[]> hearts = new ArrayList<>(); // x, y, скорость вбок, возраст, размер
    private float strokeX, strokeY, stroked;

    public SladkiyPet(Context context) {
        this(context, false);
    }

    /** preview — для настроек: сразу радуется и не слушает сообщения. */
    public SladkiyPet(Context context, boolean preview) {
        super(context);
        this.preview = preview;
        text.setTextSize(AndroidUtilities.dp(12));
        text.setTextAlign(Paint.Align.CENTER);
        heart.moveTo(0, .9f);
        heart.cubicTo(-1.5f, -.1f, -.8f, -1.1f, 0, -.35f);
        heart.cubicTo(.8f, -1.1f, 1.5f, -.1f, 0, .9f);
        setContentDescription("Питомец");
        if (!preview) current = new WeakReference<>(this);
        nextWalk = SystemClock.elapsedRealtime() + 2500;
        refresh();
    }

    /** Включили, выключили или сменили в настройках. */
    public void refresh() {
        setVisibility(preview || SladkiyFeatures.pet() ? VISIBLE : GONE);
        checkedAt = 0;
        invalidate();
    }

    /** Новое сообщение: питомец радуется. */
    public static void onMessage(boolean out) {
        if (!SladkiyFeatures.pet()) return;
        AndroidUtilities.runOnUIThread(() -> {
            SladkiyPet p = current.get();
            if (p != null && p.isAttachedToWindow()) p.react();
        });
    }

    public void react() {
        long now = SystemClock.elapsedRealtime();
        jumpAt = touchedAt = now;
        happyUntil = now + HAPPY_TIME;
        if (who != null) say = who.says[rnd.nextInt(who.says.length)];
        sayUntil = happyUntil;
        invalidate();
    }

    // реагировать на входящие, пока список чатов на экране
    private int observedAccount = -1;
    private final NotificationCenter.NotificationCenterDelegate observer = (id, account, args) -> {
        if (id != NotificationCenter.didReceiveNewMessages || args.length < 3 || (Boolean) args[2]) return;
        @SuppressWarnings("unchecked")
        ArrayList<MessageObject> arr = (ArrayList<MessageObject>) args[1];
        if (arr == null) return;
        for (MessageObject m : arr) {
            if (m != null && !m.isOut()) {
                react();
                return;
            }
        }
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (preview) return;
        observedAccount = UserConfig.selectedAccount;
        NotificationCenter.getInstance(observedAccount).addObserver(observer, NotificationCenter.didReceiveNewMessages);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (observedAccount >= 0) {
            NotificationCenter.getInstance(observedAccount).removeObserver(observer, NotificationCenter.didReceiveNewMessages);
            observedAccount = -1;
        }
    }

    // ---------- касание: ткнуть или погладить ----------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // мимо зверька касание уходит чатам под ним
                if (Math.hypot(e.getX() - getWidth() / 2f, e.getY() - (getHeight() - AndroidUtilities.dp(40))) > AndroidUtilities.dp(38)) return false;
                strokeX = e.getX();
                strokeY = e.getY();
                stroked = 0;
                targetX = -1;
                return true;
            case MotionEvent.ACTION_MOVE: {
                float d = (float) Math.hypot(e.getX() - strokeX, e.getY() - strokeY);
                strokeX = e.getX();
                strokeY = e.getY();
                stroked += d;
                if (stroked > AndroidUtilities.dp(16)) {
                    stroked -= AndroidUtilities.dp(16);
                    touchedAt = SystemClock.elapsedRealtime();
                    happyUntil = touchedAt + 900;
                    if (hearts.size() < 14) addHeart(strokeX, strokeY);
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                performClick();
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        react();
        for (int i = 0; i < 4; i++) addHeart(getWidth() / 2f + (i - 1.5f) * AndroidUtilities.dp(13), getHeight() - AndroidUtilities.dp(56));
        AndroidUtilities.vibrateCursor(this);
        return true;
    }

    private void addHeart(float hx, float hy) {
        hearts.add(new float[]{hx, hy, (rnd.nextFloat() - .5f) * AndroidUtilities.dp(26), 0, AndroidUtilities.dp(4 + rnd.nextInt(4))});
    }

    // ---------- рисование ----------

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(AndroidUtilities.dp(WIDTH), AndroidUtilities.dp(HEIGHT));
    }

    private void check(long now) {
        if (now - checkedAt < 1000) return;
        checkedAt = now;
        Kind next = now();
        if (next == null || next == who && sheet != null) return;
        final Kind wanted = next;
        if (who != next) {
            who = next;
            sheet = null;
        }
        SoftReference<Bitmap> kept = sheets.get(wanted.art);
        Bitmap ready = kept == null ? null : kept.get();
        if (ready != null) {
            sheet = ready;
            shownAt = now;
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            Bitmap b = SladkiyThemes.load(wanted.art + "-pet", 1);
            AndroidUtilities.runOnUIThread(() -> {
                if (b == null) return;
                sheets.put(wanted.art, new SoftReference<>(b));
                if (who != wanted) return;
                sheet = b;
                shownAt = SystemClock.elapsedRealtime();
                invalidate();
            });
        });
    }

    /** Прогулка: выбираем точку, идём, отдыхаем. Справа не заходим под круглую кнопку. */
    private float walk(long now, float dt, boolean busy) {
        View parent = (View) getParent();
        float room = parent == null ? 0 : parent.getWidth() - getWidth() - AndroidUtilities.dp(preview ? 0 : 96);
        if (room < AndroidUtilities.dp(40)) return 0;
        boolean fromRight = getLeft() > parent.getWidth() / 2;
        float speed = 0;
        if (busy) {
            targetX = -1;
            nextWalk = Math.max(nextWalk, now + 1500);
        } else if (targetX < 0) {
            if (now > nextWalk) {
                float to = rnd.nextFloat() * room;
                if (Math.abs(to - x) > AndroidUtilities.dp(36)) targetX = to;
            }
        } else {
            float v = AndroidUtilities.dp("swim".equals(who.move) || "fly".equals(who.move) ? 34 : "hop".equals(who.move) ? 40 : 24);
            float d = targetX - x;
            speed = Math.signum(d);
            if ("hop".equals(who.move)) v *= hopping(now) > 0 ? 1.6f : 0;
            x += speed * Math.min(Math.abs(d), v * dt);
            if (Math.abs(targetX - x) < 1) {
                targetX = -1;
                nextWalk = now + 5000 + rnd.nextInt(9000);
            }
        }
        x = Math.max(0, Math.min(room, x));
        setTranslationX(fromRight ? -x : x);
        return fromRight ? -speed : speed;
    }

    private float hopping(long now) {
        return Math.max(0, (float) Math.sin((now - bornAt) / 1000f * Math.PI * 2 / .85f));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.elapsedRealtime();
        float dt = lastFrame == 0 ? 0 : Math.min(.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        check(now);
        if (sheet == null || who == null) {
            postInvalidateDelayed(120);
            return;
        }
        float t = (now - bornAt) / 1000f;
        boolean happy = now < happyUntil, asleep = !happy && !preview && now - touchedAt > SLEEP_AFTER;
        boolean calm = LiteMode.isPowerSaverApplied();
        float going = calm || !SladkiyFeatures.petWalks() ? 0 : walk(now, dt, happy || asleep);
        boolean floats = "swim".equals(who.move) || "fly".equals(who.move);

        int frame = asleep ? SLEEP + (int) (t * 1.6f) % 6 : happy ? HAPPY + (int) (t * 11) % 6 : IDLE + (int) (t * (going != 0 ? 11 : 5)) % 12;
        float size = AndroidUtilities.dp(76), cx = getWidth() / 2f, ground = getHeight() - AndroidUtilities.dp(6);
        float up = 0, lean = 0, squash = 1;
        if (floats && !asleep) up = AndroidUtilities.dp(5) + (float) Math.sin(t * 2.2f) * AndroidUtilities.dp(4);
        if (going != 0) {
            if (floats) lean = going * 5;
            else if ("hop".equals(who.move)) up += hopping(now) * AndroidUtilities.dp(13);
            else {
                lean = (float) Math.sin(t * 11) * 4;
                up += Math.abs((float) Math.sin(t * 11)) * AndroidUtilities.dp(2.5f);
            }
        }
        if (now - jumpAt < 650) {
            float k = (now - jumpAt) / 650f;
            up += (float) Math.sin(Math.PI * k) * AndroidUtilities.dp(16);
            squash = 1 + (float) Math.sin(Math.PI * 2 * k) * .07f;
        }
        // кто нарисован сбоку, поворачивается туда, куда идёт
        if (who.look != 0) turn += ((going != 0 ? going * who.look : turn < 0 ? -1 : 1) - turn) * Math.min(1, dt * 9);
        else turn = 1;

        int w = sheet.getWidth() / COLUMNS, h = sheet.getHeight() / ROWS;
        from.set(frame % COLUMNS * w, frame / COLUMNS * h, frame % COLUMNS * w + w, frame / COLUMNS * h + h);
        fill.setColor(0xFF000000);
        fill.setAlpha((int) (34 * Math.max(0, 1 - up / AndroidUtilities.dp(26))));
        rect.set(cx - size * .27f, ground - AndroidUtilities.dp(5), cx + size * .27f, ground + AndroidUtilities.dp(1));
        canvas.drawOval(rect, fill);
        canvas.save();
        canvas.translate(cx, ground - up);
        canvas.rotate(lean);
        canvas.scale(turn / squash, squash);
        paint.setAlpha((int) (255 * Math.min(1, (now - shownAt) / 220f)));
        rect.set(-size / 2, -size, size / 2, 0);
        canvas.drawBitmap(sheet, from, rect, paint);
        canvas.restore();

        fill.setColor(0xFFFF5C8D);
        for (int i = hearts.size() - 1; i >= 0; i--) {
            float[] p = hearts.get(i);
            p[3] += dt / 1.1f;
            if (p[3] >= 1) {
                hearts.remove(i);
                continue;
            }
            p[0] += p[2] * dt;
            p[1] -= AndroidUtilities.dp(42) * dt;
            float grow = Math.min(1, p[3] * 5) * p[4];
            fill.setAlpha((int) (235 * Math.min(1, (1 - p[3]) * 2.2f)));
            canvas.save();
            canvas.translate(p[0], p[1]);
            canvas.rotate((float) Math.sin(p[3] * 7 + i) * 14);
            canvas.scale(grow, grow);
            canvas.drawPath(heart, fill);
            canvas.restore();
        }
        if (say != null && now < sayUntil) {
            float left = Math.min(1, (sayUntil - now) / 160f), wide = text.measureText(say) + AndroidUtilities.dp(16), top = AndroidUtilities.dp(3);
            rect.set(cx - wide / 2, top, cx + wide / 2, top + AndroidUtilities.dp(22));
            fill.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            fill.setAlpha((int) (255 * left));
            fill.setShadowLayer(AndroidUtilities.dp(2), 0, AndroidUtilities.dp(1), 0x33000000);
            canvas.drawRoundRect(rect, AndroidUtilities.dp(11), AndroidUtilities.dp(11), fill);
            fill.clearShadowLayer();
            text.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            text.setAlpha((int) (255 * left));
            canvas.drawText(say, cx, rect.centerY() + AndroidUtilities.dp(4), text);
        } else if (asleep) {
            for (int i = 0; i < 3; i++) {
                float k = (t * .32f + i / 3f) % 1f;
                text.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                text.setAlpha((int) (220 * Math.sin(Math.PI * k)));
                text.setTextSize(AndroidUtilities.dp(9 + 5 * k));
                canvas.drawText("z", cx + AndroidUtilities.dp(20 + 14 * k), ground - AndroidUtilities.dp(42 + 34 * k), text);
            }
            text.setTextSize(AndroidUtilities.dp(12));
        }
        // 30 кадров в секунду, во сне и при энергосбережении реже
        postInvalidateDelayed(asleep || calm ? 90 : 33);
    }
}

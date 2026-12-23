package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.ui.Cells.BaseCell;
import org.telegram.ui.Cells.ChatActionCell;
import org.telegram.ui.Cells.ChatMessageCell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * SladkiyGram: удалённое сообщение рассыпается не в пыль, а в материал темы: лепестки, пузыри, снег, капли глазури или искры.
 * Рисуется поверх списка сообщений: снимок гаснет плитками слева направо, из каждой что-нибудь вылетает. Близнец в вебе — scatter.ts.
 */
public final class SladkiyScatter extends Drawable {

    public static final String KEY = "sweetDelete";
    private static final int SWEEP = 620, MOST_TILES = 340, MOST_BITS = 110;

    /** Стоит сладкая тема, анимации не выключены. */
    public static boolean on() {
        return SladkiyFeatures.bool(KEY, true) && SladkiyThemes.hasArt() && SladkiyBurst.allowed();
    }

    private static final Map<RecyclerView, SladkiyScatter> all = new WeakHashMap<>();

    /** Снимает сообщения и сразу прячет их. {@code done} — список может убрать их насовсем. */
    public static void play(RecyclerView list, ArrayList<View> views, Runnable done) {
        try {
            Rect box = new Rect();
            Bitmap shot = shoot(list, views, box);
            if (shot != null) {
                SladkiyScatter s = all.get(list);
                if (s == null) {
                    all.put(list, s = new SladkiyScatter(list));
                    list.addOnScrollListener(new RecyclerView.OnScrollListener() {
                        @Override
                        public void onScrolled(RecyclerView view, int dx, int dy) {
                            SladkiyScatter own = all.get(view);
                            if (own != null) own.scrolled(dy);
                        }
                    });
                }
                s.add(shot, box);
            }
        } catch (Throwable e) { // без красоты, но сообщение исчезнет
            FileLog.e(e);
        }
        for (View v : views) {
            v.setVisibility(View.GONE);
            if (v instanceof ChatMessageCell) {
                ((ChatMessageCell) v).setCheckBoxVisible(false, false);
                ((ChatMessageCell) v).setChecked(false, false, false);
            }
        }
        AndroidUtilities.runOnUIThread(done, 16);
    }

    // ---------- снимок ----------

    /** Только то, что видно на экране: у длинного сообщения остальное не нужно. */
    private static Bitmap shoot(RecyclerView list, ArrayList<View> views, Rect box) {
        float left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = 0, bottom = 0;
        for (View v : views) {
            boolean cell = views.size() == 1 && v instanceof BaseCell;
            left = Math.min(left, v.getX() + (cell ? ((BaseCell) v).getBoundsLeft() : 0));
            right = Math.max(right, v.getX() + (cell ? ((BaseCell) v).getBoundsRight() : v.getWidth()));
            top = Math.min(top, v.getY());
            bottom = Math.max(bottom, v.getY() + v.getHeight());
        }
        box.set((int) Math.max(0, left), (int) Math.max(0, top), (int) Math.min(list.getWidth(), right), (int) Math.min(list.getHeight(), bottom));
        if (box.width() < 2 || box.height() < 2) return null;
        Bitmap shot = Bitmap.createBitmap(box.width(), box.height(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(shot);
        canvas.translate(-box.left, -box.top);
        for (View v : views) if (v instanceof ChatMessageCell) ((ChatMessageCell) v).drawingToBitmap = true;
        try {
            if (views.size() > 1) bubbles(canvas, views);
            for (View v : views) one(canvas, v, views.size() > 1);
        } finally {
            for (View v : views) if (v instanceof ChatMessageCell) ((ChatMessageCell) v).drawingToBitmap = false;
        }
        return shot;
    }

    /** Общий пузырь альбома список рисует сам, поэтому собираем его здесь. */
    private static void bubbles(Canvas canvas, ArrayList<View> views) {
        HashMap<MessageObject.GroupedMessages, RectF> groups = new HashMap<>();
        HashMap<MessageObject.GroupedMessages, ChatMessageCell> owners = new HashMap<>();
        for (View v : views) {
            if (!(v instanceof ChatMessageCell)) continue;
            ChatMessageCell cell = (ChatMessageCell) v;
            MessageObject.GroupedMessages group = cell.getCurrentMessagesGroup();
            MessageObject.GroupedMessagePosition place = cell.getCurrentPosition();
            if (group == null || place == null) continue;
            float x = cell.getX(), y = cell.getY() + cell.getPaddingTop();
            RectF r = new RectF(x + cell.getBackgroundDrawableLeft(), y + cell.getBackgroundDrawableTop(), x + cell.getBackgroundDrawableRight(), y + cell.getBackgroundDrawableBottom());
            if ((place.flags & MessageObject.POSITION_FLAG_TOP) == 0) r.top -= AndroidUtilities.dp(10);
            if ((place.flags & MessageObject.POSITION_FLAG_BOTTOM) == 0) r.bottom += AndroidUtilities.dp(10);
            RectF whole = groups.get(group);
            if (whole == null) groups.put(group, r);
            else whole.union(r);
            owners.put(group, cell);
        }
        for (Map.Entry<MessageObject.GroupedMessages, RectF> e : groups.entrySet()) {
            RectF r = e.getValue();
            ChatMessageCell cell = owners.get(e.getKey());
            cell.drawBackground(canvas, (int) r.left, (int) r.top, (int) r.right, (int) r.bottom, cell.isPinnedTop(), cell.isPinnedBottom(), false, 0);
        }
    }

    private static void one(Canvas canvas, View v, boolean album) {
        canvas.save();
        canvas.translate(v.getX(), v.getY());
        if (v instanceof ChatActionCell && ((ChatActionCell) v).hasGradientService()) {
            canvas.save();
            canvas.translate(((ChatActionCell) v).sideMenuWidth / 2f, v.getPaddingTop());
            ((ChatActionCell) v).drawBackground(canvas, true);
            ((ChatActionCell) v).drawReactions(canvas, true, null);
            canvas.restore();
        } else if (!album && v instanceof ChatMessageCell && ((ChatMessageCell) v).drawBackgroundInParent()) {
            canvas.save();
            canvas.translate(0, v.getPaddingTop());
            ((ChatMessageCell) v).drawBackgroundInternal(canvas, true);
            canvas.restore();
        }
        v.draw(canvas);
        if (v instanceof ChatMessageCell) {
            ChatMessageCell cell = (ChatMessageCell) v;
            ImageReceiver avatar = cell.getAvatarImage();
            if (avatar != null && avatar.getVisible()) {
                canvas.save();
                canvas.translate(0, -v.getY());
                avatar.draw(canvas);
                canvas.restore();
            }
            canvas.save();
            canvas.translate(0, v.getPaddingTop());
            cell.drawOutboundsContent(canvas);
            MessageObject.GroupedMessagePosition place = cell.getCurrentPosition();
            if (album && place != null) { // время, имя и подпись у альбома тоже рисует список
                if (place.last) cell.drawTime(canvas, 1, true);
                if (place.minX == 0 && place.minY == 0 && cell.hasNameLayout()) cell.drawNamesLayout(canvas, 1);
                if ((place.flags & cell.captionFlag()) != 0) cell.drawCaptionLayout(canvas, (place.flags & MessageObject.POSITION_FLAG_LEFT) == 0, 1);
                if ((place.flags & MessageObject.POSITION_FLAG_BOTTOM) != 0 && (place.flags & MessageObject.POSITION_FLAG_LEFT) != 0) cell.drawReactionsLayout(canvas, 1, null);
            }
            canvas.restore();
        } else if (v instanceof ChatActionCell) {
            ((ChatActionCell) v).drawOutboundsContent(canvas);
        }
        canvas.restore();
    }

    // ---------- рассыпание ----------

    private static class Shot {
        Bitmap bitmap;
        float x, y;
        int columns, rows, tile;
        long started;
        float[] order; // когда гаснет плитка, 0…1
        boolean[] fallen;
        float chance;
    }

    private static class Bit {
        float x, y, vx, vy, size, turn, spin, age, life, phase;
        int piece, color;
    }

    private final RecyclerView list;
    private final SladkiyLive brush = new SladkiyLive();
    private final ArrayList<Shot> shots = new ArrayList<>();
    private final ArrayList<Bit> bits = new ArrayList<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect from = new Rect();
    private final RectF to = new RectF();
    private final Random random = new Random();
    private long last;
    private boolean shown;

    private SladkiyScatter(RecyclerView list) {
        this.list = list;
    }

    private void add(Bitmap bitmap, Rect box) {
        Shot s = new Shot();
        s.bitmap = bitmap;
        s.x = box.left;
        s.y = box.top;
        s.tile = (int) Math.max(AndroidUtilities.dp(9), Math.ceil(Math.sqrt(box.width() * (double) box.height() / MOST_TILES)));
        s.columns = (box.width() + s.tile - 1) / s.tile;
        s.rows = (box.height() + s.tile - 1) / s.tile;
        s.order = new float[s.columns * s.rows];
        s.fallen = new boolean[s.order.length];
        for (int i = 0; i < s.order.length; i++) s.order[i] = 0.72f * (i % s.columns) / Math.max(1, s.columns - 1) + 0.28f * random.nextFloat();
        s.chance = Math.min(1, 70f / s.order.length);
        s.started = SystemClock.uptimeMillis();
        shots.add(s);
        brush.ready(list);
        if (!shown) {
            shown = true;
            last = s.started;
            setBounds(0, 0, list.getWidth(), list.getHeight());
            list.getOverlay().add(this);
        }
        invalidateSelf();
    }

    private void scrolled(int dy) {
        for (Shot s : shots) s.y -= dy;
        for (Bit b : bits) b.y -= dy;
    }

    @Override
    public void draw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        brush.ready(list);
        for (int n = shots.size() - 1; n >= 0; n--) {
            if (!shot(canvas, shots.get(n), now)) shots.remove(n);
        }
        boolean up = brush.rises();
        for (int n = bits.size() - 1; n >= 0; n--) {
            if (!bit(canvas, bits.get(n), dt, up)) bits.remove(n);
        }
        if (shots.isEmpty() && bits.isEmpty()) {
            shown = false;
            list.post(() -> {
                if (!shown) list.getOverlay().remove(this);
            });
        } else {
            list.postInvalidateOnAnimation();
        }
    }

    private boolean shot(Canvas canvas, Shot s, long now) {
        float p = (now - s.started) / (float) SWEEP;
        if (p > 1.25f) return false;
        for (int i = 0; i < s.order.length; i++) {
            float gone = (p - s.order[i]) / 0.24f; // плитка тает быстро, но не разом
            if (gone >= 1) {
                if (!s.fallen[i]) fall(s, i);
                continue;
            }
            int x = i % s.columns * s.tile, y = i / s.columns * s.tile;
            from.set(x, y, Math.min(s.bitmap.getWidth(), x + s.tile), Math.min(s.bitmap.getHeight(), y + s.tile));
            to.set(s.x + from.left, s.y + from.top, s.x + from.right, s.y + from.bottom);
            if (gone > 0) {
                if (!s.fallen[i]) fall(s, i);
                paint.setAlpha((int) (255 * (1 - gone)));
                to.inset(to.width() * 0.32f * gone, to.height() * 0.32f * gone);
                to.offset(gone * s.tile * 0.5f, 0);
            } else {
                paint.setAlpha(255);
            }
            canvas.drawBitmap(s.bitmap, from, to, paint);
        }
        return true;
    }

    private void fall(Shot s, int i) {
        s.fallen[i] = true;
        if (bits.size() >= MOST_BITS || random.nextFloat() > s.chance) return;
        int x = Math.min(s.bitmap.getWidth() - 1, i % s.columns * s.tile + s.tile / 2), y = Math.min(s.bitmap.getHeight() - 1, i / s.columns * s.tile + s.tile / 2);
        int color = s.bitmap.getPixel(x, y);
        if (Color.alpha(color) < 40) return; // мимо пузыря
        Bit b = new Bit();
        b.x = s.x + x;
        b.y = s.y + y;
        b.vx = AndroidUtilities.dp(14 + 60 * random.nextFloat());
        b.vy = AndroidUtilities.dp(-44 + 70 * random.nextFloat());
        b.size = AndroidUtilities.dp(11 + 11 * random.nextFloat());
        b.turn = 360 * random.nextFloat();
        b.spin = 220 * (random.nextFloat() - 0.5f);
        b.phase = 6.28f * random.nextFloat();
        b.life = 1 + 0.8f * random.nextFloat();
        b.piece = random.nextInt(64);
        b.color = color | 0xFF000000;
        bits.add(b);
    }

    private boolean bit(Canvas canvas, Bit b, float dt, boolean up) {
        b.age += dt;
        if (b.age >= b.life) return false;
        float drag = (float) Math.exp(-1.5 * dt);
        b.vx *= drag;
        b.vy = b.vy * drag + AndroidUtilities.dp(up ? -120 : 95) * dt;
        b.x += (b.vx + (float) Math.sin(b.age * 4.2f + b.phase) * AndroidUtilities.dp(26)) * dt;
        b.y += b.vy * dt;
        b.turn += b.spin * dt;
        float alpha = Math.min(1, (b.life - b.age) * 2.2f) * Math.min(1, b.age * 9), size = b.size * Math.min(1, 0.4f + b.age * 5);
        if (brush.drop(canvas, b.piece, b.x, b.y, size, b.turn, alpha)) return true;
        // у темы одни огоньки: искры берут цвет самого сообщения
        brush.light(canvas, b.color, b.x, b.y, size * 0.85f, alpha * 0.85f);
        brush.light(canvas, Color.WHITE, b.x, b.y, size * 0.2f, alpha);
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}

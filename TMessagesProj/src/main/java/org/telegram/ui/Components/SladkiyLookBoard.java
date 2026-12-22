package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SladkiyLook;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

/**
 * SladkiyGram 7.0: один раздел конструктора. Сверху то, что показано, ниже — то, что убрано. Нажатие переносит кнопку
 * туда или обратно, а после удержания её можно тащить: остальные покачиваются и расступаются.
 */
public class SladkiyLookBoard extends View {

    private static class Item {
        final SladkiyLook.Kind kind;
        final Drawable icon;
        final float phase;
        float x, y, toX, toY, lift;
        boolean placed;

        Item(Context context, SladkiyLook.Kind kind, float phase) {
            this.kind = kind;
            this.phase = phase;
            icon = context.getResources().getDrawable(kind.icon).mutate();
        }
    }

    private static final int SIDE = 16, PAD = 8, ROW_H = 44, TITLE = 30, PER_ROW = 5;

    private final SladkiyLook.Section section;
    private final Theme.ResourcesProvider provider;
    private final Utilities.Callback<ArrayList<String>> changed;
    private final Utilities.Callback<String> refused;
    private final ArrayList<Item> on = new ArrayList<>(), off = new ArrayList<>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG), caption = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int slop;
    private int CELL_H = 60; // выше, если подпись не влезает в одну строку
    private Item pressed, dragged;
    private float downX, downY, grabX, grabY;
    private long wiggleUntil, lastFrame;
    private float wiggle;

    public SladkiyLookBoard(Context context, SladkiyLook.Section section, ArrayList<String> shown, Theme.ResourcesProvider provider,
                            Utilities.Callback<ArrayList<String>> changed, Utilities.Callback<String> refused) {
        super(context);
        this.section = section;
        this.provider = provider;
        this.changed = changed;
        this.refused = refused;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        caption.setTextSize(dp(13));
        caption.setTypeface(AndroidUtilities.bold());
        set(shown);
    }

    public void set(ArrayList<String> shown) {
        ArrayList<Item> old = new ArrayList<>(on);
        old.addAll(off);
        on.clear();
        off.clear();
        for (String key : shown) on.add(item(old, section.kind(key)));
        for (SladkiyLook.Kind k : section.kinds) if (!shown.contains(k.key) && available(k)) off.add(item(old, k));
        requestLayout();
        invalidate();
    }

    /** Новости есть не у всех: показываем вкладку, только если Telegram её разрешил. */
    private boolean available(SladkiyLook.Kind k) {
        return section != SladkiyLook.TABS || !"news".equals(k.key)
                || org.telegram.messenger.MessagesController.getInstance(org.telegram.messenger.UserConfig.selectedAccount).newsFeedAllowed();
    }

    private Item item(ArrayList<Item> old, SladkiyLook.Kind kind) {
        for (Item i : old) if (i.kind == kind) return i;
        return new Item(getContext(), kind, on.size() * 1.7f + off.size() * 2.3f);
    }

    // ===================== раскладка =====================

    private int rows(int n) {
        return (n + PER_ROW - 1) / PER_ROW;
    }

    private int shownHeight() {
        return section.list ? Math.max(on.size(), 1) * ROW_H + PAD * 2 : Math.max(rows(on.size()), 1) * CELL_H + PAD * 2;
    }

    private int height() {
        if (section.list) return Math.max(shownHeight(), TITLE + off.size() * ROW_H + PAD) + 16;
        return shownHeight() + TITLE + Math.max(rows(off.size()), 1) * CELL_H + 12;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        CELL_H = 60;
        text.setTextSize(dp(11));
        if (!section.list) for (SladkiyLook.Kind k : section.kinds) if (k.name.indexOf(' ') > 0 && text.measureText(k.name) > cell(width) - dp(4)) CELL_H = 72;
        setMeasuredDimension(width, dp(height()));
    }

    /** Граница между показанным и убранным: в списке — по ширине, в рядах — по высоте. */
    private boolean overShown(float x, float y) {
        return section.list ? x < listWidth() + dp(SIDE) : y < dp(shownHeight() + TITLE / 2);
    }

    private float listWidth() {
        return Math.min(dp(220), (getWidth() - dp(SIDE) * 3) * .54f);
    }

    private float cell() {
        return cell(getWidth());
    }

    private static float cell(int width) {
        return (width - dp(SIDE + PAD) * 2f) / PER_ROW;
    }

    private void place() {
        for (int part = 0; part < 2; part++) {
            ArrayList<Item> list = part == 0 ? on : off;
            for (int i = 0; i < list.size(); i++) {
                Item item = list.get(i);
                if (section.list) {
                    item.toX = part == 0 ? dp(SIDE) : listWidth() + dp(SIDE * 2);
                    item.toY = part == 0 ? dp(PAD + i * ROW_H) : dp(TITLE + i * ROW_H);
                } else {
                    // неполный последний ряд стоит по центру, как на настоящей панели
                    int row = i / PER_ROW, inRow = Math.min(PER_ROW, list.size() - row * PER_ROW);
                    float width = part == 0 ? (getWidth() - dp(SIDE + PAD) * 2f) / inRow : cell();
                    item.toX = dp(SIDE + PAD) + width * (i % PER_ROW) + (width - cell()) / 2;
                    item.toY = part == 0 ? dp(PAD + row * CELL_H) : dp(shownHeight() + TITLE + row * CELL_H);
                }
                if (!item.placed) {
                    item.x = item.toX;
                    item.y = item.toY;
                    item.placed = true;
                }
            }
        }
    }

    private float itemWidth(Item item) {
        return !section.list ? cell() : on.contains(item) ? listWidth() : getWidth() - listWidth() - dp(SIDE * 3);
    }

    private Item at(float x, float y) {
        for (int part = 0; part < 2; part++) {
            for (Item i : part == 0 ? on : off) {
                if (x >= i.toX && x < i.toX + itemWidth(i) && y >= i.toY && y < i.toY + dp(section.list ? ROW_H : CELL_H)) return i;
            }
        }
        return null;
    }

    // ===================== касания =====================

    private final Runnable pickUp = () -> {
        if (pressed == null) return;
        dragged = pressed;
        pressed = null;
        grabX = downX - dragged.x;
        grabY = downY - dragged.y;
        getParent().requestDisallowInterceptTouchEvent(true);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        wiggleUntil = Long.MAX_VALUE;
        invalidate();
    };

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = at(x, y);
                downX = x;
                downY = y;
                if (pressed == null) return false;
                postDelayed(pickUp, 220);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragged != null) {
                    dragged.x = x - grabX;
                    dragged.y = y - grabY;
                    move(x, y);
                    invalidate();
                } else if (pressed != null && Math.hypot(x - downX, y - downY) > slop) {
                    release();
                }
                return true;
            case MotionEvent.ACTION_UP:
                Item tapped = pressed;
                boolean wasDragged = dragged != null;
                release();
                if (wasDragged) report();
                else if (tapped != null) {
                    playSoundEffect(android.view.SoundEffectConstants.CLICK);
                    if (toggle(tapped)) report();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                boolean moved = dragged != null;
                release();
                if (moved) report();
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void release() {
        removeCallbacks(pickUp);
        if (dragged != null) wiggleUntil = System.currentTimeMillis() + 900;
        pressed = null;
        dragged = null;
        invalidate();
    }

    private void report() {
        ArrayList<String> keys = new ArrayList<>();
        for (Item i : on) keys.add(i.kind.key);
        changed.run(keys);
        requestLayout();
    }

    /** null — можно, иначе причина. */
    private String whyNot(Item item, boolean show) {
        if (show) return on.size() >= section.max ? "Больше не помещается: сначала убери что-нибудь" : null;
        if (item.kind.locked) return "«" + item.kind.name + "» убрать нельзя, только переставить";
        if (section == SladkiyLook.TABS) {
            ArrayList<String> rest = new ArrayList<>();
            for (Item i : on) if (i != item) rest.add(i.kind.key);
            if (!SladkiyLook.reachable(rest)) return "Оставь профиль или настройки, иначе в них не попасть";
        }
        return null;
    }

    private boolean toggle(Item item) {
        boolean show = !on.contains(item);
        String why = whyNot(item, show);
        if (why != null) {
            refused.run(why);
            return false;
        }
        (show ? off : on).remove(item);
        (show ? on : off).add(item);
        requestLayout();
        invalidate();
        return true;
    }

    private String lastRefusal;

    private void move(float x, float y) {
        boolean shown = on.contains(dragged), over = overShown(x, y);
        if (shown != over) {
            String why = whyNot(dragged, over);
            if (why == null) {
                (shown ? on : off).remove(dragged);
                (over ? on : off).add(dragged);
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                requestLayout();
            } else if (!why.equals(lastRefusal)) {
                refused.run(why);
            }
            lastRefusal = why;
            if (why != null) return;
        } else {
            lastRefusal = null;
        }
        ArrayList<Item> list = over ? on : off;
        place();
        int best = list.indexOf(dragged);
        float cx = dragged.x + itemWidth(dragged) / 2, cy = dragged.y + dp(section.list ? ROW_H : CELL_H) / 2f, min = Float.MAX_VALUE;
        for (int i = 0; i < list.size(); i++) {
            Item item = list.get(i);
            float dx = section.list ? 0 : item.toX + itemWidth(item) / 2 - cx, dy = item.toY + dp(section.list ? ROW_H : CELL_H) / 2f - cy;
            float d = dx * dx + dy * dy;
            if (d < min) {
                min = d;
                best = i;
            }
        }
        if (best != list.indexOf(dragged)) {
            list.remove(dragged);
            list.add(best, dragged);
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
    }

    // ===================== рисование =====================

    private int color(int key) {
        return Theme.getColor(key, provider);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        place();
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(40, now - lastFrame) / 1000f;
        boolean moving = false;
        wiggle += ((now < wiggleUntil ? 1 : 0) - wiggle) * Math.min(1, dt * 8);
        if (wiggle < .01f) wiggle = 0;

        fill.setColor(color(Theme.key_windowBackgroundGray));
        if (section.list) rect.set(dp(SIDE), 0, dp(SIDE) + listWidth(), dp(shownHeight()));
        else rect.set(dp(SIDE), 0, getWidth() - dp(SIDE), dp(shownHeight()));
        canvas.drawRoundRect(rect, dp(18), dp(18), fill);
        caption.setColor(color(Theme.key_windowBackgroundWhiteGrayText2));
        float captionX = section.list ? listWidth() + dp(SIDE * 2 + 8) : dp(SIDE + 8);
        canvas.drawText(off.isEmpty() ? "Всё показано" : "Убрано", captionX, dp(section.list ? 20 : shownHeight() + 21), caption);
        if (on.isEmpty()) canvas.drawText("Пусто", rect.centerX() - caption.measureText("Пусто") / 2, rect.centerY() + dp(5), caption);

        for (int part = 0; part < 2; part++) {
            for (Item item : part == 0 ? on : off) {
                if (item != dragged) {
                    float k = Math.min(1, dt * 14);
                    item.x += (item.toX - item.x) * k;
                    item.y += (item.toY - item.y) * k;
                    if (Math.abs(item.x - item.toX) + Math.abs(item.y - item.toY) < 1) {
                        item.x = item.toX;
                        item.y = item.toY;
                    } else moving = true;
                }
                float lift = item == dragged ? 1 : item == pressed ? .25f : 0;
                item.lift += (lift - item.lift) * Math.min(1, dt * 14);
                if (Math.abs(item.lift - lift) > .01f) moving = true;
                else item.lift = lift;
                if (item != dragged) draw(canvas, item, part == 0, now);
            }
        }
        if (dragged != null) draw(canvas, dragged, on.contains(dragged), now);
        lastFrame = moving || wiggle > 0 || now < wiggleUntil ? now : 0;
        if (lastFrame != 0) postInvalidateOnAnimation();
        else if (wiggleUntil != 0 && wiggleUntil != Long.MAX_VALUE) wiggleUntil = 0;
    }

    private void draw(Canvas canvas, Item item, boolean shown, long now) {
        float w = itemWidth(item), h = dp(section.list ? ROW_H : CELL_H);
        canvas.save();
        float scale = 1 + item.lift * .1f;
        canvas.scale(scale, scale, item.x + w / 2, item.y + h / 2);
        if (wiggle > 0 && item != dragged) {
            canvas.rotate((float) Math.sin(now / 85.0 + item.phase) * (section.list ? .5f : 1.8f) * wiggle, item.x + w / 2, item.y + h / 2);
        }
        if (item.lift > .02f) {
            fill.setColor(Theme.multAlpha(color(Theme.key_windowBackgroundWhite), Math.min(1, item.lift)));
            fill.setShadowLayer(dp(10) * item.lift, 0, dp(3) * item.lift, Theme.multAlpha(0xff000000, .22f * item.lift));
            rect.set(item.x, item.y, item.x + w, item.y + h);
            canvas.drawRoundRect(rect, dp(14), dp(14), fill);
            fill.clearShadowLayer();
        }
        int ink = color(shown ? Theme.key_windowBackgroundWhiteBlackText : Theme.key_windowBackgroundWhiteGrayText2);
        item.icon.setColorFilter(new PorterDuffColorFilter(shown ? color(Theme.key_windowBackgroundWhiteBlueIcon) : ink, PorterDuff.Mode.SRC_IN));
        text.setColor(ink);
        text.setTextSize(dp(section.list ? 15 : 11));
        int size = dp(24);
        if (section.list) {
            int left = Math.round(item.x + dp(12)), top = Math.round(item.y + h / 2 - size / 2f);
            item.icon.setBounds(left, top, left + size, top + size);
            item.icon.draw(canvas);
            canvas.drawText(cut(item.kind.name, w - dp(56)), item.x + dp(48), item.y + h / 2 + dp(5), text);
        } else {
            int left = Math.round(item.x + w / 2 - size / 2f), top = Math.round(item.y + dp(9));
            item.icon.setBounds(left, top, left + size, top + size);
            item.icon.draw(canvas);
            int space = item.kind.name.indexOf(' ');
            boolean two = space > 0 && text.measureText(item.kind.name) > w - dp(4);
            line(canvas, two ? item.kind.name.substring(0, space) : item.kind.name, item, w, dp(49));
            if (two) line(canvas, item.kind.name.substring(space + 1), item, w, dp(62));
        }
        canvas.restore();
    }

    private void line(Canvas canvas, String s, Item item, float w, int y) {
        String label = cut(s, w - dp(4));
        canvas.drawText(label, item.x + (w - text.measureText(label)) / 2, item.y + y, text);
    }

    private String cut(String s, float width) {
        return TextUtils.ellipsize(s, text, width, TextUtils.TruncateAt.END).toString();
    }

    @Override
    public CharSequence getContentDescription() {
        StringBuilder s = new StringBuilder(section.title).append(". Показано: ");
        for (Item i : on) s.append(i.kind.name).append(", ");
        s.append("убрано: ");
        for (Item i : off) s.append(i.kind.name).append(", ");
        return s;
    }
}

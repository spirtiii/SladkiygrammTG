package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.ChatActivity;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.TreeMap;

/**
 * SladkiyGram 7.0: «Машина времени» — полоска месяцев справа в чате. Ведёшь пальцем, и переписка перелистывается,
 * а рядом видно фото месяца и день, когда писали больше всего. Длина чёрточки — сколько сообщений этого месяца
 * загружено на телефон. Фото берутся из базы телефона, а чего в ней нет — из календаря фото самого Telegram.
 */
public class SladkiyTimeline extends View {

    private static class Month {
        int year, month, from, to; // to — начало следующего месяца
        int count, bestDay, bestCount;
        ArrayList<MessageObject> photos;
        boolean loading;
        final ArrayList<MessageObject> remote = new ArrayList<>();
    }

    private static final int RAIL = 64, CARD = 236, PHOTO = 66, PHOTOS = 3;

    private final ChatActivity chat;
    private final int account;
    private final long dialogId, topicId;
    private final ArrayList<Month> months = new ArrayList<>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint title = new TextPaint(Paint.ANTI_ALIAS_FLAG), text = new TextPaint(Paint.ANTI_ALIAS_FLAG), small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rail = new RectF(), card = new RectF(), day = new RectF(), rect = new RectF();
    private final ImageReceiver[] images = new ImageReceiver[PHOTOS];
    private final RecyclerView.OnScrollListener scroll = new RecyclerView.OnScrollListener() {
        @Override
        public void onScrolled(RecyclerView view, int dx, int dy) {
            if (!dragging) follow();
        }
    };
    private int max, best = -1, selected = -1, jumped = -1;
    private boolean dragging, closing, ready, intro = true, downOnCard;
    private float shown, cardShown, handle = -1;
    private long lastFrame;
    private Month pictured;

    public static boolean isOpen(ChatActivity chat) {
        return find(chat) != null;
    }

    private static SladkiyTimeline find(ChatActivity chat) {
        if (!(chat.getFragmentView() instanceof ViewGroup)) return null;
        ViewGroup parent = (ViewGroup) chat.getFragmentView();
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View v = parent.getChildAt(i);
            if (v instanceof SladkiyTimeline && !((SladkiyTimeline) v).closing) return (SladkiyTimeline) v;
        }
        return null;
    }

    public static void toggle(ChatActivity chat) {
        if (close(chat) || !(chat.getFragmentView() instanceof ViewGroup) || chat.getChatListView() == null) return;
        if (DialogObject.isEncryptedDialog(chat.getDialogId())) return;
        AndroidUtilities.hideKeyboard(chat.getFragmentView());
        ((ViewGroup) chat.getFragmentView()).addView(new SladkiyTimeline(chat), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
    }

    public static boolean close(ChatActivity chat) {
        SladkiyTimeline open = find(chat);
        if (open == null) return false;
        open.closing = true;
        open.invalidate();
        return true;
    }

    private SladkiyTimeline(ChatActivity chat) {
        super(chat.getParentActivity());
        this.chat = chat;
        account = chat.getCurrentAccount();
        dialogId = chat.getDialogId();
        topicId = chat.isTopic ? chat.getTopicId() : 0;
        title.setTypeface(AndroidUtilities.bold());
        title.setTextSize(dp(17));
        text.setTextSize(dp(13));
        small.setTextSize(dp(10));
        for (int i = 0; i < PHOTOS; i++) {
            images[i] = new ImageReceiver(this);
            images[i].setRoundRadius(dp(10));
        }
        setContentDescription("Машина времени: полоска месяцев справа");
        load();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        for (ImageReceiver i : images) i.onAttachedToWindow();
        chat.getChatListView().addOnScrollListener(scroll);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(jump);
        for (ImageReceiver i : images) i.onDetachedFromWindow();
        chat.getChatListView().removeOnScrollListener(scroll);
    }

    // ===================== данные =====================

    private void load() {
        final int offset = Calendar.getInstance().getTimeZone().getOffset(System.currentTimeMillis()) / 1000;
        MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            TreeMap<Integer, Integer> days = new TreeMap<>(); // день (начало, секунды) → сколько сообщений
            SQLiteCursor cursor = null;
            try {
                cursor = storage.getDatabase().queryFinalized("SELECT (date + " + offset + ") / 86400, COUNT(*) FROM "
                        + (topicId != 0 ? "messages_topics WHERE topic_id = " + topicId + " AND uid = " : "messages_v2 WHERE uid = ") + dialogId
                        + " AND mid > 0 AND date > 0 GROUP BY 1");
                while (cursor.next()) days.put(cursor.intValue(0) * 86400 - offset, cursor.intValue(1));
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
            AndroidUtilities.runOnUIThread(() -> build(days));
        });
    }

    private void build(TreeMap<Integer, Integer> days) {
        int first = days.isEmpty() ? (int) (System.currentTimeMillis() / 1000) : days.firstKey();
        addMonths(first);
        for (java.util.Map.Entry<Integer, Integer> d : days.entrySet()) {
            Month m = at(d.getKey() + 43200);
            if (m == null) continue;
            m.count += d.getValue();
            if (d.getValue() > m.bestCount) {
                m.bestCount = d.getValue();
                m.bestDay = d.getKey();
            }
        }
        recount();
        ready = true;
        follow();
        invalidate();
        loadRemote();
        loadFirst();
    }

    private void recount() {
        max = 0;
        best = -1;
        for (int i = 0; i < months.size(); i++) {
            if (months.get(i).count <= max) continue;
            max = months.get(i).count;
            best = i;
        }
    }

    /** Все месяцы с этого дня до сегодняшнего. Уже посчитанные остаются. */
    private void addMonths(int from) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(from * 1000L);
        if (c.get(Calendar.YEAR) < 2013) c.set(2013, Calendar.AUGUST, 1); // раньше Telegram не было
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        long end = months.isEmpty() ? System.currentTimeMillis() / 1000 + 1 : months.get(0).from;
        int at = 0;
        while (c.getTimeInMillis() / 1000 < end) {
            Month m = new Month();
            m.year = c.get(Calendar.YEAR);
            m.month = c.get(Calendar.MONTH);
            m.from = (int) (c.getTimeInMillis() / 1000);
            c.add(Calendar.MONTH, 1);
            m.to = (int) (c.getTimeInMillis() / 1000);
            months.add(at++, m);
        }
        if (at > 0 && selected >= 0) selected += at;
        if (at > 0 && jumped >= 0) jumped += at;
        recount();
    }

    private int indexAt(int date) {
        for (int i = months.size() - 1; i >= 0; i--) if (date >= months.get(i).from) return i;
        return -1;
    }

    private Month at(int date) {
        int i = indexAt(date);
        return i < 0 ? null : months.get(i);
    }

    /** Дата самого первого сообщения: от неё начинается полоска. */
    private void loadFirst() {
        if (topicId != 0) return;
        TLRPC.TL_messages_getHistory req = new TLRPC.TL_messages_getHistory();
        req.peer = MessagesController.getInstance(account).getInputPeer(dialogId);
        req.offset_id = 1;
        req.add_offset = -1;
        req.limit = 1;
        ConnectionsManager.getInstance(account).sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (!(res instanceof TLRPC.messages_Messages)) return;
            for (TLRPC.Message m : ((TLRPC.messages_Messages) res).messages) {
                if (m != null && m.date > 0) {
                    addMonths(m.date);
                    invalidate();
                    return;
                }
            }
        }));
    }

    private void loadRemote() {
        if (topicId != 0) return;
        TLRPC.TL_messages_getSearchResultsCalendar req = new TLRPC.TL_messages_getSearchResultsCalendar();
        req.filter = new TLRPC.TL_inputMessagesFilterPhotoVideo();
        req.peer = MessagesController.getInstance(account).getInputPeer(dialogId);
        ConnectionsManager.getInstance(account).sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (!(res instanceof TLRPC.TL_messages_searchResultsCalendar)) return;
            TLRPC.TL_messages_searchResultsCalendar r = (TLRPC.TL_messages_searchResultsCalendar) res;
            if (r.min_date > 0) addMonths(r.min_date);
            for (TLRPC.Message m : r.messages) {
                Month month = at(m.date);
                if (month != null && good(m)) month.remote.add(new MessageObject(account, m, false, false));
            }
            pictured = null;
            invalidate();
        }));
    }

    /** Исчезающие и скрытые спойлером фото на карточку не попадают. */
    private static boolean good(TLRPC.Message m) {
        return m != null && m.media != null && m.media.ttl_seconds == 0 && m.ttl == 0 && !m.media.spoiler;
    }

    private void loadPhotos(Month m) {
        if (m.photos != null || m.loading) return;
        m.loading = true;
        MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            ArrayList<MessageObject> all = new ArrayList<>();
            SQLiteCursor cursor = null;
            try {
                cursor = storage.getDatabase().queryFinalized("SELECT data, mid FROM " + (topicId != 0 ? "media_topics WHERE topic_id = " + topicId + " AND uid = " : "media_v4 WHERE uid = ")
                        + dialogId + " AND type = " + MediaDataController.MEDIA_PHOTOVIDEO + " AND date >= " + m.from + " AND date < " + m.to + " AND mid > 0 ORDER BY date LIMIT 90");
                while (cursor.next()) {
                    NativeByteBuffer data = cursor.byteBufferValue(0);
                    if (data == null) continue;
                    TLRPC.Message message = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                    data.reuse();
                    if (!good(message)) continue;
                    message.id = cursor.intValue(1);
                    message.dialog_id = dialogId;
                    all.add(new MessageObject(account, message, false, false));
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
            AndroidUtilities.runOnUIThread(() -> {
                m.photos = all;
                if (pictured == m) pictured = null;
                invalidate();
            });
        });
    }

    /** Три фото из разных частей месяца. */
    private ArrayList<MessageObject> photos(Month m) {
        ArrayList<MessageObject> from = m.photos != null && !m.photos.isEmpty() ? m.photos : m.remote;
        if (from.size() <= PHOTOS) return from;
        ArrayList<MessageObject> out = new ArrayList<>();
        for (int i = 0; i < PHOTOS; i++) out.add(from.get(i * (from.size() - 1) / (PHOTOS - 1)));
        return out;
    }

    private void picture(Month m) {
        if (pictured == m) return;
        pictured = m;
        ArrayList<MessageObject> list = photos(m);
        for (int i = 0; i < PHOTOS; i++) {
            MessageObject o = i < list.size() ? list.get(i) : null;
            TLRPC.PhotoSize size = o == null || o.photoThumbs == null ? null : FileLoader.getClosestPhotoSizeWithSize(o.photoThumbs, 320);
            if (size == null) {
                images[i].setImageBitmap((android.graphics.drawable.Drawable) null);
                continue;
            }
            images[i].setImage(ImageLocation.getForObject(size, o.photoThumbsObject), PHOTO + "_" + PHOTO,
                    ImageLocation.getForObject(FileLoader.getClosestPhotoSizeWithSize(o.photoThumbs, 40), o.photoThumbsObject), PHOTO + "_" + PHOTO + "_b", 0, null, o, 0);
        }
    }

    // ===================== место в чате =====================

    /** Месяц, который сейчас виден в чате. */
    private void follow() {
        if (!ready) return;
        RecyclerView list = chat.getChatListView();
        for (int i = list.getChildCount() - 1; i >= 0; i--) {
            View v = list.getChildAt(i);
            if (!(v instanceof ChatMessageCell) || v.getBottom() < chat.chatListViewPaddingTop) continue;
            MessageObject m = ((ChatMessageCell) v).getMessageObject();
            if (m == null || m.messageOwner == null || m.messageOwner.date <= 0) continue;
            int now = indexAt(m.messageOwner.date);
            if (now >= 0 && now != selected) {
                selected = now;
                invalidate();
            }
            return;
        }
    }

    private final Runnable jump = this::jump;

    private void jump() {
        if (selected < 0 || selected >= months.size() || jumped == selected) return;
        jumped = selected;
        chat.jumpToDate(months.get(selected).from);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (closing || !ready || months.isEmpty()) return false;
                downOnCard = cardShown > .5f && card.contains(x, y);
                if (downOnCard) return true;
                if (x < rail.left - dp(8) || y < rail.top - dp(12) || y > rail.bottom + dp(12)) {
                    // мимо полоски: чат под ней листается как обычно
                    hideCard();
                    return false;
                }
                dragging = true;
                intro = false;
                jumped = -1;
                getParent().requestDisallowInterceptTouchEvent(true);
                select(y);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) select(y);
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    removeCallbacks(jump);
                    jump();
                } else if (downOnCard && card.contains(x, y)) {
                    tapCard(x, y);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                removeCallbacks(jump);
                invalidate();
                return true;
        }
        return true;
    }

    private boolean cardWanted = true;

    private void hideCard() {
        cardWanted = false;
        invalidate();
    }

    private void select(float y) {
        cardWanted = true;
        int i = Math.max(0, Math.min(months.size() - 1, (int) ((y - rail.top) / (rail.height() / months.size()))));
        if (i != selected || jumped == -1) {
            if (i != selected) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            selected = i;
            removeCallbacks(jump);
            // палец задержался на месяце — перелистываем, пока ведёт дальше — не дёргаем чат
            postDelayed(jump, 260);
        }
        invalidate();
    }

    private void tapCard(float x, float y) {
        if (intro) {
            if (best >= 0) {
                intro = false;
                selected = best;
                jumped = -1;
                jump();
            } else hideCard();
            return;
        }
        if (selected < 0 || selected >= months.size()) return;
        Month m = months.get(selected);
        playSoundEffect(android.view.SoundEffectConstants.CLICK);
        ArrayList<MessageObject> list = photos(m);
        for (int i = 0; i < Math.min(PHOTOS, list.size()); i++) {
            if (images[i].isInsideImage(x, y)) {
                chat.scrollToMessageId(list.get(i).getId(), 0, true, 0, true, 0);
                hideCard();
                return;
            }
        }
        if (m.bestCount > 0 && day.contains(x, y)) {
            chat.jumpToDate(m.bestDay);
        } else {
            jumped = -1;
            jump();
        }
        hideCard();
    }

    // ===================== рисование =====================

    private int color(int key) {
        return Theme.getColor(key, chat.getResourceProvider());
    }

    private static String monthName(Month m, boolean in) {
        return (in ? IN : NAMES)[m.month] + " " + m.year;
    }

    private static final String[] NAMES = {"Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"};
    private static final String[] DAY = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"};
    private static final String[] IN = {"январе", "феврале", "марте", "апреле", "мае", "июне", "июле", "августе", "сентябре", "октябре", "ноябре", "декабре"};

    private static String messages(int n) {
        return org.telegram.messenger.SladkiyYear.number(n) + " " + org.telegram.messenger.SladkiyYear.plural(n, "сообщение", "сообщения", "сообщений");
    }

    private static String dayName(int date) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(date * 1000L);
        return c.get(Calendar.DAY_OF_MONTH) + " " + DAY[c.get(Calendar.MONTH)];
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? .016f : Math.min(40, now - lastFrame) / 1000f, k = Math.min(1, dt * 12);
        lastFrame = now;
        shown += ((ready && !closing ? 1 : 0) - shown) * k;
        if (closing && shown < .02f) {
            post(() -> {
                if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
            });
            return;
        }
        if (!ready || months.isEmpty()) return;
        boolean open = !closing && cardWanted && (intro || selected >= 0);
        cardShown += ((open ? 1 : 0) - cardShown) * k;

        float top = Math.max(chat.chatListViewPaddingTop, dp(80)) + dp(14);
        float bottom = getHeight() - Math.max(chat.getChatListView().getPaddingBottom(), dp(60)) - dp(14);
        // короткая переписка — короткая полоска, а не чёрточки через полэкрана
        float height = Math.min(bottom - top, Math.max(dp(120), months.size() * dp(22)));
        float middle = (top + bottom) / 2, slide = (1 - shown) * dp(RAIL + 12);
        rail.set(getWidth() - dp(RAIL + 8) + slide, middle - height / 2, getWidth() - dp(8) + slide, middle + height / 2);

        int back = color(Theme.key_windowBackgroundWhite), ink = color(Theme.key_windowBackgroundWhiteBlackText),
                gray = color(Theme.key_windowBackgroundWhiteGrayText2), accent = color(Theme.key_windowBackgroundWhiteBlueIcon);
        fill.setColor(Theme.multAlpha(back, .94f));
        fill.setShadowLayer(dp(8), 0, dp(2), 0x26000000);
        rect.set(rail.left, rail.top - dp(12), rail.right, rail.bottom + dp(12));
        canvas.drawRoundRect(rect, dp(18), dp(18), fill);
        fill.clearShadowLayer();

        float step = rail.height() / months.size(), thick = Math.max(dp(1.5f), Math.min(dp(6), step * .55f)), lastLabel = -dp(100);
        for (int i = 0; i < months.size(); i++) {
            Month m = months.get(i);
            float y = rail.top + step * (i + .5f);
            float width = m.count == 0 ? dp(3) : dp(5) + dp(17) * (float) Math.sqrt(m.count / (float) max);
            fill.setColor(i == selected ? accent : Theme.multAlpha(m.count == 0 ? gray : accent, m.count == 0 ? .5f : .55f));
            rect.set(rail.right - dp(8) - width, y - thick / 2, rail.right - dp(8), y + thick / 2);
            canvas.drawRoundRect(rect, thick / 2, thick / 2, fill);
            if ((i == 0 || m.month == Calendar.JANUARY) && y - lastLabel > dp(14)) {
                small.setColor(gray);
                canvas.drawText(String.valueOf(m.year), rail.left + dp(8), y + dp(3.5f), small);
                lastLabel = y;
            }
        }

        boolean moving = Math.abs((ready && !closing ? 1 : 0) - shown) > .005f || Math.abs((open ? 1 : 0) - cardShown) > .005f;
        if (selected >= 0 && selected < months.size()) {
            float to = rail.top + step * (selected + .5f);
            if (handle < 0) handle = to;
            handle += (to - handle) * Math.min(1, dt * 20);
            if (Math.abs(to - handle) > .5f) moving = true;
            else handle = to;
            fill.setColor(accent);
            rect.set(rail.right - dp(3), handle - dp(12), rail.right + dp(3), handle + dp(12));
            canvas.drawRoundRect(rect, dp(3), dp(3), fill);
        }
        if (cardShown > .01f) drawCard(canvas, back, ink, gray, accent);
        if (moving) postInvalidateOnAnimation();
        else lastFrame = 0;
    }

    private void drawCard(Canvas canvas, int back, int ink, int gray, int accent) {
        float w = Math.min(dp(CARD), rail.left - dp(24)), pad = dp(14);
        Month m = intro || selected < 0 || selected >= months.size() ? null : months.get(selected);
        String head, line, last = null;
        int pictures = 0;
        if (m == null) {
            head = "Машина времени";
            line = best < 0 ? "Веди пальцем по полоске" : "Больше всего в " + monthName(months.get(best), true);
            last = best < 0 ? null : "Веди пальцем по полоске";
        } else {
            loadPhotos(m);
            picture(m);
            pictures = Math.min(PHOTOS, photos(m).size());
            head = monthName(m, false);
            line = m.count == 0 ? "На телефоне пусто, загружаю" : messages(m.count) + " на телефоне";
            if (m.bestCount > 0) last = "Главный день: " + dayName(m.bestDay) + ", " + m.bestCount;
        }
        float h = dp(58) + (pictures > 0 ? dp(PHOTO + 10) : 0) + (last != null ? dp(26) : 0);
        float y = m == null ? rail.centerY() - h / 2 : handle - h / 2;
        y = Math.max(rail.top - dp(12), Math.min(rail.bottom + dp(12) - h, y));
        if (h > rail.height() + dp(24)) y = rail.centerY() - h / 2;
        card.set(rail.left - dp(10) - w, y, rail.left - dp(10), y + h);

        canvas.save();
        if (cardShown < .999f) canvas.saveLayerAlpha(card.left - dp(16), card.top - dp(16), card.right + dp(16), card.bottom + dp(16), (int) (255 * cardShown));
        float scale = .94f + .06f * cardShown;
        canvas.scale(scale, scale, card.right, card.centerY());
        fill.setColor(back);
        fill.setShadowLayer(dp(10), 0, dp(3), 0x30000000);
        canvas.drawRoundRect(card, dp(18), dp(18), fill);
        fill.clearShadowLayer();
        title.setColor(ink);
        text.setColor(gray);
        canvas.drawText(cut(head, title, w - pad * 2), card.left + pad, card.top + dp(26), title);
        canvas.drawText(cut(line, text, w - pad * 2), card.left + pad, card.top + dp(45), text);
        float at = card.top + dp(56);
        if (pictures > 0) {
            float size = Math.min(dp(PHOTO), (w - pad * 2 - dp(6) * (PHOTOS - 1)) / PHOTOS);
            for (int i = 0; i < pictures; i++) {
                float left = card.left + pad + i * (size + dp(6));
                fill.setColor(Theme.multAlpha(gray, .15f));
                rect.set(left, at, left + size, at + size);
                canvas.drawRoundRect(rect, dp(10), dp(10), fill);
                images[i].setImageCoords(left, at, size, size);
                images[i].draw(canvas);
            }
            at += dp(PHOTO + 10);
        }
        day.setEmpty();
        if (last != null) {
            text.setColor(m == null ? gray : accent);
            canvas.drawText(cut(last, text, w - pad * 2), card.left + pad, at + dp(12), text);
            if (m != null) day.set(card.left, at - dp(6), card.right, card.bottom);
        }
        canvas.restoreToCount(canvas.getSaveCount() - (cardShown < .999f ? 1 : 0));
        canvas.restore();
    }

    private static String cut(String s, TextPaint paint, float width) {
        return TextUtils.ellipsize(s, paint, width, TextUtils.TruncateAt.END).toString();
    }
}

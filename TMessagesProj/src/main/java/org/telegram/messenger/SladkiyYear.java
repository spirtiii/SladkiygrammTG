package org.telegram.messenger;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/**
 * SladkiyGram: итоги года. Считаем свои сообщения в базе на этом телефоне, никуда ничего не отправляем.
 * Скрытые чаты, чаты под PIN, секретные чаты и «Избранное» не входят: карточкой делятся.
 */
public class SladkiyYear {

    public static class Result {
        public final int year;
        public int total, words, voices, voiceSeconds, streak;
        public final int[] months = new int[12];
        /** Кому писали чаще всего: обычный человек, не бот. */
        public String person;
        public int personCount;
        public String emoji;
        public int emojiCount;
        /** Самый болтливый день, 0 — нет. */
        public long day;
        public int dayCount;

        public Result(int year) {
            this.year = year;
        }
    }

    /** Пока идёт январь, показываем прошедший год. */
    public static int year() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.MONTH) == Calendar.JANUARY ? c.get(Calendar.YEAR) - 1 : c.get(Calendar.YEAR);
    }

    public interface Callback {
        void onProgress(float done);

        void onDone(Result result);
    }

    private static final int CHATS_AT_ONCE = 6;

    private final int account, from, to;
    private final Result result = new Result(year());
    private final Callback callback;
    private final Calendar calendar = Calendar.getInstance();
    private final int[] days = new int[367];
    private final HashMap<Long, Integer> people = new HashMap<>();
    private final HashMap<String, Integer> emojis = new HashMap<>();
    private volatile boolean cancelled;

    private SladkiyYear(int account, Callback callback) {
        this.account = account;
        this.callback = callback;
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(result.year, Calendar.JANUARY, 1);
        from = (int) (c.getTimeInMillis() / 1000);
        c.set(result.year + 1, Calendar.JANUARY, 1);
        to = (int) (c.getTimeInMillis() / 1000);
    }

    /** Ответы приходят в главном потоке. */
    public static SladkiyYear count(int account, Callback callback) {
        SladkiyYear task = new SladkiyYear(account, callback);
        MessagesStorage.getInstance(account).getStorageQueue().postRunnable(task::findChats);
        return task;
    }

    public void cancel() {
        cancelled = true;
    }

    private void findChats() {
        ArrayList<Long> chats = new ArrayList<>();
        long self = UserConfig.getInstance(account).getClientUserId();
        SQLiteCursor cursor = null;
        try {
            cursor = MessagesStorage.getInstance(account).getDatabase().queryFinalized("SELECT DISTINCT uid FROM messages_v2");
            while (cursor.next()) {
                long uid = cursor.longValue(0);
                if (uid == 0 || uid == self || DialogObject.isEncryptedDialog(uid)) continue;
                if (SladkiyExtras.isHidden(account, uid) || SladkiyFeatures.isChatLocked(account, uid)) continue;
                chats.add(uid);
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) cursor.dispose();
        }
        step(chats, 0);
    }

    /** По нескольку чатов за раз: между порциями база свободна, и приложение не подвисает. */
    private void step(ArrayList<Long> chats, int start) {
        if (cancelled) return;
        int end = Math.min(chats.size(), start + CHATS_AT_ONCE);
        for (int i = start; i < end; i++) read(chats.get(i));
        if (end < chats.size()) {
            AndroidUtilities.runOnUIThread(() -> {
                if (!cancelled) callback.onProgress(end / (float) chats.size());
            });
            MessagesStorage.getInstance(account).getStorageQueue().postRunnable(() -> step(chats, end));
            return;
        }
        finish();
        AndroidUtilities.runOnUIThread(() -> {
            if (!cancelled) callback.onDone(result);
        });
    }

    private void read(long uid) {
        SQLiteCursor cursor = null;
        try {
            cursor = MessagesStorage.getInstance(account).getDatabase().queryFinalized("SELECT date, data FROM messages_v2 WHERE uid = " + uid
                    + " AND date >= " + from + " AND date < " + to + " AND out = 1 AND mid > 0");
            while (cursor.next()) {
                int date = cursor.intValue(0);
                NativeByteBuffer data = cursor.byteBufferValue(1);
                if (data == null) continue;
                TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                data.reuse();
                if (m == null || m instanceof TLRPC.TL_messageService || m instanceof TLRPC.TL_messageEmpty) continue;
                add(uid, date, m);
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) cursor.dispose();
        }
    }

    private void add(long uid, int date, TLRPC.Message m) {
        result.total++;
        calendar.setTimeInMillis(date * 1000L);
        result.months[calendar.get(Calendar.MONTH)]++;
        days[calendar.get(Calendar.DAY_OF_YEAR)]++;
        if (uid > 0) plus(people, uid);
        if (MessageObject.isVoiceMessage(m)) {
            result.voices++;
            TLRPC.Document document = MessageObject.getDocument(m);
            for (int i = 0; document != null && i < document.attributes.size(); i++) {
                if (document.attributes.get(i) instanceof TLRPC.TL_documentAttributeAudio) {
                    result.voiceSeconds += (int) document.attributes.get(i).duration;
                    break;
                }
            }
        }
        // пересланное писал не ты
        if (m.fwd_from != null || m.message == null || m.message.isEmpty()) return;
        String text = m.message.trim();
        if (!text.isEmpty()) result.words += text.split("\\s+").length;
        for (Emoji.EmojiSpanRange e : Emoji.parseEmojis(text)) plus(emojis, Emoji.fixEmoji(e.code.toString()));
    }

    private static <T> void plus(HashMap<T, Integer> counts, T key) {
        Integer n = counts.get(key);
        counts.put(key, n == null ? 1 : n + 1);
    }

    private void finish() {
        for (Map.Entry<String, Integer> e : emojis.entrySet()) {
            if (e.getValue() > result.emojiCount) {
                result.emoji = e.getKey();
                result.emojiCount = e.getValue();
            }
        }
        int best = 0, run = 0;
        for (int i = 1; i < days.length; i++) {
            if (days[i] > days[best]) best = i;
            run = days[i] > 0 ? run + 1 : 0;
            result.streak = Math.max(result.streak, run);
        }
        if (best > 0) {
            Calendar c = Calendar.getInstance();
            c.clear();
            c.set(Calendar.YEAR, result.year);
            c.set(Calendar.DAY_OF_YEAR, best);
            result.day = c.getTimeInMillis();
            result.dayCount = days[best];
        }
        findPerson();
    }

    private void findPerson() {
        ArrayList<Map.Entry<Long, Integer>> list = new ArrayList<>(people.entrySet());
        java.util.Collections.sort(list, (a, b) -> Integer.compare(b.getValue(), a.getValue()));
        try {
            // боты и удалённые аккаунты не считаются, поэтому смотрим несколько первых
            for (int i = 0; i < Math.min(30, list.size()); i++) {
                ArrayList<Long> id = new ArrayList<>();
                id.add(list.get(i).getKey());
                ArrayList<TLRPC.User> user = new ArrayList<>();
                MessagesStorage.getInstance(account).getUsersInternal(id, user);
                if (user.isEmpty() || user.get(0) == null) continue;
                TLRPC.User u = user.get(0);
                if (u.bot || u.support || UserObject.isDeleted(u) || UserObject.isReplyUser(u)) continue;
                String name = ContactsController.formatName(u.first_name, u.last_name);
                if (name == null || name.trim().isEmpty()) continue;
                result.person = name.trim();
                result.personCount = list.get(i).getValue();
                return;
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    // ---------- слова ----------

    /** 12480 → «12 480». */
    public static String number(int n) {
        StringBuilder s = new StringBuilder(String.valueOf(n));
        for (int i = s.length() - 3; i > 0; i -= 3) s.insert(i, '\u00A0');
        return s.toString();
    }

    public static String plural(int n, String one, String few, String many) {
        int tens = n % 100, ones = n % 10;
        return tens >= 11 && tens <= 14 ? many : ones == 1 ? one : ones >= 2 && ones <= 4 ? few : many;
    }

    public static String messages(int n) {
        return number(n) + " " + plural(n, "сообщение", "сообщения", "сообщений");
    }
}

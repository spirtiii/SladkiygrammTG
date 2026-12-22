package org.telegram.messenger;

import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * SladkiyGram 7.0, «Найди мне»: ищет по смыслу в том, что уже загружено на телефон. Ничего не отправляет в сеть.
 * Скрытые, секретные чаты, чаты под PIN и исчезающие сообщения не смотрит.
 */
public class SladkiyFind {

    public static class Row {
        public final TLRPC.Message message;
        final int hits;
        final float score;
        public final String word;
        private final int account;
        private MessageObject object;

        Row(int account, TLRPC.Message message, int hits, float score, String word) {
            this.account = account;
            this.message = message;
            this.hits = hits;
            this.score = score;
            this.word = word;
        }

        public MessageObject object() {
            if (object == null) {
                object = new MessageObject(account, message, false, false);
                if (word != null) object.setQuery(word);
            }
            return object;
        }

        public boolean picture() {
            return message.media instanceof TLRPC.TL_messageMediaPhoto || MessageObject.isVideoMessage(message);
        }
    }

    public interface Callback {
        void onFound(ArrayList<Row> rows, float progress, boolean done);
    }

    private static final int CHUNK = 1200, LIMIT = 400, NEAR = 120;

    private final int account;
    private final long only;
    private final Callback callback;
    private final SladkiyFindQuery query;
    private final MessagesStorage storage;
    private final ArrayList<Row> rows = new ArrayList<>();
    private final ArrayList<Long> chats = new ArrayList<>();
    private final HashSet<Long> from = new HashSet<>(), with = new HashSet<>();
    private final HashMap<String, HashSet<Long>> named = new HashMap<>();
    private final long self;
    private HashMap<Long, HashMap<Integer, String>> labels = new HashMap<>();
    private volatile boolean cancelled;
    private int chat, lastDate, lastMid;
    private long lastReport;

    private SladkiyFind(int account, long only, String text, Callback callback) {
        this.account = account;
        this.only = only;
        this.callback = callback;
        query = SladkiyFindQuery.parse(text, System.currentTimeMillis());
        storage = MessagesStorage.getInstance(account);
        self = UserConfig.getInstance(account).getClientUserId();
    }

    /** Ответы приходят в главном потоке: сначала частями, потом с done. only — номер чата или 0. */
    public static SladkiyFind start(int account, long only, String text, Callback callback) {
        SladkiyFind f = new SladkiyFind(account, only, text, callback);
        f.storage.getStorageQueue().postRunnable(f::prepare);
        return f;
    }

    public void cancel() {
        cancelled = true;
    }

    public SladkiyFindQuery query() {
        return query;
    }

    public static boolean closed(int account, long did) {
        return did == 0 || did == 777000 || DialogObject.isEncryptedDialog(did) || SladkiyExtras.isHidden(account, did) || SladkiyFeatures.isChatLocked(account, did);
    }

    static boolean vanishing(TLRPC.Message m) {
        return m.ttl != 0 || m.media != null && m.media.ttl_seconds != 0;
    }

    private void prepare() {
        if (cancelled) return;
        SQLiteDatabase db = storage.getDatabase();
        findNames(db);
        // имя, которого нет среди людей, — это просто слово: «пароль от вайфая»
        for (String n : new ArrayList<>(query.from)) if (named(n).isEmpty()) query.nameIsTopic(n);
        for (String n : new ArrayList<>(query.with)) if (named(n).isEmpty()) query.nameIsTopic(n);
        for (String n : query.from) from.addAll(named(n));
        for (String n : query.with) with.addAll(named(n));
        SQLiteCursor cursor = null;
        try {
            cursor = db.queryFinalized("SELECT uid, MAX(date) FROM messages_v2 WHERE " + (only != 0 ? "uid = " + only : "uid != 0") + " GROUP BY uid ORDER BY 2 DESC");
            while (cursor.next()) {
                long uid = cursor.longValue(0);
                if (only == 0 && closed(account, uid) || !with.isEmpty() && !with.contains(uid)) continue;
                chats.add(uid);
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) cursor.dispose();
        }
        boolean pictures = false;
        for (SladkiyFindQuery.Topic t : query.topics) pictures |= !t.labels.isEmpty();
        if (pictures && (query.type == SladkiyFindQuery.ANY || query.type == SladkiyFindQuery.PHOTO)) labels = SladkiyFindPhotos.labels(account);
        step();
    }

    private HashSet<Long> named(String name) {
        HashSet<Long> ids = named.get(name);
        return ids == null ? new HashSet<>() : ids;
    }

    private void findNames(SQLiteDatabase db) {
        ArrayList<String> names = new ArrayList<>(query.from);
        names.addAll(query.with);
        for (SladkiyFindQuery.Topic t : query.topics) if (t.name) names.add(t.word);
        if (names.isEmpty()) return;
        for (String n : names) named.put(n, new HashSet<>());
        SQLiteCursor cursor = null;
        try {
            cursor = db.queryFinalized("SELECT uid, name FROM users");
            while (cursor.next()) {
                String name = cursor.stringValue(1);
                if (TextUtils.isEmpty(name)) continue;
                for (String n : names) if (SladkiyFindQuery.isName(n, name)) named.get(n).add(cursor.longValue(0));
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) cursor.dispose();
        }
    }

    /** По кусочку чата за раз: между кусочками база свободна, и приложение не подвисает. */
    private void step() {
        if (cancelled) return;
        if (chat >= chats.size()) {
            report(true);
            return;
        }
        long uid = chats.get(chat);
        int read = 0;
        SQLiteCursor cursor = null;
        ArrayList<Doc> docs = new ArrayList<>();
        try {
            cursor = storage.getDatabase().queryFinalized("SELECT mid, date, data FROM messages_v2 WHERE uid = " + uid + " AND mid > 0 AND (date > " + lastDate + " OR date = " + lastDate + " AND mid > " + lastMid + ")"
                    + (query.since > 0 ? " AND date >= " + query.since : "") + (query.until > 0 ? " AND date < " + query.until : "") + " ORDER BY date ASC, mid ASC LIMIT " + CHUNK);
            while (cursor.next()) {
                read++;
                lastMid = cursor.intValue(0);
                lastDate = cursor.intValue(1);
                NativeByteBuffer data = cursor.byteBufferValue(2);
                if (data == null) continue;
                TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                if (m != null) m.readAttachPath(data, self);
                data.reuse();
                if (m == null || m instanceof TLRPC.TL_messageService || m instanceof TLRPC.TL_messageEmpty || vanishing(m)) continue;
                m.id = lastMid;
                m.dialog_id = uid;
                docs.add(new Doc(m));
            }
        } catch (Exception e) {
            FileLog.e(e);
            read = 0;
        } finally {
            if (cursor != null) cursor.dispose();
        }
        judge(uid, docs);
        if (read < CHUNK) {
            chat++;
            lastDate = lastMid = 0;
        }
        if (System.currentTimeMillis() - lastReport > 450) report(false);
        storage.getStorageQueue().postRunnable(this::step);
    }

    private class Doc {
        final TLRPC.Message m;
        final long sender;
        final float[] score = new float[query.topics.size()];
        String word;

        Doc(TLRPC.Message m) {
            this.m = m;
            sender = m.out ? self : MessageObject.getFromChatId(m);
        }
    }

    private void judge(long uid, ArrayList<Doc> docs) {
        HashMap<Integer, String> seen = labels.get(uid);
        for (Doc d : docs) {
            List<String> words = SladkiyFindQuery.words(text(d.m));
            for (int i = 0; i < d.score.length; i++) {
                SladkiyFindQuery.Topic t = query.topics.get(i);
                String[] found = new String[1];
                int hit = SladkiyFindQuery.match(t, words, found);
                d.score[i] = hit == 2 ? 2 : hit == 1 ? 1.2f : 0;
                if (hit > 0 && d.word == null) d.word = found[0];
                if (t.name && (named(t.word).contains(uid) || named(t.word).contains(d.sender))) d.score[i] = Math.max(d.score[i], 1.5f);
                if (seen != null && !t.labels.isEmpty() && d.score[i] < 2) d.score[i] = Math.max(d.score[i], labelled(seen.get(d.m.id), t));
            }
        }
        for (int i = 0; i < docs.size(); i++) {
            Doc d = docs.get(i);
            if (!person(uid, d) || !type(d.m)) continue;
            int hits = 0;
            float sum = 0;
            for (int t = 0; t < d.score.length; t++) {
                float s = d.score[t];
                // «вот наш пёс», а фото следом: соседние сообщения того же человека тоже считаются
                if (s == 0 && query.type != SladkiyFindQuery.ANY) s = around(docs, i, t);
                if (s > 0) hits++;
                sum += s;
            }
            if (d.score.length > 0 && hits == 0) continue;
            rows.add(new Row(account, d.m, hits, sum, d.word));
        }
        if (rows.size() > LIMIT * 3) trim();
    }

    private float around(ArrayList<Doc> docs, int i, int topic) {
        Doc d = docs.get(i);
        for (int step = -1; step <= 1; step += 2) {
            for (int j = i + step, n = 0; j >= 0 && j < docs.size() && n < 4; j += step, n++) {
                Doc o = docs.get(j);
                if (Math.abs(o.m.date - d.m.date) > NEAR) break;
                if (o.sender == d.sender && o.score[topic] > 0) return .7f;
            }
        }
        return 0;
    }

    private static float labelled(String labels, SladkiyFindQuery.Topic t) {
        if (TextUtils.isEmpty(labels)) return 0;
        float best = 0;
        for (String l : labels.split(",")) {
            int at = l.lastIndexOf(':');
            if (at > 0 && t.labels.contains(l.substring(0, at))) best = Math.max(best, 1.6f * Float.parseFloat(l.substring(at + 1)));
        }
        return best;
    }

    private boolean person(long uid, Doc d) {
        if (query.mine) return d.m.out;
        return from.isEmpty() || !d.m.out && (from.contains(d.sender) || uid > 0 && from.contains(uid));
    }

    private static String text(TLRPC.Message m) {
        StringBuilder s = new StringBuilder(m.message == null ? "" : m.message);
        if (!TextUtils.isEmpty(m.voiceTranscription)) s.append('\n').append(m.voiceTranscription);
        TLRPC.MessageMedia media = m.media;
        if (media == null) return s.toString();
        if (media.webpage != null) s.append('\n').append(or(media.webpage.site_name)).append(' ').append(or(media.webpage.title)).append(' ').append(or(media.webpage.description));
        if (!TextUtils.isEmpty(media.title)) s.append('\n').append(media.title).append(' ').append(or(media.address));
        TLRPC.Document document = media.document;
        if (document != null) {
            s.append('\n').append(or(FileLoader.getDocumentFileName(document)));
            for (TLRPC.DocumentAttribute a : document.attributes) {
                if (a instanceof TLRPC.TL_documentAttributeAudio && !a.voice) s.append(' ').append(or(a.performer)).append(' ').append(or(a.title));
            }
        }
        if (media instanceof TLRPC.TL_messageMediaPoll && ((TLRPC.TL_messageMediaPoll) media).poll != null && ((TLRPC.TL_messageMediaPoll) media).poll.question != null) {
            s.append('\n').append(((TLRPC.TL_messageMediaPoll) media).poll.question.text);
        }
        return s.toString();
    }

    private static String or(String s) {
        return s == null ? "" : s;
    }

    private boolean type(TLRPC.Message m) {
        switch (query.type) {
            case SladkiyFindQuery.ANY: return true;
            case SladkiyFindQuery.PHOTO: return m.media instanceof TLRPC.TL_messageMediaPhoto;
            case SladkiyFindQuery.VIDEO: return MessageObject.isVideoMessage(m) || MessageObject.isRoundVideoMessage(m);
            case SladkiyFindQuery.ROUND: return MessageObject.isRoundVideoMessage(m);
            case SladkiyFindQuery.VOICE: return MessageObject.isVoiceMessage(m);
            case SladkiyFindQuery.MUSIC: return MessageObject.isMusicMessage(m);
            case SladkiyFindQuery.FILE: {
                TLRPC.Document d = MessageObject.getDocument(m);
                return d != null && !MessageObject.isVoiceMessage(m) && !MessageObject.isVideoMessage(m) && !MessageObject.isRoundVideoMessage(m)
                        && !MessageObject.isMusicMessage(m) && !MessageObject.isStickerMessage(m) && !MessageObject.isAnimatedStickerMessage(m) && !MessageObject.isGifMessage(m);
            }
            case SladkiyFindQuery.LINK:
                if (m.media instanceof TLRPC.TL_messageMediaWebPage) return true;
                for (TLRPC.MessageEntity e : m.entities) if (e instanceof TLRPC.TL_messageEntityUrl || e instanceof TLRPC.TL_messageEntityTextUrl) return true;
                return SladkiyFindQuery.textHasType(query.type, or(m.message));
            case SladkiyFindQuery.ADDRESS:
                return m.media instanceof TLRPC.TL_messageMediaGeo || m.media instanceof TLRPC.TL_messageMediaVenue || SladkiyFindQuery.textHasType(query.type, or(m.message));
            case SladkiyFindQuery.PHONE:
                return m.media instanceof TLRPC.TL_messageMediaContact || SladkiyFindQuery.textHasType(query.type, or(m.message));
            default: return SladkiyFindQuery.textHasType(query.type, or(m.message));
        }
    }

    // ===================== ответ =====================

    private void trim() {
        Collections.sort(rows, (a, b) -> a.hits != b.hits ? b.hits - a.hits : a.score != b.score ? Float.compare(b.score, a.score) : b.message.date - a.message.date);
        // если есть сообщения сразу про всё, что спросили, остальные не нужны
        int full = rows.isEmpty() ? 0 : rows.get(0).hits;
        for (int i = rows.size() - 1; i >= 0; i--) if (rows.get(i).hits < full || i >= LIMIT) rows.remove(i);
    }

    private void report(boolean done) {
        lastReport = System.currentTimeMillis();
        trim();
        ArrayList<Row> copy = new ArrayList<>(rows);
        ArrayList<TLRPC.User> loadedUsers = new ArrayList<>();
        ArrayList<TLRPC.Chat> loadedChats = new ArrayList<>();
        try {
            ArrayList<Long> users = new ArrayList<>(), groups = new ArrayList<>();
            for (int i = 0; i < Math.min(copy.size(), done ? LIMIT : 60); i++) {
                TLRPC.Message m = copy.get(i).message;
                MessagesStorage.addUsersAndChatsFromMessage(m, users, groups, null);
                if (m.dialog_id > 0 && !users.contains(m.dialog_id)) users.add(m.dialog_id);
                if (m.dialog_id < 0 && !groups.contains(-m.dialog_id)) groups.add(-m.dialog_id);
            }
            if (!users.isEmpty()) storage.getUsersInternal(users, loadedUsers);
            if (!groups.isEmpty()) storage.getChatsInternal(TextUtils.join(",", groups), loadedChats);
        } catch (Exception e) {
            FileLog.e(e);
        }
        float progress = chats.isEmpty() ? 1 : chat / (float) chats.size();
        AndroidUtilities.runOnUIThread(() -> {
            if (cancelled) return;
            MessagesController.getInstance(account).putUsers(loadedUsers, true);
            MessagesController.getInstance(account).putChats(loadedChats, true);
            callback.onFound(copy, progress, done);
        });
    }
}

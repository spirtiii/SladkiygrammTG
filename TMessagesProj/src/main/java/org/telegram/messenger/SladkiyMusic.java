package org.telegram.messenger;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.SystemClock;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.SQLite.SQLiteCursor;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * SladkiyGram: музыкальный плеер. Собирает музыку из всех чатов (что есть на телефоне, потом поиском Telegram),
 * хранит плейлисты и таймер сна. Играет обычный плеер Telegram, поэтому работают уведомление, наушники и часы.
 * Скрытые, секретные чаты, чаты под PIN и исчезающие сообщения сюда не попадают.
 * Плейлисты помнят номера файлов, а не сообщений: песня не потеряется, если её переслали в другой чат.
 */
public class SladkiyMusic {

    public static final String PREFS = "sladkiy_music";

    static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ===================== песни =====================

    public static class Song {
        public final long id;
        public final String title, artist;
        public final int seconds;
        final TLRPC.Message message;
        private final int account;
        private MessageObject object;

        Song(int account, TLRPC.Message message, TLRPC.Document document) {
            this.account = account;
            this.message = message;
            id = document.id;
            String t = null, a = null;
            int s = 0;
            for (TLRPC.DocumentAttribute x : document.attributes) {
                if (!(x instanceof TLRPC.TL_documentAttributeAudio)) continue;
                t = x.title;
                a = x.performer;
                s = (int) x.duration;
            }
            if (TextUtils.isEmpty(t)) {
                t = FileLoader.getDocumentFileName(document);
                int dot = t == null ? -1 : t.lastIndexOf('.');
                if (dot > 0) t = t.substring(0, dot);
            }
            title = TextUtils.isEmpty(t) ? "Без названия" : t.trim();
            artist = a == null ? "" : a.trim();
            seconds = s;
        }

        public MessageObject object() {
            if (object == null) object = new MessageObject(account, message, false, true);
            return object;
        }

        public String by() {
            return artist.isEmpty() ? "Неизвестный исполнитель" : artist;
        }

        public long dialogId() {
            return message.dialog_id;
        }

        public int messageId() {
            return message.id;
        }

        /** Одинаковые песни из разных чатов: то же имя, тот же исполнитель, длина почти та же. */
        private String twin() {
            return artist.isEmpty() ? null : (artist + '\n' + title).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ") + '\n' + (seconds + 1) / 3;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Song && ((Song) o).id == id;
        }

        @Override
        public int hashCode() {
            return Long.hashCode(id);
        }
    }

    public static class Library {
        /** Новые сверху, без повторов. */
        public final ArrayList<Song> songs = new ArrayList<>();
        private final HashMap<Long, Song> byId = new HashMap<>();

        public Song get(long id) {
            return byId.get(id);
        }

        void fill(Collection<Song> all) {
            ArrayList<Song> sorted = new ArrayList<>(all);
            Collections.sort(sorted, (a, b) -> b.message.date - a.message.date);
            HashMap<String, Song> twins = new HashMap<>();
            for (Song s : sorted) {
                String twin = s.twin();
                Song same = twin == null ? null : twins.get(twin);
                byId.put(s.id, same == null ? s : same);
                if (same != null) continue;
                if (twin != null) twins.put(twin, s);
                songs.add(s);
            }
        }

        /** Песни исполнителя. Если имён несколько («А feat. Б»), то каждого из них. */
        public ArrayList<Song> of(String artist) {
            ArrayList<String> want = new ArrayList<>();
            for (String name : split(artist)) want.add(name.toLowerCase(Locale.ROOT));
            ArrayList<Song> out = new ArrayList<>();
            for (Song s : songs) {
                for (String name : split(s.artist)) {
                    if (!want.contains(name.toLowerCase(Locale.ROOT))) continue;
                    out.add(s);
                    break;
                }
            }
            return out;
        }

        /** Исполнители по алфавиту. «А feat. Б» есть и у А, и у Б. */
        public LinkedHashMap<String, ArrayList<Song>> artists() {
            HashMap<String, ArrayList<Song>> map = new HashMap<>();
            HashMap<String, String> names = new HashMap<>();
            for (Song s : songs) {
                for (String name : split(s.artist)) {
                    String key = name.toLowerCase(Locale.ROOT);
                    ArrayList<Song> list = map.get(key);
                    if (list == null) {
                        map.put(key, list = new ArrayList<>());
                        names.put(key, name);
                    }
                    if (!list.contains(s)) list.add(s);
                }
            }
            ArrayList<String> keys = new ArrayList<>(map.keySet());
            Collections.sort(keys);
            LinkedHashMap<String, ArrayList<Song>> out = new LinkedHashMap<>();
            for (String k : keys) out.put(names.get(k), map.get(k));
            return out;
        }
    }

    static List<String> split(String artist) {
        ArrayList<String> out = new ArrayList<>();
        for (String part : artist.split("(?i)\\s*(?:[,;]|\\(?\\bfeat\\b\\.?|\\(?\\bft\\b\\.?)\\s*")) {
            String p = part.trim();
            if (p.endsWith(")") && !p.contains("(")) p = p.substring(0, p.length() - 1).trim();
            if (!p.isEmpty()) out.add(p);
        }
        return out;
    }

    // ===================== сбор =====================

    private static final class Db extends SQLiteOpenHelper {
        Db(Context context) {
            super(context, "sladkiy_music.db", null, 1);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE songs(user INTEGER, doc INTEGER, uid INTEGER, mid INTEGER, date INTEGER, data BLOB, PRIMARY KEY(user, doc))");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int from, int to) {
        }
    }

    private static Db db;

    private static synchronized SQLiteDatabase db() {
        if (db == null) db = new Db(ApplicationLoader.applicationContext);
        return db.getWritableDatabase();
    }

    public interface Listener {
        /** searching — ещё спрашиваем Telegram, песни могут добавиться. */
        void onMusic(Library library, boolean searching);
    }

    private static final int PAGE = 100, PAGES = 40;

    /** Один сбор музыки для открытого экрана. */
    public static class Loader {
        private final int account;
        private final long user;
        private Listener listener;
        private final LinkedHashMap<Long, Song> found = new LinkedHashMap<>(); // только в очереди базы
        private int pages, request;

        private Loader(int account, Listener listener) {
            this.account = account;
            this.listener = listener;
            user = UserConfig.getInstance(account).getClientUserId();
        }

        public void cancel() {
            listener = null;
            if (request != 0) ConnectionsManager.getInstance(account).cancelRequest(request, true);
        }

        private void queue(Runnable r) {
            MessagesStorage.getInstance(account).getStorageQueue().postRunnable(() -> {
                if (listener != null) r.run();
            });
        }

        private void local() {
            SQLiteCursor c = null;
            try {
                c = MessagesStorage.getInstance(account).getDatabase().queryFinalized("SELECT data, mid, uid FROM media_v4 WHERE uid != 0 AND mid > 0 AND type = " + MediaDataController.MEDIA_MUSIC);
                while (c.next()) {
                    NativeByteBuffer data = c.byteBufferValue(0);
                    if (data == null) continue;
                    TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                    if (m != null) m.readAttachPath(data, user);
                    data.reuse();
                    if (m == null) continue;
                    m.id = c.intValue(1);
                    m.dialog_id = c.longValue(2);
                    add(m);
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (c != null) c.dispose();
            }
            try (Cursor s = db().rawQuery("SELECT data, uid, mid FROM songs WHERE user = " + user, null)) {
                while (s.moveToNext()) {
                    SerializedData data = new SerializedData(s.getBlob(0));
                    TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                    data.cleanup();
                    if (m == null) continue;
                    m.dialog_id = s.getLong(1);
                    m.id = s.getInt(2);
                    add(m);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            report(true);
            AndroidUtilities.runOnUIThread(() -> ask(0, 0, 0));
        }

        private boolean add(TLRPC.Message m) {
            TLRPC.Document document = MessageObject.getDocument(m);
            if (document == null || !MessageObject.isMusicMessage(m) || SladkiyFind.vanishing(m) || SladkiyFind.closed(account, m.dialog_id)) return false;
            Song old = found.get(document.id);
            if (old != null && old.message.date >= m.date) return false;
            found.put(document.id, new Song(account, m, document));
            return old == null;
        }

        private void report(boolean searching) {
            Library library = new Library();
            library.fill(found.values());
            AndroidUtilities.runOnUIThread(() -> {
                if (listener != null) listener.onMusic(library, searching);
            });
        }

        /** Страница поиска по всем чатам. Когда всё уже собрано, хватает первой: дальше только знакомое. */
        private void ask(int rate, int offsetId, long offsetDialog) {
            if (listener == null) return;
            TLRPC.TL_messages_searchGlobal req = new TLRPC.TL_messages_searchGlobal();
            req.q = "";
            req.filter = new TLRPC.TL_inputMessagesFilterMusic();
            req.limit = PAGE;
            req.offset_rate = rate;
            req.offset_id = offsetId;
            req.offset_peer = offsetDialog == 0 ? new TLRPC.TL_inputPeerEmpty() : MessagesController.getInstance(account).getInputPeer(offsetDialog);
            request = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                request = 0;
                if (listener == null) return;
                if (!(response instanceof TLRPC.messages_Messages)) {
                    queue(() -> report(false));
                    return;
                }
                TLRPC.messages_Messages res = (TLRPC.messages_Messages) response;
                MessagesStorage.getInstance(account).putUsersAndChats(res.users, res.chats, true, true);
                MessagesController.getInstance(account).putUsers(res.users, false);
                MessagesController.getInstance(account).putChats(res.chats, false);
                queue(() -> page(res));
            }));
        }

        private void page(TLRPC.messages_Messages res) {
            int fresh = 0;
            SQLiteDatabase base = db();
            base.beginTransaction();
            try {
                for (TLRPC.Message m : res.messages) {
                    m.dialog_id = MessageObject.getDialogId(m);
                    if (!add(m)) continue;
                    fresh++;
                    SerializedData data = new SerializedData(m.getObjectSize());
                    m.serializeToStream(data);
                    ContentValues v = new ContentValues();
                    v.put("user", user);
                    v.put("doc", MessageObject.getDocument(m).id);
                    v.put("uid", m.dialog_id);
                    v.put("mid", m.id);
                    v.put("date", m.date);
                    v.put("data", data.toByteArray());
                    data.cleanup();
                    base.insertWithOnConflict("songs", null, v, SQLiteDatabase.CONFLICT_REPLACE);
                }
                base.setTransactionSuccessful();
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                base.endTransaction();
            }
            String key = "all_" + user;
            boolean last = res.messages.isEmpty() || res.next_rate == 0 && res.messages.size() < PAGE, known = fresh == 0 && prefs().getBoolean(key, false);
            if (last) prefs().edit().putBoolean(key, true).apply();
            boolean more = !last && !known && ++pages < PAGES;
            if (fresh > 0 || !more) report(more);
            if (!more) return;
            TLRPC.Message m = res.messages.get(res.messages.size() - 1);
            AndroidUtilities.runOnUIThread(() -> ask(res.next_rate, m.id, m.dialog_id), 350);
        }
    }

    public static Loader load(int account, Listener listener) {
        Loader l = new Loader(account, listener);
        l.queue(l::local);
        return l;
    }

    // ===================== плейлисты =====================

    public static final String LIKED = "liked";

    public static class Playlist {
        public final String id;
        public String name;
        public final ArrayList<Long> songs = new ArrayList<>();

        Playlist(String id, String name) {
            this.id = id;
            this.name = name;
        }

        /** Только те песни, которые сейчас видно: скрытые чаты молчат. */
        public ArrayList<Song> in(Library library) {
            ArrayList<Song> out = new ArrayList<>();
            for (long s : songs) {
                Song song = library.get(s);
                if (song != null && !out.contains(song)) out.add(song);
            }
            return out;
        }
    }

    private static final HashMap<Long, ArrayList<Playlist>> lists = new HashMap<>();

    /** Первым всегда «Любимое». */
    public static ArrayList<Playlist> playlists(int account) {
        long user = UserConfig.getInstance(account).getClientUserId();
        ArrayList<Playlist> out = lists.get(user);
        if (out != null) return out;
        out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs().getString("lists_" + user, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Playlist p = new Playlist(o.getString("id"), o.getString("name"));
                JSONArray s = o.getJSONArray("songs");
                for (int j = 0; j < s.length(); j++) p.songs.add(s.getLong(j));
                out.add(p);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (out.isEmpty() || !LIKED.equals(out.get(0).id)) out.add(0, new Playlist(LIKED, "Любимое"));
        lists.put(user, out);
        return out;
    }

    public static Playlist playlist(int account, String id) {
        for (Playlist p : playlists(account)) if (p.id.equals(id)) return p;
        return null;
    }

    public static Playlist create(int account, String name) {
        Playlist p = new Playlist(Long.toString(System.currentTimeMillis(), 36), name);
        playlists(account).add(p);
        save(account);
        return p;
    }

    public static void delete(int account, Playlist p) {
        if (LIKED.equals(p.id)) return;
        playlists(account).remove(p);
        save(account);
    }

    public static void save(int account) {
        try {
            JSONArray a = new JSONArray();
            for (Playlist p : playlists(account)) {
                JSONArray s = new JSONArray();
                for (long id : p.songs) s.put(id);
                a.put(new JSONObject().put("id", p.id).put("name", p.name).put("songs", s));
            }
            prefs().edit().putString("lists_" + UserConfig.getInstance(account).getClientUserId(), a.toString()).apply();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** Добавить песню или убрать, если она уже там. Новые встают сверху. */
    public static boolean toggle(int account, Playlist p, long song) {
        boolean add = !p.songs.remove((Long) song);
        if (add) p.songs.add(0, song);
        save(account);
        return add;
    }

    public static boolean liked(int account, long song) {
        return playlists(account).get(0).songs.contains(song);
    }

    /** Номер песни у сообщения, 0 — это не музыка. */
    public static long id(MessageObject m) {
        return m == null || !m.isMusic() || m.getDocument() == null ? 0 : m.getDocument().id;
    }

    // ===================== играть =====================

    public static void play(List<Song> list, Song from) {
        ArrayList<MessageObject> objects = new ArrayList<>(list.size());
        for (Song s : list) objects.add(s.object());
        MediaController.getInstance().sgPlay(objects, from.object());
    }

    public static void shuffle(List<Song> list) {
        if (list.isEmpty()) return;
        if (!SharedConfig.shuffleMusic) MediaController.getInstance().setPlaybackOrderType(2);
        play(list, list.get(Utilities.random.nextInt(list.size())));
    }

    /** Открывать этот плеер вместо обычного, когда нажали на играющую музыку. */
    public static boolean own() {
        return prefs().getBoolean("own_player", true);
    }

    public static void setOwn(boolean own) {
        prefs().edit().putBoolean("own_player", own).apply();
    }

    // ===================== таймер сна =====================

    private static final int FADE = 20000;
    private static long sleepAt;
    private static boolean sleepAfter;
    private static final Runnable sleeping = SladkiyMusic::tickSleep;

    /** Замолчать через столько минут, 0 — выключить таймер. */
    public static void sleep(int minutes) {
        AndroidUtilities.cancelRunOnUIThread(sleeping);
        sleepAfter = false;
        sleepAt = minutes == 0 ? 0 : SystemClock.elapsedRealtime() + minutes * 60000L;
        SladkiyEqualizer.fade = 1;
        if (sleepAt != 0) AndroidUtilities.runOnUIThread(sleeping, Math.max(0, minutes * 60000L - FADE));
    }

    /** Замолчать, когда доиграет эта песня. */
    public static void sleepAfterSong() {
        sleep(0);
        sleepAfter = true;
    }

    /** Сколько осталось, мс; 0 — таймер выключен, −1 — до конца песни. */
    public static long sleepLeft() {
        return sleepAfter ? -1 : sleepAt == 0 ? 0 : Math.max(1, sleepAt - SystemClock.elapsedRealtime());
    }

    private static void tickSleep() {
        long left = sleepAt - SystemClock.elapsedRealtime();
        if (left > 0) {
            SladkiyEqualizer.fade = Math.max(0, Math.min(1, left / (float) FADE));
            AndroidUtilities.runOnUIThread(sleeping, Math.min(200, left));
            return;
        }
        sleepAt = 0;
        SladkiyEqualizer.fade = 0;
        MediaController c = MediaController.getInstance();
        if (c.getPlayingMessageObject() != null && !c.isMessagePaused()) c.pauseMessage(c.getPlayingMessageObject(), false);
        AndroidUtilities.runOnUIThread(() -> {
            if (sleepAt == 0) SladkiyEqualizer.fade = 1;
        }, 700);
    }

    /** Песня доиграла. Если таймер ждал её конца, дальше не играем. */
    static boolean stopHere() {
        boolean stop = sleepAfter;
        sleepAfter = false;
        return stop;
    }
}

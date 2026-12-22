package org.telegram.messenger;

import android.net.Uri;
import android.os.SystemClock;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.audioinfo.AudioInfo;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * SladkiyGram: текст песни. Сначала ищем внутри самого файла, потом в открытой базе LRCLIB.
 * В базу уходят только название, исполнитель и длина песни, и только когда человек открыл текст.
 */
public class SladkiyLyrics {

    public static final String KEY_OPEN = "lyricsOpen";
    private static final String API = "https://lrclib.net/api/";
    private static final long FORGET_MISS = 3 * 24 * 3600_000L; // тексты в базу добавляют люди, поэтому спросим ещё раз
    private static final int CLOSE = 3, NEAR = 12; // на сколько секунд может отличаться длина песни

    public static final int LOADING = 0, READY = 1, NONE = 2, INSTRUMENTAL = 3, OFFLINE = 4;

    public static class Song {
        public int state = LOADING;
        /** Есть время строк, можно подсвечивать. */
        public boolean synced;
        public List<SladkiyLyricsText.Line> lines = new ArrayList<>();
        private long askedAt = SystemClock.elapsedRealtime();
    }

    private static final java.util.LinkedHashMap<String, Song> cache = new java.util.LinkedHashMap<>();

    /** Текст песни. Если он ещё не загружен, вернёт пустой и позовёт {@code done} на главном потоке. */
    public static Song get(MessageObject m, Runnable done) {
        String[] song = SladkiyLyricsText.song(m.getMusicTitle(false), m.getMusicAuthor(false));
        int seconds = (int) Math.round(m.getDuration());
        String key = song[0] + "\n" + song[1] + "\n" + seconds;
        Song known = cache.get(key);
        if (known != null && !(known.state == OFFLINE && SystemClock.elapsedRealtime() - known.askedAt > 5000)) return known;
        Song now = new Song();
        cache.put(key, now);
        if (cache.size() > 40) cache.remove(cache.keySet().iterator().next());
        File audio = file(m);
        Utilities.externalNetworkQueue.postRunnable(() -> {
            Song found = load(key, song[0], song[1], seconds, audio);
            AndroidUtilities.runOnUIThread(() -> {
                now.lines = found.lines;
                now.synced = found.synced;
                now.state = found.state;
                done.run();
            });
        });
        return now;
    }

    private static File file(MessageObject m) {
        if (m.messageOwner != null && !TextUtils.isEmpty(m.messageOwner.attachPath)) {
            File f = new File(m.messageOwner.attachPath);
            if (f.exists()) return f;
        }
        File f = FileLoader.getInstance(m.currentAccount).getPathToMessage(m.messageOwner);
        return f != null && f.exists() ? f : null;
    }

    private static Song load(String key, String artist, String title, int seconds, File audio) {
        Song out = new Song();
        String inside = null;
        if (audio != null) {
            try {
                AudioInfo info = AudioInfo.getAudioInfo(audio);
                if (info != null) inside = info.getLyrics();
            } catch (Throwable e) {
                FileLog.e(e);
            }
            if (fill(out, inside, null) && out.synced) return out;
        }
        // в файле текст без времени: в базе может быть такой же, но с временем
        Song found = title.isEmpty() ? null : fromBase(key, artist, title, seconds);
        if (found != null && (found.synced || out.state != READY)) return found;
        if (out.state != READY) out.state = NONE;
        return out;
    }

    private static Song fromBase(String key, String artist, String title, int seconds) {
        Song out = new Song();
        File saved = new File(folder(), Utilities.MD5(key) + ".json");
        try {
            JSONObject o = null;
            if (saved.exists()) {
                o = new JSONObject(new String(read(new FileInputStream(saved)), "UTF-8"));
                if (o.length() == 0 && System.currentTimeMillis() - saved.lastModified() > FORGET_MISS) o = null;
            }
            if (o == null) {
                o = ask(artist, title, seconds);
                try (FileOutputStream s = new FileOutputStream(saved)) {
                    s.write(o.toString().getBytes("UTF-8"));
                }
            }
            if (o.optBoolean("instrumental")) out.state = INSTRUMENTAL;
            else if (!fill(out, text(o, "syncedLyrics"), text(o, "plainLyrics"))) out.state = NONE;
        } catch (Throwable e) {
            FileLog.e(e);
            out.state = OFFLINE;
        }
        return out;
    }

    private static boolean fill(Song out, String lrc, String plain) {
        out.lines = SladkiyLyricsText.synced(lrc);
        out.synced = out.lines.size() > 1;
        if (!out.synced) out.lines = SladkiyLyricsText.plain(TextUtils.isEmpty(plain) ? lrc : plain);
        if (out.lines.isEmpty()) return false;
        out.state = READY;
        return true;
    }

    private static String text(JSONObject o, String name) {
        return o.isNull(name) ? null : o.optString(name);
    }

    /** Пустой объект — в базе такой песни нет. */
    private static JSONObject ask(String artist, String title, int seconds) throws Exception {
        if (!artist.isEmpty() && seconds > 0) {
            String exact = open("get?artist_name=" + Uri.encode(artist) + "&track_name=" + Uri.encode(title) + "&duration=" + seconds);
            if (exact != null) {
                JSONObject o = new JSONObject(exact);
                if (text(o, "syncedLyrics") != null || o.optBoolean("instrumental")) return o;
            }
        }
        String many = open("search?track_name=" + Uri.encode(title) + (artist.isEmpty() ? "" : "&artist_name=" + Uri.encode(artist)));
        JSONObject best = choose(many, artist, title, seconds);
        return best != null ? best : new JSONObject();
    }

    static JSONObject choose(String list, String artist, String title, int seconds) throws Exception {
        if (list == null) return null;
        JSONArray a = new JSONArray(list);
        JSONObject best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (!SladkiyLyricsText.same(title, o.optString("trackName")) || !artist.isEmpty() && !SladkiyLyricsText.same(artist, o.optString("artistName"))) continue;
            double away = seconds <= 0 ? 0 : Math.abs(o.optDouble("duration", 0) - seconds);
            if (artist.isEmpty() && away > CLOSE) continue; // без исполнителя верим только точной длине
            boolean synced = text(o, "syncedLyrics") != null;
            if (synced && away > NEAR) {
                o.remove("syncedLyrics"); // другая версия песни: слова те же, а время не совпадёт
                synced = false;
            }
            if (!synced && text(o, "plainLyrics") == null) continue;
            double cost = away + (synced ? 0 : 1000);
            if (cost < least) {
                least = cost;
                best = o;
            }
        }
        return best;
    }

    /** @return ответ, null — такой песни нет */
    private static String open(String path) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(API + path).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "SladkiyGram");
        try {
            int code = c.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new java.io.IOException("lrclib " + code);
            return new String(read(c.getInputStream()), "UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static byte[] read(InputStream from) throws Exception {
        try (InputStream in = from) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    private static File folder() {
        File f = new File(ApplicationLoader.applicationContext.getCacheDir(), "sladkiy_lyrics");
        f.mkdirs();
        return f;
    }
}

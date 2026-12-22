package org.telegram.messenger;

import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * SladkiyGram 7.0: своя вибрация на каждое событие и на каждый чат. Рисунок — это паузы и толчки в миллисекундах,
 * как у Android: {пауза, толчок, пауза, толчок…}. Для уведомлений он уходит в канал Android, внутри приложения играем сами.
 */
public class SladkiyVibration {

    /** События. Первые пять уходят в уведомления и звонки, остальные случаются внутри приложения. */
    public static final int PRIVATE = 0, GROUP = 1, CHANNEL = 2, REACTION = 3, CALL = 4, SEND = 5, RECEIVE = 6, READ = 7, TYPING = 8;
    public static final int FIRST_INSIDE = SEND;
    public static final String[] EVENT_NAMES = {"Личные чаты", "Группы", "Каналы", "Реакции", "Звонки",
            "Отправка", "Ответ в открытом чате", "Сообщение прочитали", "Собеседник печатает"};
    private static final String[] EVENT_KEYS = {"private", "group", "channel", "reaction", "call", "send", "receive", "read", "typing"};

    /** Номера рисунков: 0 и 1 особые, дальше готовые, со 100 — настуканные. */
    public static final int DEFAULT = 0, NONE = 1, FIRST_READY = 2, FIRST_OWN = 100;
    private static final int TUK = 2;
    private static final String[] READY_NAMES = {"Тук", "Тук-тук", "Три коротких", "Сердце", "Волна", "Нарастание", "Галоп", "Мурчание", "Долгий", "SOS"};
    private static final long[][] READY = {
            {0, 35},
            {0, 40, 90, 40},
            {0, 30, 70, 30, 70, 30},
            {0, 45, 110, 90, 420, 45, 110, 90},
            {0, 60, 60, 110, 60, 170, 60, 110, 60, 60},
            {0, 20, 90, 40, 80, 70, 70, 110, 60, 190},
            {0, 35, 60, 35, 60, 90, 180, 35, 60, 35, 60, 90},
            {0, 22, 26, 22, 26, 22, 26, 22, 26, 22, 26, 22, 26, 22, 26, 22, 26, 22, 26, 22},
            {0, 600},
            {0, 60, 80, 60, 80, 60, 200, 180, 80, 180, 80, 180, 200, 60, 80, 60, 80, 60},
    };

    public static final String[] POWER_NAMES = {"Лёгкая", "Средняя", "Сильная"};
    private static final int MAX_TIME = 5000, MAX_PARTS = 40, MAX_OWN = 20;
    private static final String OWN = "vibOwn";

    // ===================== свои рисунки =====================

    public static class Own {
        public final int id;
        public String name;
        public final long[] timings;

        Own(int id, String name, long[] timings) {
            this.id = id;
            this.name = name;
            this.timings = timings;
        }
    }

    private static ArrayList<Own> own;
    private static String ownSource;

    public static synchronized ArrayList<Own> own() {
        String json = SladkiyFeatures.prefs().getString(OWN, "[]");
        // резервная копия и чужой вид могут подменить настройку, поэтому сверяемся с ней
        if (own != null && json.equals(ownSource)) return own;
        ArrayList<Own> list = new ArrayList<>();
        try {
            JSONArray all = new JSONArray(json);
            for (int i = 0; i < Math.min(all.length(), MAX_OWN); i++) {
                JSONObject o = all.getJSONObject(i);
                JSONArray t = o.getJSONArray("t");
                long[] timings = new long[t.length()];
                for (int j = 0; j < timings.length; j++) timings[j] = t.getLong(j);
                timings = clean(timings);
                int id = o.getInt("id");
                if (timings != null && id >= FIRST_OWN) list.add(new Own(id, o.optString("name", "Мой ритм"), timings));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        ownSource = json;
        return own = list;
    }

    private static synchronized void saveOwn(ArrayList<Own> list) {
        JSONArray all = new JSONArray();
        try {
            for (Own o : list) {
                JSONArray t = new JSONArray();
                for (long v : o.timings) t.put(v);
                all.put(new JSONObject().put("id", o.id).put("name", o.name).put("t", t));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        own = null;
        SladkiyFeatures.prefs().edit().putString(OWN, all.toString()).apply();
    }

    /** @return номер нового рисунка или DEFAULT, если записать не получилось. */
    public static int addOwn(String name, long[] timings) {
        timings = clean(timings);
        ArrayList<Own> list = new ArrayList<>(own());
        if (timings == null || list.size() >= MAX_OWN) return DEFAULT;
        int id = FIRST_OWN;
        for (Own o : list) id = Math.max(id, o.id + 1);
        list.add(new Own(id, name, timings));
        saveOwn(list);
        return id;
    }

    public static boolean ownFull() {
        return own().size() >= MAX_OWN;
    }

    public static void renameOwn(int id, String name) {
        ArrayList<Own> list = new ArrayList<>(own());
        for (Own o : list) if (o.id == id) o.name = name;
        saveOwn(list);
    }

    public static void removeOwn(int id) {
        ArrayList<Own> list = new ArrayList<>(own());
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        saveOwn(list);
        applyToNotifications();
    }

    /** Слишком короткие и слишком длинные части ломают вибрацию на некоторых телефонах, поэтому подрезаем. */
    static long[] clean(long[] timings) {
        if (timings == null || timings.length < 2) return null;
        int n = Math.min(timings.length, MAX_PARTS);
        if (n % 2 != 0) n--;
        long[] out = new long[n];
        long total = 0;
        for (int i = 0; i < n; i++) {
            long v = i == 0 ? 0 : Math.max(i % 2 == 1 ? 15 : 20, Math.min(timings[i], 2000));
            if (total + v > MAX_TIME) return i < 2 ? null : java.util.Arrays.copyOf(out, i % 2 == 0 ? i : i - 1);
            out[i] = v;
            total += v;
        }
        return out;
    }

    // ===================== выбор =====================

    /** Все рисунки по порядку: как в телефоне, без вибрации, готовые, свои. */
    public static ArrayList<Integer> all() {
        ArrayList<Integer> ids = new ArrayList<>();
        ids.add(DEFAULT);
        ids.add(NONE);
        for (int i = 0; i < READY.length; i++) ids.add(FIRST_READY + i);
        for (Own o : own()) ids.add(o.id);
        return ids;
    }

    public static String name(int id) {
        if (id == NONE) return "Не вибрировать";
        if (id >= FIRST_READY && id < FIRST_READY + READY.length) return READY_NAMES[id - FIRST_READY];
        for (Own o : own()) if (o.id == id) return o.name;
        return "Как обычно";
    }

    /** null — своего рисунка нет. */
    public static long[] timings(int id) {
        if (id >= FIRST_READY && id < FIRST_READY + READY.length) return READY[id - FIRST_READY];
        if (id >= FIRST_OWN) for (Own o : own()) if (o.id == id) return o.timings;
        return null;
    }

    private static boolean exists(int id) {
        return id == NONE || timings(id) != null;
    }

    public static int forEvent(int event) {
        // до 7.0 были два переключателя: кто их включал, у того вибрация остаётся
        int old = event == SEND && SladkiyFeatures.bool(SladkiyFeatures.VIBRO_SEND, false)
                || event == RECEIVE && SladkiyFeatures.bool(SladkiyFeatures.VIBRO_RECEIVE, false) ? TUK : DEFAULT;
        int id = SladkiyFeatures.integer("vib_" + EVENT_KEYS[event], old);
        return exists(id) ? id : DEFAULT;
    }

    public static void setEvent(int event, int id) {
        SladkiyFeatures.put("vib_" + EVENT_KEYS[event], id);
        if (event < CALL) applyToNotifications();
    }

    private static String chatKey(int account, long dialogId) {
        return "vibchat_" + account + "_" + dialogId;
    }

    public static int forChat(int account, long dialogId) {
        int id = SladkiyFeatures.integer(chatKey(account, dialogId), DEFAULT);
        return exists(id) ? id : DEFAULT;
    }

    public static void setChat(int account, long dialogId, int id) {
        if (id == DEFAULT) SladkiyFeatures.prefs().edit().remove(chatKey(account, dialogId)).apply();
        else SladkiyFeatures.put(chatKey(account, dialogId), id);
        NotificationsController.getInstance(account).deleteNotificationChannel(dialogId, 0);
    }

    /** Рисунок для уведомления: сначала чат, потом вид чата. */
    public static int forNotification(int account, long dialogId, int type) {
        int chat = forChat(account, dialogId);
        if (chat != DEFAULT) return chat;
        switch (type) {
            case NotificationsController.TYPE_PRIVATE: return forEvent(PRIVATE);
            case NotificationsController.TYPE_GROUP: return forEvent(GROUP);
            case NotificationsController.TYPE_CHANNEL: return forEvent(CHANNEL);
            case NotificationsController.TYPE_REACTIONS_MESSAGES:
            case NotificationsController.TYPE_REACTIONS_STORIES: return forEvent(REACTION);
        }
        return DEFAULT;
    }

    /** Звонок: рисунок повторяется, пока звонят. null — звонит как обычно. */
    public static long[] forCall(int account, long userId) {
        int id = forChat(account, userId);
        if (id == DEFAULT) id = forEvent(CALL);
        if (id == NONE) return new long[0];
        long[] t = timings(id);
        if (t == null) return null;
        long[] looped = java.util.Arrays.copyOf(t, t.length + 1);
        looped[t.length] = 700;
        return looped;
    }

    /** Android запоминает вибрацию в канале уведомлений, поэтому после перемены каналы создаются заново. */
    private static void applyToNotifications() {
        int[] types = {NotificationsController.TYPE_PRIVATE, NotificationsController.TYPE_GROUP, NotificationsController.TYPE_CHANNEL,
                NotificationsController.TYPE_REACTIONS_MESSAGES};
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) continue;
            for (int type : types) NotificationsController.getInstance(a).deleteNotificationChannelGlobal(type);
        }
    }

    // ===================== проигрывание =====================

    private static final android.media.AudioAttributes NOTIFICATION = new android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build();
    private static final long[] lastPlayed = new long[EVENT_NAMES.length];

    /** Событие внутри приложения. */
    public static void event(int event) {
        int id = forEvent(event);
        if (id < FIRST_READY) return;
        long now = System.currentTimeMillis();
        if (event != SEND && now - lastPlayed[event] < 700) return;
        lastPlayed[event] = now;
        play(id);
    }

    public static void play(int id) {
        long[] t = timings(id);
        if (t != null) play(t);
        else if (id == DEFAULT) play(READY[1]);
        else stop();
    }

    /** Для правил: Android глушит вибрацию из фона, если не сказать, что это уведомление. */
    static void playAlways(int id) {
        long[] t = timings(id);
        if (t != null) play(t, true);
    }

    public static void play(long[] timings) {
        play(timings, false);
    }

    private static void play(long[] timings, boolean notification) {
        try {
            Vibrator v = AndroidUtilities.getVibrator();
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26 && v.hasAmplitudeControl()) {
                int power = new int[]{70, 150, 255}[SladkiyFeatures.vibroPower()];
                int[] amplitudes = new int[timings.length];
                for (int i = 1; i < timings.length; i += 2) amplitudes[i] = power;
                VibrationEffect effect = VibrationEffect.createWaveform(timings, amplitudes, -1);
                if (notification) v.vibrate(effect, NOTIFICATION);
                else v.vibrate(effect);
            } else {
                if (notification) v.vibrate(timings, -1, NOTIFICATION);
                else v.vibrate(timings, -1);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** Телефон гудит, пока палец лежит на площадке. */
    public static void hold(boolean down) {
        if (down) play(new long[]{0, MAX_TIME});
        else stop();
    }

    public static void stop() {
        try {
            Vibrator v = AndroidUtilities.getVibrator();
            if (v != null) v.cancel();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    // ===================== собеседник печатает =====================

    private static long typingDialog;
    private static boolean typing;

    /** Толчок только в момент, когда человек начал печатать. */
    public static void onTyping(long dialogId, boolean now) {
        boolean started = now && !(typing && typingDialog == dialogId);
        typingDialog = dialogId;
        typing = now;
        if (started) event(TYPING);
    }
}

package org.telegram.messenger;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SladkiyGram 7.0: «Правила» — если пришло такое сообщение, то сделать вот это. Всё считается на телефоне.
 * Не трогаем скрытые чаты, чаты под PIN, секретные чаты и служебный чат Telegram с кодами входа.
 */
public class SladkiyRules {

    public static final int ANY = 0, TEXT = 1, PHOTO = 2, VIDEO = 3, VOICE = 4, FILE = 5, LINK = 6, CODE = 7, STICKER = 8, MENTION = 9;
    public static final String[] TYPE_NAMES = {"Любое сообщение", "Текст", "Фото", "Видео", "Голосовое или кружок", "Файл", "Ссылка", "Код из цифр", "Стикер или GIF", "Меня упомянули"};
    private static final String[] TYPE_WORDS = {"", "текст", "фото", "видео", "голосовое или кружок", "файл", "ссылка", "код из цифр", "стикер или GIF", "упоминание меня"};

    public static final String[] MODES = {"Обычный", "За рулём", "Сплю", "На работе", "Отдыхаю"};
    private static final String[] MODE_REPLIES = {"Сейчас занят, отвечу позже", "Я за рулём, перезвоню", "Я сплю, отвечу утром", "Я на работе, отвечу позже", "Я отдыхаю, отвечу позже"};

    private static final long TELEGRAM = 777000;
    private static final int REPLY_PAUSE = 30 * 60_000, REPLIES_PER_HOUR = 20, FORWARDS_PER_HOUR = 60, FRESH = 180;
    private static final long MAX_FILE = 200L * 1024 * 1024;

    public static class Rule {
        public long id, owner;
        public boolean on = true;
        // если
        public ArrayList<Long> chats = new ArrayList<>();
        public int who; // флаги папок Telegram: контакты, группы, каналы…
        public int type;
        public String words = "";
        public int from = -1, to = -1; // минуты от полуночи
        public int mode;
        // то
        public boolean loud, show, quiet, copy, read;
        public int vibration;
        public String reply = "", folder = "";
        public long forward;

        public Rule() {
            id = System.currentTimeMillis();
        }

        Rule(JSONObject o) throws Exception {
            id = o.getLong("id");
            owner = o.optLong("owner");
            on = o.optBoolean("on", true);
            JSONArray c = o.optJSONArray("chats");
            for (int i = 0; c != null && i < c.length(); i++) chats.add(c.getLong(i));
            who = o.optInt("who");
            type = Math.max(0, Math.min(TYPE_NAMES.length - 1, o.optInt("type")));
            words = o.optString("words");
            from = o.optInt("from", -1);
            to = o.optInt("to", -1);
            mode = Math.max(0, Math.min(MODES.length - 1, o.optInt("mode")));
            loud = o.optBoolean("loud");
            show = o.optBoolean("show");
            quiet = o.optBoolean("quiet");
            copy = o.optBoolean("copy");
            read = o.optBoolean("read");
            vibration = o.optInt("vibration");
            reply = o.optString("reply");
            folder = o.optString("folder");
            forward = o.optLong("forward");
        }

        JSONObject json() throws Exception {
            JSONArray c = new JSONArray();
            for (long chat : chats) c.put(chat);
            return new JSONObject().put("id", id).put("owner", owner).put("on", on).put("chats", c).put("who", who).put("type", type).put("words", words)
                    .put("from", from).put("to", to).put("mode", mode).put("loud", loud).put("show", show).put("quiet", quiet).put("copy", copy)
                    .put("read", read).put("vibration", vibration).put("reply", reply).put("folder", folder).put("forward", forward);
        }

        public Rule copy() {
            try {
                return new Rule(json());
            } catch (Exception e) {
                FileLog.e(e);
                return new Rule();
            }
        }

        public boolean hasAction() {
            return loud || show || quiet || copy || read || vibration >= SladkiyVibration.FIRST_READY || !reply.isEmpty() || !folder.isEmpty() || forward != 0;
        }

        public boolean hasTime() {
            return from >= 0 && to >= 0 && from != to;
        }

        ArrayList<String> wordList() {
            ArrayList<String> out = new ArrayList<>();
            for (String w : words.split("[,\n]")) if (!w.trim().isEmpty()) out.add(w.trim());
            return out;
        }
    }

    // ===================== хранение =====================

    public static final String PREFS = "sladkiy_rules";
    private static volatile ArrayList<Rule> rules;

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static ArrayList<Rule> all() {
        ArrayList<Rule> list = rules;
        if (list != null) return list;
        list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs().getString("rules", "[]"));
            for (int i = 0; i < a.length(); i++) list.add(new Rule(a.getJSONObject(i)));
        } catch (Exception e) {
            FileLog.e(e);
        }
        return rules = list;
    }

    public static ArrayList<Rule> of(int account) {
        long self = UserConfig.getInstance(account).getClientUserId();
        ArrayList<Rule> out = new ArrayList<>();
        for (Rule r : all()) if (r.owner == self) out.add(r);
        return out;
    }

    public static synchronized void save(int account, Rule rule) {
        rule.owner = UserConfig.getInstance(account).getClientUserId();
        ArrayList<Rule> list = new ArrayList<>(all());
        int at = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id == rule.id) at = i;
        if (at >= 0) list.set(at, rule);
        else list.add(rule);
        store(list);
    }

    public static synchronized void remove(long id) {
        ArrayList<Rule> list = new ArrayList<>(all());
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        store(list);
        prefs().edit().remove("n_" + id).remove("t_" + id).apply();
    }

    private static void store(ArrayList<Rule> list) {
        JSONArray a = new JSONArray();
        try {
            for (Rule r : list) a.put(r.json());
        } catch (Exception e) {
            FileLog.e(e);
        }
        rules = list;
        prefs().edit().putString("rules", a.toString()).apply();
    }

    public static int mode() {
        return Math.max(0, Math.min(MODES.length - 1, prefs().getInt("mode", 0)));
    }

    public static void setMode(int mode) {
        SharedPreferences.Editor e = prefs().edit().putInt("mode", mode);
        if (mode != 0) e.putInt("lastMode", mode);
        e.apply();
        synchronized (replied) {
            replied.clear(); // новый режим — отвечаем заново
        }
        SladkiyModeTile.refresh();
    }

    /** Режим для плитки в шторке: последний включённый. */
    public static int lastMode() {
        return Math.max(1, Math.min(MODES.length - 1, prefs().getInt("lastMode", 1)));
    }

    public static String modeReply(int mode) {
        return MODE_REPLIES[mode];
    }

    // ===================== словами =====================

    public static String describeIf(int account, Rule r) {
        StringBuilder s = new StringBuilder();
        ArrayList<String> who = new ArrayList<>();
        for (long chat : r.chats) who.add(chatName(account, chat));
        if ((r.who & MessagesController.DIALOG_FILTER_FLAG_CONTACTS) != 0) who.add("контакты");
        if ((r.who & MessagesController.DIALOG_FILTER_FLAG_NON_CONTACTS) != 0) who.add("незнакомые");
        if ((r.who & MessagesController.DIALOG_FILTER_FLAG_GROUPS) != 0) who.add("группы");
        if ((r.who & MessagesController.DIALOG_FILTER_FLAG_CHANNELS) != 0) who.add("каналы");
        if ((r.who & MessagesController.DIALOG_FILTER_FLAG_BOTS) != 0) who.add("боты");
        s.append(who.isEmpty() ? "Пишет кто угодно" : "Пишет: " + join(who, 3, ", "));
        if (r.type != ANY) s.append("\nПришло: ").append(TYPE_WORDS[r.type]);
        ArrayList<String> words = r.wordList();
        if (!words.isEmpty()) {
            for (int i = 0; i < words.size(); i++) words.set(i, "«" + words.get(i) + "»");
            s.append("\nВ тексте ").append(join(words, 4, " или "));
        }
        if (r.hasTime()) s.append("\nС ").append(time(r.from)).append(" до ").append(time(r.to));
        if (r.mode != 0) s.append("\nРежим «").append(MODES[r.mode]).append("»");
        return s.toString();
    }

    public static String describeThen(int account, Rule r) {
        ArrayList<String> s = new ArrayList<>();
        if (r.loud) s.add("Громкий сигнал, даже если телефон без звука");
        if (r.show) s.add("Показать, даже если чат без звука");
        if (r.quiet) s.add("Не показывать уведомление");
        if (r.vibration >= SladkiyVibration.FIRST_READY) s.add("Вибрация «" + SladkiyVibration.name(r.vibration) + "»");
        if (r.copy) s.add("Скопировать код");
        if (!r.reply.isEmpty()) s.add("Ответить «" + SladkiyChatTools.shorten(r.reply) + "»");
        if (r.forward != 0) s.add("Переслать: " + chatName(account, r.forward));
        if (!r.folder.isEmpty()) s.add("Сохранить файл в папку «" + r.folder + "»");
        if (r.read) s.add("Отметить прочитанным");
        return s.isEmpty() ? "Выбери, что сделать" : join(s, 20, "\n");
    }

    private static String join(ArrayList<String> parts, int max, String by) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.min(max, parts.size()); i++) s.append(i == 0 ? "" : by).append(parts.get(i));
        if (parts.size() > max) s.append(" и ещё ").append(parts.size() - max);
        return s.toString();
    }

    public static String time(int minutes) {
        return String.format(Locale.US, "%d:%02d", minutes / 60, minutes % 60);
    }

    public static String chatName(int account, long dialogId) {
        if (dialogId == UserConfig.getInstance(account).getClientUserId()) return "Избранное";
        if (!SladkiyExtras.unlocked && SladkiyExtras.isHidden(account, dialogId)) return "скрытый чат";
        String name = null;
        if (dialogId > 0) {
            TLRPC.User u = MessagesController.getInstance(account).getUser(dialogId);
            if (u != null) name = UserObject.getUserName(u);
        } else {
            TLRPC.Chat c = MessagesController.getInstance(account).getChat(-dialogId);
            if (c != null) name = c.title;
        }
        return name == null || name.trim().isEmpty() ? "чат" : name.trim();
    }

    /** «Сработало 5 раз, последний раз 12 мая в 14:20». */
    public static String history(Rule r) {
        int n = prefs().getInt("n_" + r.id, 0);
        if (n == 0) return "Ещё не срабатывало";
        return "Сработало " + SladkiyYear.number(n) + " " + SladkiyYear.plural(n, "раз", "раза", "раз") + ", последний: " + LocaleController.formatDateTime(prefs().getLong("t_" + r.id, 0) / 1000, true);
    }

    private static void fired(Rule r) {
        synchronized (SladkiyRules.class) {
            prefs().edit().putInt("n_" + r.id, prefs().getInt("n_" + r.id, 0) + 1).putLong("t_" + r.id, System.currentTimeMillis()).apply();
        }
    }

    // ===================== условия =====================

    private static final Pattern CODE_WORDS = Pattern.compile("(код|парол|подтвержд|code|passw|otp|verif|pin)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern CODE_DIGITS = Pattern.compile("(?<![\\d.,:/+№#-])(\\d{3}[ -]\\d{3}|\\d{4,8})(?![\\d.,:/-]*\\d)");

    /** Код из сообщения вида «Ваш код: 123-456». null — кода нет. */
    public static String code(String text) {
        if (text == null || text.length() > 600 || !CODE_WORDS.matcher(text).find()) return null;
        Matcher m = CODE_DIGITS.matcher(text);
        return m.find() ? m.group(1).replaceAll("[ -]", "") : null;
    }

    /** Слово ищем по началу: «срочн» найдёт и «срочно», и «срочная». */
    static boolean hasWord(String text, String word) {
        String t = simple(text), w = simple(word);
        for (int at = t.indexOf(w); at >= 0; at = t.indexOf(w, at + 1)) {
            if (at == 0 || !Character.isLetterOrDigit(t.charAt(at - 1)) || !Character.isLetterOrDigit(w.charAt(0))) return true;
        }
        return false;
    }

    private static String simple(String s) {
        return s.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    static boolean inTime(int from, int to, int now) {
        return from < to ? now >= from && now < to : now >= from || now < to;
    }

    private static boolean matches(int account, Rule r, long dialogId, int type, String text, boolean mention, boolean link, boolean isChannel) {
        if (!r.on || !r.hasAction() || r.owner != UserConfig.getInstance(account).getClientUserId()) return false;
        if (r.mode != 0 && r.mode != mode()) return false;
        if (r.hasTime()) {
            Calendar c = Calendar.getInstance();
            if (!inTime(r.from, r.to, c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE))) return false;
        }
        if ((r.who != 0 || !r.chats.isEmpty()) && !r.chats.contains(dialogId) && !inKind(account, r.who, dialogId, isChannel)) return false;
        if (r.type == LINK ? !link : r.type == CODE ? code(text) == null : r.type == MENTION ? !mention : r.type == TEXT ? type != TEXT || text.isEmpty() : r.type != ANY && r.type != type) return false;
        ArrayList<String> words = r.wordList();
        if (words.isEmpty()) return true;
        for (String w : words) if (hasWord(text, w)) return true;
        return false;
    }

    private static boolean inKind(int account, int who, long dialogId, boolean isChannel) {
        if (who == 0) return false;
        if (dialogId < 0) return (who & (isChannel ? MessagesController.DIALOG_FILTER_FLAG_CHANNELS : MessagesController.DIALOG_FILTER_FLAG_GROUPS)) != 0;
        TLRPC.User u = MessagesController.getInstance(account).getUser(dialogId);
        if (u != null && u.bot) return (who & MessagesController.DIALOG_FILTER_FLAG_BOTS) != 0;
        boolean contact = u != null && (u.contact || u.mutual_contact) || ContactsController.getInstance(account).contactsDict.containsKey(dialogId);
        return (who & (contact ? MessagesController.DIALOG_FILTER_FLAG_CONTACTS : MessagesController.DIALOG_FILTER_FLAG_NON_CONTACTS)) != 0;
    }

    private static boolean allowed(int account, long dialogId) {
        return dialogId != 0 && dialogId != TELEGRAM && dialogId != UserConfig.getInstance(account).getClientUserId() && !DialogObject.isEncryptedDialog(dialogId)
                && !SladkiyExtras.isHidden(account, dialogId) && !SladkiyFeatures.isChatLocked(account, dialogId);
    }

    private static int typeOf(TLRPC.Message m) {
        if (MessageObject.isVoiceMessage(m) || MessageObject.isRoundVideoMessage(m)) return VOICE;
        if (m.media instanceof TLRPC.TL_messageMediaPhoto) return PHOTO;
        if (m.media instanceof TLRPC.TL_messageMediaDocument) {
            if (MessageObject.isStickerMessage(m) || MessageObject.isAnimatedStickerMessage(m) || MessageObject.isGifMessage(m)) return STICKER;
            return MessageObject.isVideoMessage(m) ? VIDEO : FILE;
        }
        return TEXT;
    }

    private static boolean hasLink(TLRPC.Message m) {
        for (TLRPC.MessageEntity e : m.entities) {
            if (e instanceof TLRPC.TL_messageEntityUrl || e instanceof TLRPC.TL_messageEntityTextUrl) return true;
        }
        return m.media instanceof TLRPC.TL_messageMediaWebPage;
    }

    /** Спрашивает само уведомление: не показывать ли его. Работает и для пушей, где сообщения ещё нет целиком. */
    public static boolean quiet(int account, MessageObject message) {
        try {
            if (message == null || message.isStoryPush || message.isReactionPush || message.isStoryReactionPush || message.messageOwner == null || message.isOut()) return false;
            boolean any = false;
            for (Rule r : all()) any |= r.on && r.quiet;
            long dialogId = message.getDialogId();
            if (!any || !allowed(account, dialogId)) return false;
            TLRPC.Message m = message.messageOwner;
            String text = m.message == null || m.message.isEmpty() && message.isFcmMessage() ? String.valueOf(message.messageText) : m.message;
            int type = typeOf(m);
            for (Rule r : all()) {
                if (r.quiet && matches(account, r, dialogId, type, text, m.mentioned, hasLink(m), isChannel(account, message, dialogId))) return true;
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return false;
    }

    private static boolean isChannel(int account, MessageObject message, long dialogId) {
        return message.isFcmMessage() ? message.localChannel : isChannel(account, dialogId);
    }

    private static boolean isChannel(int account, long dialogId) {
        if (dialogId > 0) return false;
        TLRPC.Chat c = MessagesController.getInstance(account).getChat(-dialogId);
        return ChatObject.isChannel(c) && !c.megagroup;
    }

    // ===================== действия =====================

    private static final LinkedHashSet<String> seen = new LinkedHashSet<>();
    private static final HashMap<String, Long> replied = new HashMap<>();
    private static final ArrayList<Long> replies = new ArrayList<>(), forwards = new ArrayList<>();

    /** Новое сообщение с сервера. Одно и то же может прийти двумя путями, поэтому помним последние. */
    public static void onMessage(int account, TLRPC.Message m) {
        try {
            if (all().isEmpty() || m == null || m.out || m.id <= 0 || m instanceof TLRPC.TL_messageEmpty || m instanceof TLRPC.TL_messageService) return;
            long dialogId = MessageObject.getDialogId(m);
            if (!allowed(account, dialogId)) return;
            synchronized (seen) {
                if (!seen.add(account + "_" + dialogId + "_" + m.id)) return;
                if (seen.size() > 300) seen.remove(seen.iterator().next());
            }
            int type = typeOf(m);
            String text = m.message == null ? "" : m.message;
            boolean link = hasLink(m), channel = isChannel(account, dialogId);
            boolean fresh = Math.abs(ConnectionsManager.getInstance(account).getCurrentTime() - m.date) < FRESH;
            for (Rule r : all()) {
                if (!matches(account, r, dialogId, type, text, m.mentioned, link, channel)) continue;
                boolean done = r.quiet;
                if (r.copy && fresh) done |= copyCode(text);
                if (r.read) done |= read(account, dialogId, m);
                if (!r.folder.isEmpty()) done |= keepFile(account, m, r.folder);
                if (r.forward != 0) done |= forward(account, r, dialogId, m);
                if (!r.reply.isEmpty() && fresh) done |= reply(account, r, dialogId, m);
                if (fresh && (r.loud || r.show || r.vibration >= SladkiyVibration.FIRST_READY)) done |= signal(account, r, dialogId, m, type);
                if (done) fired(r);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static boolean copyCode(String text) {
        String code = code(text);
        if (code == null) return false;
        AndroidUtilities.runOnUIThread(() -> {
            try {
                ClipboardManager clipboard = (ClipboardManager) ApplicationLoader.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData data = ClipData.newPlainText("Код", code);
                if (Build.VERSION.SDK_INT >= 33) {
                    android.os.PersistableBundle extras = new android.os.PersistableBundle();
                    extras.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true); // Android не покажет код на экране
                    data.getDescription().setExtras(extras);
                }
                clipboard.setPrimaryClip(data);
                if (!ApplicationLoader.mainInterfacePaused) SladkiyFeatures.toast("Код скопирован");
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
        return true;
    }

    private static boolean read(int account, long dialogId, TLRPC.Message m) {
        AndroidUtilities.runOnUIThread(() -> MessagesController.getInstance(account).markDialogAsRead(dialogId, m.id, m.id, m.date, false, 0, 1, true, 0), 1500);
        return true;
    }

    /** Одноразовое и защищённое от копирования не пересылаем и не сохраняем. */
    private static boolean restricted(int account, long dialogId, TLRPC.Message m) {
        return m.noforwards || m.ttl != 0 || m.ttl_period != 0 || m.media != null && m.media.ttl_seconds != 0 || MessagesController.getInstance(account).isPeerNoForwards(dialogId);
    }

    private static boolean tooOften(ArrayList<Long> times, int max) {
        synchronized (times) {
            long now = System.currentTimeMillis();
            while (!times.isEmpty() && now - times.get(0) > 3600_000) times.remove(0);
            if (times.size() >= max) return true;
            times.add(now);
            return false;
        }
    }

    private static boolean forward(int account, Rule r, long dialogId, TLRPC.Message m) {
        if (r.forward == dialogId || restricted(account, dialogId, m) || tooOften(forwards, FORWARDS_PER_HOUR)) return false;
        AndroidUtilities.runOnUIThread(() -> {
            ArrayList<MessageObject> list = new ArrayList<>();
            list.add(new MessageObject(account, m, false, false));
            SendMessagesHelper.getInstance(account).sendMessage(list, r.forward, false, false, true, 0, 0);
        }, 500);
        return true;
    }

    private static boolean reply(int account, Rule r, long dialogId, TLRPC.Message m) {
        // в группах и каналах отвечаем, только если чат выбран сам по себе, ботам не отвечаем никогда
        if (dialogId < 0 && !r.chats.contains(dialogId) || m.post || m.via_bot_id != 0) return false;
        TLRPC.User from = MessagesController.getInstance(account).getUser(MessageObject.getFromChatId(m));
        if (from != null && (from.bot || from.support)) return false;
        if (NotificationsController.getInstance(account).sgOpened(dialogId) && !ApplicationLoader.mainInterfacePaused) return false;
        String key = r.id + "_" + dialogId;
        synchronized (replied) {
            Long last = replied.get(key);
            if (last != null && System.currentTimeMillis() - last < REPLY_PAUSE) return false;
            if (tooOften(replies, REPLIES_PER_HOUR)) return false;
            replied.put(key, System.currentTimeMillis());
        }
        AndroidUtilities.runOnUIThread(() -> SendMessagesHelper.getInstance(account).sendMessage(SendMessagesHelper.SendMessageParams.of(r.reply, dialogId)), 1500);
        return true;
    }

    private static boolean signal(int account, Rule r, long dialogId, TLRPC.Message m, int type) {
        boolean open = NotificationsController.getInstance(account).sgOpened(dialogId) && !ApplicationLoader.mainInterfacePaused;
        AndroidUtilities.runOnUIThread(() -> {
            if (r.vibration >= SladkiyVibration.FIRST_READY && (open || !r.loud && !r.show)) SladkiyVibration.playAlways(r.vibration);
            if (open || !r.loud && !r.show) return;
            Integer readMax = MessagesController.getInstance(account).dialogs_read_inbox_max.get(dialogId);
            if (readMax != null && readMax >= m.id) return; // уже прочитано на другом устройстве
            boolean muted = MessagesController.getInstance(account).isDialogMuted(dialogId, 0);
            if (!r.loud && !muted) return; // такое уведомление Telegram покажет сам
            post(account, r, dialogId, m, type);
        });
        return true;
    }

    private static void post(int account, Rule r, long dialogId, TLRPC.Message m, int type) {
        try {
            Context c = ApplicationLoader.applicationContext;
            NotificationManager manager = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            int pattern = r.vibration >= SladkiyVibration.FIRST_READY ? r.vibration : r.loud ? SladkiyVibration.FIRST_READY + 5 : SladkiyVibration.FIRST_READY + 1;
            long[] timings = SladkiyVibration.timings(pattern);
            // звук и вибрацию канал запоминает навсегда, поэтому у каждого рисунка свой канал
            String channel = (r.loud ? "sg_rule_loud_" : "sg_rule_") + java.util.Arrays.hashCode(timings);
            Uri sound = RingtoneManager.getDefaultUri(r.loud ? RingtoneManager.TYPE_RINGTONE : RingtoneManager.TYPE_NOTIFICATION);
            if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(channel) == null) {
                String name = (r.loud ? "Правила: громкий сигнал" : "Правила") + " · " + SladkiyVibration.name(pattern);
                NotificationChannel nc = new NotificationChannel(channel, name, NotificationManager.IMPORTANCE_HIGH);
                nc.setSound(sound, new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(r.loud ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION).build());
                nc.enableVibration(true);
                nc.setVibrationPattern(timings);
                manager.createNotificationChannel(nc);
            }
            boolean hide = AndroidUtilities.needShowPasscode() || SharedConfig.isWaitingForPasscodeEnter;
            String text = m.message != null && !m.message.isEmpty() ? m.message : TYPE_NAMES[type];
            Intent open = new Intent(c, LaunchActivity.class);
            open.setAction("com.tmessages.openchat" + dialogId);
            open.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (dialogId > 0) open.putExtra("userId", dialogId);
            else open.putExtra("chatId", -dialogId);
            open.putExtra("currentAccount", account);
            int id = 0x5a700000 ^ Long.hashCode(dialogId);
            NotificationCompat.Builder n = new NotificationCompat.Builder(c, channel)
                    .setSmallIcon(R.drawable.notification)
                    .setContentTitle(hide ? "SladkiyGram" : chatName(account, dialogId))
                    .setContentText(hide ? "Сработало правило" : text)
                    .setContentIntent(PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(r.loud ? NotificationCompat.CATEGORY_ALARM : NotificationCompat.CATEGORY_MESSAGE)
                    .setTimeoutAfter(6 * 3600_000L);
            if (!hide) n.setStyle(new NotificationCompat.BigTextStyle().bigText(text));
            if (Build.VERSION.SDK_INT < 26) n.setSound(sound, r.loud ? android.media.AudioManager.STREAM_ALARM : android.media.AudioManager.STREAM_NOTIFICATION).setVibrate(timings);
            manager.notify(id, n.build());
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    // ===================== файл в папку =====================

    private static class Pending {
        final String folder, name, mime;

        Pending(String folder, String name, String mime) {
            this.folder = folder;
            this.name = name;
            this.mime = mime;
        }
    }

    private static final HashMap<String, Pending> pending = new HashMap<>();
    private static final boolean[] watching = new boolean[UserConfig.MAX_ACCOUNT_COUNT];

    private static boolean keepFile(int account, TLRPC.Message m, String folder) {
        long dialogId = MessageObject.getDialogId(m);
        TLRPC.Document d = m.media == null ? null : m.media.document;
        TLRPC.Photo p = m.media == null ? null : m.media.photo;
        int type = typeOf(m);
        if (restricted(account, dialogId, m) || type == STICKER || type == VOICE || d == null && p == null || d != null && d.size > MAX_FILE) return false;
        AndroidUtilities.runOnUIThread(() -> {
            try {
                MessageObject message = new MessageObject(account, m, false, false);
                String name, mime;
                if (d != null) {
                    name = FileLoader.getDocumentFileName(d);
                    mime = d.mime_type == null || d.mime_type.isEmpty() ? "application/octet-stream" : d.mime_type;
                    if (name == null || name.isEmpty()) name = "file_" + m.date + (type == VIDEO ? ".mp4" : "");
                } else {
                    name = "photo_" + m.date + "_" + m.id + ".jpg";
                    mime = "image/jpeg";
                }
                Pending job = new Pending(folder, name, mime);
                java.io.File ready = FileLoader.getInstance(account).getPathToMessage(m);
                if (ready != null && ready.exists() && ready.length() > 0) {
                    store(ready, job);
                    return;
                }
                watch(account);
                synchronized (pending) {
                    pending.put(message.getFileName(), job);
                }
                if (d != null) {
                    FileLoader.getInstance(account).loadFile(d, message, FileLoader.PRIORITY_NORMAL, 0);
                } else {
                    TLRPC.PhotoSize size = FileLoader.getClosestPhotoSizeWithSize(p.sizes, AndroidUtilities.getPhotoSize());
                    FileLoader.getInstance(account).loadFile(ImageLocation.getForObject(size, p), message, null, FileLoader.PRIORITY_NORMAL, 0);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
        return true;
    }

    private static final NotificationCenter.NotificationCenterDelegate watcher = (id, account, args) -> {
        if (id != NotificationCenter.fileLoaded) return;
        Pending job;
        synchronized (pending) {
            job = pending.remove((String) args[0]);
        }
        if (job != null && args.length > 1 && args[1] instanceof java.io.File) store((java.io.File) args[1], job);
    };

    private static void watch(int account) {
        if (watching[account]) return;
        watching[account] = true;
        NotificationCenter.getInstance(account).addObserver(watcher, NotificationCenter.fileLoaded);
    }

    /** Загрузки/SladkiyGram/папка. */
    private static void store(java.io.File file, Pending job) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                String folder = folderName(job.folder);
                if (Build.VERSION.SDK_INT >= 29) {
                    android.content.ContentValues v = new android.content.ContentValues();
                    v.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, job.name);
                    v.put(android.provider.MediaStore.Downloads.MIME_TYPE, job.mime);
                    v.put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/SladkiyGram/" + folder);
                    android.content.ContentResolver resolver = ApplicationLoader.applicationContext.getContentResolver();
                    Uri uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    if (uri == null) return;
                    try (java.io.InputStream in = new java.io.FileInputStream(file); java.io.OutputStream out = resolver.openOutputStream(uri)) {
                        copy(in, out);
                    } catch (Exception e) {
                        resolver.delete(uri, null, null);
                        throw e;
                    }
                } else {
                    java.io.File dir = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "SladkiyGram/" + folder);
                    if (!dir.exists() && !dir.mkdirs()) return;
                    java.io.File to = new java.io.File(dir, folderName(job.name));
                    for (int n = 1; to.exists(); n++) to = new java.io.File(dir, n + "_" + folderName(job.name));
                    try (java.io.InputStream in = new java.io.FileInputStream(file); java.io.OutputStream out = new java.io.FileOutputStream(to)) {
                        copy(in, out);
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    private static void copy(java.io.InputStream in, java.io.OutputStream out) throws java.io.IOException {
        byte[] buffer = new byte[1 << 16];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
    }

    /** Имя папки не должно увести из «Загрузок». */
    static String folderName(String name) {
        String s = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("^[. ]+", "").trim();
        return s.isEmpty() ? "Разное" : s.length() > 80 ? s.substring(s.length() - 80).trim() : s;
    }
}

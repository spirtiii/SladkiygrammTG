package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.widget.Toast;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.LaunchActivity;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** SladkiyGram: скрытые чаты, статистика чата, сладкие звуки и шрифты. */
public class SladkiyExtras {

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", Context.MODE_PRIVATE);
    }

    private static void toast(String text) {
        AndroidUtilities.runOnUIThread(() -> {
            try {
                Toast.makeText(ApplicationLoader.applicationContext, text, Toast.LENGTH_LONG).show();
            } catch (Exception ignore) {
            }
        });
    }

    // ===================== встроенные команды =====================

    /** Команды самого SladkiyGram. @return true — команда выполнена, сообщение не отправлять. */
    public static boolean handleCommand(String text, long dialogId) {
        if (text == null) return false;
        String t = text.trim().toLowerCase();
        int account = UserConfig.selectedAccount;
        if (t.equals(".hide")) {
            hide(account, dialogId);
            toast("🙈 Чат скрыт. Открыть: Настройки → SladkiyGram → Скрытые чаты");
            return true;
        }
        if (t.equals(".stats")) {
            showStats(account, dialogId);
            return true;
        }
        return false;
    }

    // ===================== скрытые чаты =====================

    public static boolean unlocked;

    private static String key(int account) {
        return "hidden_" + account;
    }

    public static Set<String> hiddenSet(int account) {
        return new HashSet<>(prefs().getStringSet(key(account), java.util.Collections.emptySet()));
    }

    public static boolean isHidden(int account, long dialogId) {
        return SladkiyDouble.hides(account, dialogId) || prefs().getStringSet(key(account), java.util.Collections.emptySet()).contains(String.valueOf(dialogId));
    }

    public static void hide(int account, long dialogId) {
        Set<String> s = hiddenSet(account);
        s.add(String.valueOf(dialogId));
        prefs().edit().putStringSet(key(account), s).apply();
        unlocked = false;
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload));
    }

    public static void unhide(int account, long dialogId) {
        Set<String> s = hiddenSet(account);
        s.remove(String.valueOf(dialogId));
        prefs().edit().putStringSet(key(account), s).apply();
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
    }

    /** Убрать скрытые чаты из списка (если тайник не открыт). */
    public static ArrayList<TLRPC.Dialog> filter(int account, ArrayList<TLRPC.Dialog> list, boolean main) {
        if (list != null && SladkiyDouble.second()) list = SladkiyDouble.visible(account, list, main);
        if (unlocked || list == null || list.isEmpty()) return list;
        Set<String> s = prefs().getStringSet(key(account), null);
        if (s == null || s.isEmpty()) return list;
        ArrayList<TLRPC.Dialog> out = null;
        for (int i = 0; i < list.size(); i++) {
            TLRPC.Dialog d = list.get(i);
            if (d != null && s.contains(String.valueOf(d.id))) {
                if (out == null) {
                    out = new ArrayList<>(list.size() - 1);
                    out.addAll(list.subList(0, i));
                }
            } else if (out != null) out.add(d);
        }
        return out == null ? list : out;
    }

    public static boolean hasPin() {
        return prefs().contains("pin");
    }

    private static String hash(String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(("sladkiy:" + pin).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return pin;
        }
    }

    public static void setPin(String pin) {
        prefs().edit().putString("pin", hash(pin)).apply();
    }

    public static boolean checkPin(String pin) {
        return hash(pin).equals(prefs().getString("pin", ""));
    }

    // ===================== статистика чата =====================

    public static void showStats(int account, long dialogId) {
        toast("📊 Считаю статистику…");
        MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            int total = 0, mine = 0, words = 0, firstDate = 0;
            int[] hours = new int[24];
            HashMap<String, Integer> emojis = new HashMap<>();
            SQLiteCursor cursor = null;
            try {
                cursor = storage.getDatabase().queryFinalized("SELECT data, out, date FROM messages_v2 WHERE uid = " + dialogId + " ORDER BY date DESC LIMIT 50000");
                Calendar cal = Calendar.getInstance();
                while (cursor.next()) {
                    NativeByteBuffer data = cursor.byteBufferValue(0);
                    boolean out = cursor.intValue(1) == 1;
                    int date = cursor.intValue(2);
                    String text = null;
                    if (data != null) {
                        TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                        data.reuse();
                        if (m == null || m instanceof TLRPC.TL_messageService || m instanceof TLRPC.TL_messageEmpty) continue;
                        text = m.message;
                    }
                    total++;
                    if (out) mine++;
                    if (date > 0) {
                        if (firstDate == 0 || date < firstDate) firstDate = date;
                        cal.setTimeInMillis(date * 1000L);
                        hours[cal.get(Calendar.HOUR_OF_DAY)]++;
                    }
                    if (text != null && !text.isEmpty()) {
                        words += text.trim().isEmpty() ? 0 : text.trim().split("\\s+").length;
                        countEmoji(text, emojis);
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
            final String report = buildReport(account, dialogId, total, mine, words, firstDate, hours, emojis);
            AndroidUtilities.runOnUIThread(() -> showReport(account, dialogId, report));
        });
    }

    private static void countEmoji(String text, HashMap<String, Integer> emojis) {
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            int len = Character.charCount(cp);
            if (cp >= 0x1F300 && cp <= 0x1FAFF || cp >= 0x2600 && cp <= 0x27BF) {
                String e = new String(Character.toChars(cp));
                Integer n = emojis.get(e);
                emojis.put(e, n == null ? 1 : n + 1);
            }
            i += len;
        }
    }

    private static String buildReport(int account, long dialogId, int total, int mine, int words, int firstDate,
                                      int[] hours, HashMap<String, Integer> emojis) {
        String name;
        if (dialogId > 0) {
            TLRPC.User u = MessagesController.getInstance(account).getUser(dialogId);
            name = u == null ? "чат" : UserObject.getUserName(u);
        } else {
            TLRPC.Chat c = MessagesController.getInstance(account).getChat(-dialogId);
            name = c == null ? "чат" : c.title;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("📊 Статистика чата «").append(name).append("»\n\n");
        if (total == 0) {
            sb.append("В памяти телефона пока нет сообщений этого чата. Пролистай переписку вверх и попробуй снова.");
            return sb.toString();
        }
        sb.append("💬 Сообщений: ").append(total).append("\n");
        int pct = Math.round(mine * 100f / total);
        sb.append("🙋 Моих: ").append(mine).append(" (").append(pct).append("%)\n");
        sb.append("👥 Остальных: ").append(total - mine).append(" (").append(100 - pct).append("%)\n");
        sb.append("📝 Слов: ").append(words).append("\n");
        int best = 0;
        for (int h = 1; h < 24; h++) if (hours[h] > hours[best]) best = h;
        sb.append("🕒 Чаще всего пишете в ").append(best).append(":00–").append((best + 1) % 24).append(":00\n");
        if (!emojis.isEmpty()) {
            ArrayList<Map.Entry<String, Integer>> list = new ArrayList<>(emojis.entrySet());
            java.util.Collections.sort(list, (a, b) -> b.getValue() - a.getValue());
            sb.append("😍 Любимые эмодзи: ");
            for (int k = 0; k < Math.min(5, list.size()); k++) {
                sb.append(list.get(k).getKey()).append("×").append(list.get(k).getValue()).append(" ");
            }
            sb.append("\n");
        }
        if (firstDate > 0) {
            sb.append("📅 Самое старое сообщение в памяти: ")
                    .append(LocaleController.getInstance().getFormatterYear().format(firstDate * 1000L)).append("\n");
        }
        sb.append("\nСчитано в SladkiyGram 🍬");
        return sb.toString();
    }

    private static void showReport(int account, long dialogId, String report) {
        BaseFragment f = LaunchActivity.getLastFragment();
        if (f == null || f.getParentActivity() == null) {
            toast(report);
            return;
        }
        f.showDialog(new AlertDialog.Builder(f.getParentActivity())
                .setTitle("Статистика 📊")
                .setMessage(report)
                .setPositiveButton("Отправить в чат", (d, w) ->
                        SendMessagesHelper.getInstance(account).sendMessage(SendMessagesHelper.SendMessageParams.of(report, dialogId)))
                .setNegativeButton("Закрыть", null)
                .create());
    }

    // ===================== звуки =====================
    // Уведомления: github.com/akx/Notifications (CC0 / CC BY 3.0). Звуки в чате: github.com/romainsimon/uisfx (CC0).

    public static final String[] MODES = {"Выключены", "Telegram", "SladkiyGram"};
    public static final String[] TONE_NAMES = {"Вежливый", "Стекло", "Аккорд", "Спокойный", "Облако", "Кото", "Блеск",
            "Свист", "Как дела", "Сонар", "Тук-тук"};
    private static final int[] TONES = {R.raw.sg_n_polite, R.raw.sg_n_glass, R.raw.sg_n_chord, R.raw.sg_n_calm, R.raw.sg_n_cloud,
            R.raw.sg_n_koto, R.raw.sg_n_glisten, R.raw.sg_n_whistle, R.raw.sg_n_wahsup, R.raw.sg_n_sonar, R.raw.sg_n_taptap};
    public static final String[] PACK_NAMES = {"Мягкий", "Минимал", "Стекло", "Природный", "Резиновый", "Мечта"};
    private static final int[] PACK_IN = {R.raw.sg_c_soft_in, R.raw.sg_c_minimal_in, R.raw.sg_c_glass_in,
            R.raw.sg_c_organic_in, R.raw.sg_c_rubber_in, R.raw.sg_c_dreamy_in};
    private static final int[] PACK_OUT = {R.raw.sg_c_soft_out, R.raw.sg_c_minimal_out, R.raw.sg_c_glass_out,
            R.raw.sg_c_organic_out, R.raw.sg_c_rubber_out, R.raw.sg_c_dreamy_out};

    private static int index(String key, int length) {
        int value = prefs().getInt(key, 0);
        return value >= 0 && value < length ? value : 0;
    }

    public static int tone() {
        return index("tone", TONES.length);
    }

    public static int chatPack() {
        return index("chatPack", PACK_IN.length);
    }

    public static int soundMode() {
        int mode = prefs().getInt("soundMode", prefs().getInt("sound", 0) > 0 ? 2 : 1);
        return mode >= 0 && mode < MODES.length ? mode : 1;
    }

    /** Звук в открытом чате. */
    public static int chatSound(boolean sent) {
        if (soundMode() != 2) return sent ? R.raw.sound_out : R.raw.sound_in;
        return (sent ? PACK_OUT : PACK_IN)[chatPack()];
    }

    /** Звук уведомления. Настройки отдельных чатов (custom) не трогаем, на сервер путь не уходит. */
    public static String notificationSound(String original, boolean custom) {
        int mode = soundMode();
        if (mode == 0) return "NoSound";
        if (custom || "NoSound".equalsIgnoreCase(original)) return original;
        String own = "android.resource://" + ApplicationLoader.applicationContext.getPackageName() + "/";
        if (mode == 2) {
            return own + "raw/" + ApplicationLoader.applicationContext.getResources().getResourceEntryName(TONES[tone()]);
        }
        // старые версии записывали свой звук прямо в настройки уведомлений
        return original != null && original.startsWith(own) ? "Default" : original;
    }

    public static void setTone(int index) {
        prefs().edit().putInt("tone", index).apply();
        applySounds();
    }

    public static void setChatPack(int index) {
        prefs().edit().putInt("chatPack", index).apply();
        applySounds();
    }

    public static void setSoundMode(int mode) {
        prefs().edit().putInt("soundMode", mode).apply();
        applySounds();
    }

    private static void applySounds() {
        int[] types = {NotificationsController.TYPE_PRIVATE, NotificationsController.TYPE_GROUP, NotificationsController.TYPE_CHANNEL};
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) continue;
            NotificationsController controller = NotificationsController.getInstance(a);
            controller.resetSladkiySounds();
            for (int type : types) controller.deleteNotificationChannelGlobal(type);
            NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.notificationsSettingsUpdated);
        }
    }

    private static android.media.MediaPlayer preview;

    public static void previewTone(int index) {
        play(TONES[index], 0);
    }

    /** Сначала звук отправки, потом звук ответа. */
    public static void previewPack(int index) {
        play(PACK_OUT[index], PACK_IN[index]);
    }

    public static void stopPreview() {
        if (preview != null) {
            preview.release();
            preview = null;
        }
    }

    private static void play(int first, int next) {
        try {
            stopPreview();
            android.media.MediaPlayer player = android.media.MediaPlayer.create(ApplicationLoader.applicationContext, first);
            preview = player;
            if (player == null) return;
            player.setOnCompletionListener(mp -> {
                if (mp != preview) return;
                stopPreview();
                if (next != 0) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (preview == null) play(next, 0);
                    }, 250);
                }
            });
            player.start();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    // ===================== пузыри =====================

    public static final String[] BUBBLE_ALPHA_NAMES = {"100%", "90%", "80%", "70%", "60%"};
    static final int[] BUBBLE_ALPHAS = {255, 230, 204, 178, 153};
    public static final String[] RADIUS_NAMES = {"Квадратные (4)", "Чуть скруглённые (10)", "Обычные (17)", "Круглые (24)", "Очень круглые (30)"};
    static final int[] RADII = {4, 10, 17, 24, 30};
    private static int bubbleAlphaCache = -1;

    public static int bubbleAlpha() {
        if (bubbleAlphaCache < 0) {
            if (ApplicationLoader.applicationContext == null) return 255;
            bubbleAlphaCache = BUBBLE_ALPHAS[Math.max(0, Math.min(BUBBLE_ALPHAS.length - 1, prefs().getInt("bubbleAlpha", 0)))];
        }
        return bubbleAlphaCache;
    }

    public static int bubbleAlphaIndex() {
        return prefs().getInt("bubbleAlpha", 0);
    }

    public static void setBubbleAlpha(int index) {
        prefs().edit().putInt("bubbleAlpha", index).apply();
        bubbleAlphaCache = -1;
    }

    public static String radiusName() {
        for (int i = 0; i < RADII.length; i++) if (RADII[i] == SharedConfig.bubbleRadius) return RADIUS_NAMES[i];
        return SharedConfig.bubbleRadius + "";
    }

    public static void setRadius(int index) {
        SharedConfig.bubbleRadius = RADII[index];
        MessagesController.getGlobalMainSettings().edit().putInt("bubbleRadius", SharedConfig.bubbleRadius).apply();
    }

    // ===================== шрифт сообщений =====================

    public static final String[] FONT_NAMES = {"Стандартный", "Узкий", "С засечками", "Моноширинный", "Рукописный", "Комикс"};
    private static final String[] FONT_FAMILIES = {null, "sans-serif-condensed", "serif", "monospace", "cursive", "casual"};

    public static int currentFont() {
        return prefs().getInt("font", 0);
    }

    public static Typeface messageTypeface() {
        if (ApplicationLoader.applicationContext == null) return null;
        int i = currentFont();
        if (i <= 0 || i >= FONT_FAMILIES.length) return null;
        return Typeface.create(FONT_FAMILIES[i], Typeface.NORMAL);
    }

    public static void setFont(int index) {
        prefs().edit().putInt("font", index).apply();
        if (Theme.chat_msgTextPaint != null) {
            Theme.chat_msgTextPaint.setTypeface(messageTypeface());
        }
    }
}

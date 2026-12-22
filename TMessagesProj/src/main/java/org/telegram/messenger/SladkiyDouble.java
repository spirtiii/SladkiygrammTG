package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.tgnet.TLRPC;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.SladkiySplitActivity;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * SladkiyGram: двойное дно. Кроме обычного кода-пароля Telegram есть второй: по нему видны только выбранные чаты,
 * остальных будто нет — ни в списке, ни в поиске, ни в уведомлениях, ни в контактах.
 * Какой код ввели последним, помнится и после перезапуска. Настройки в резервную копию нарочно не попадают.
 */
public final class SladkiyDouble {

    private static final String KEY_HASH = "hash", KEY_SALT = "salt", KEY_TYPE = "type", KEY_OPEN = "open", KEY_FINGER = "finger";

    private static volatile Boolean open;
    private static final HashMap<String, Set<Long>> chosen = new HashMap<>();
    /** Есть ли с этим человеком переписка: чтобы не спрашивать базу дважды. */
    private static final HashMap<String, Boolean> known = new HashMap<>();
    private static final IdentityHashMap<Object, Object> contacts = new IdentityHashMap<>();

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_double", Context.MODE_PRIVATE);
    }

    // ===================== код =====================

    private static String hash(String code, String salt) {
        byte[] b = (salt + code + salt).getBytes(StandardCharsets.UTF_8);
        return Utilities.bytesToHex(Utilities.computeSHA256(b, 0, b.length));
    }

    public static boolean hasCode() {
        return prefs().contains(KEY_HASH);
    }

    /** Второй код работает: есть первый, и они одного вида (четыре цифры или пароль), иначе второй не ввести. */
    public static boolean ready() {
        return !SharedConfig.passcodeHash.isEmpty() && hasCode() && prefs().getInt(KEY_TYPE, 0) == SharedConfig.passcodeType;
    }

    private static boolean matches(String code) {
        return ready() && hash(code, prefs().getString(KEY_SALT, "")).equals(prefs().getString(KEY_HASH, null));
    }

    public static void setCode(String code) {
        byte[] salt = new byte[16];
        Utilities.random.nextBytes(salt);
        String s = Utilities.bytesToHex(salt);
        prefs().edit().putString(KEY_SALT, s).putString(KEY_HASH, hash(code, s)).putInt(KEY_TYPE, SharedConfig.passcodeType).commit();
    }

    public static void removeCode() {
        prefs().edit().remove(KEY_HASH).remove(KEY_SALT).remove(KEY_TYPE).apply();
    }

    /** Основной код задали или сменили, значит открыто всё. Если он совпал со вторым, второй больше не нужен. */
    public static void mainChanged(String code) {
        open = false;
        prefs().edit().putBoolean(KEY_OPEN, false).apply();
        if (matches(code)) removeCode();
    }

    /** Код для настроек: у каждого «дна» свой. */
    public static boolean check(String code) {
        return second() ? matches(code) : SharedConfig.checkPasscode(code);
    }

    /** Экран блокировки: подошёл ли код. Заодно решает, что показать. */
    public static boolean unlock(String code) {
        boolean main = SharedConfig.checkPasscode(code);
        if (!main && !matches(code)) return false;
        enter(!main);
        return true;
    }

    /** Отпечаток открывает только выбранные чаты. По умолчанию — всё. */
    public static boolean fingerSecond() {
        return prefs().getBoolean(KEY_FINGER, false);
    }

    public static void setFingerSecond(boolean on) {
        prefs().edit().putBoolean(KEY_FINGER, on).apply();
    }

    public static void unlockByFinger() {
        enter(ready() && fingerSecond());
    }

    // ===================== что видно =====================

    /** Сейчас открыто по второму коду. */
    public static boolean second() {
        Boolean o = open;
        if (o == null) open = o = prefs().getBoolean(KEY_OPEN, false);
        return o && !SharedConfig.passcodeHash.isEmpty();
    }

    public static void enter(boolean on) {
        boolean was = second();
        open = on;
        prefs().edit().putBoolean(KEY_OPEN, on).commit();
        if (was == on) return;
        synchronized (known) {
            known.clear();
        }
        contacts.clear();
        SladkiyExtras.unlocked = false;
        if (on) MediaController.getInstance().cleanupPlayer(true, true);
        SladkiySplitActivity.sgClose();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) continue;
            if (on) loadArchive(a);
            MessagesStorage.getInstance(a).loadUnreadMessages(); // уведомления и счётчики собираются заново
            NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.dialogsNeedReload);
        }
        LaunchActivity activity = LaunchActivity.instance;
        if (activity == null) return;
        int account = UserConfig.selectedAccount;
        if (hidesAccount(account)) {
            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                if (UserConfig.getInstance(a).isClientActivated() && !hidesAccount(a)) {
                    account = a;
                    break;
                }
            }
        }
        activity.sgReopen(account);
    }

    /** По человеку, а не по месту: после выхода на то же место может встать другой аккаунт. */
    private static String key(int account) {
        return "chats_" + UserConfig.getInstance(account).getClientUserId();
    }

    /** Чаты, которые видны по второму коду. */
    public static Set<Long> chats(int account) {
        String key = key(account);
        synchronized (chosen) {
            Set<Long> set = chosen.get(key);
            if (set == null) {
                HashSet<Long> read = new HashSet<>();
                for (String s : prefs().getStringSet(key, Collections.emptySet())) {
                    try {
                        read.add(Long.parseLong(s));
                    } catch (Exception ignore) {
                    }
                }
                chosen.put(key, set = Collections.unmodifiableSet(read));
            }
            return set;
        }
    }

    public static void setChats(int account, Iterable<Long> ids) {
        HashSet<Long> set = new HashSet<>();
        HashSet<String> save = new HashSet<>();
        for (long id : ids) {
            set.add(id);
            save.add(String.valueOf(id));
        }
        synchronized (chosen) {
            chosen.put(key(account), Collections.unmodifiableSet(set));
        }
        contacts.clear();
        prefs().edit().putStringSet(key(account), save).apply();
    }

    /** Чат не выбран, показывать его нельзя. */
    public static boolean hides(int account, long did) {
        return second() && !chats(account).contains(did);
    }

    /** Аккаунт, из которого ничего не выбрано, не виден вовсе. */
    public static boolean hidesAccount(int account) {
        return second() && chats(account).isEmpty();
    }

    /**
     * Чат есть, но он спрятан. Незнакомые из общего поиска сюда не попадают, их открыть можно.
     * Только главный поток: может спросить базу.
     */
    public static boolean secret(int account, long did) {
        if (did == 0 || !hides(account, did)) return false;
        if (MessagesController.getInstance(account).dialogs_dict.get(did) != null) return true;
        if (did > 0 && ContactsController.getInstance(account).contactsDict.get(did) != null) return true;
        if (DialogObject.isEncryptedDialog(did)) return true;
        String key = account + "_" + did;
        synchronized (known) {
            Boolean k = known.get(key);
            if (k == null) known.put(key, k = MessagesStorage.getInstance(account).containsLocalDialog(did));
            return k;
        }
    }

    /** Можно ли открыть чат. Новый, начатый при втором коде, сразу становится видимым. */
    public static boolean open(int account, long did) {
        if (did == 0 || !hides(account, did)) return true;
        if (secret(account, did)) return false;
        HashSet<Long> more = new HashSet<>(chats(account));
        more.add(did);
        setChats(account, more);
        return true;
    }

    // ===================== списки =====================

    /** Выбранный чат может лежать в архиве, а его Telegram грузит, только когда туда заходят. */
    public static void loadArchive(int account) {
        if (second()) MessagesController.getInstance(account).loadDialogs(1, 0, 100, true);
    }

    /** Список чатов. В главный добавляются выбранные из архива: самой папки «Архив» не видно. */
    static ArrayList<TLRPC.Dialog> visible(int account, ArrayList<TLRPC.Dialog> list, boolean main) {
        Set<Long> set = chats(account);
        ArrayList<TLRPC.Dialog> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            TLRPC.Dialog d = list.get(i);
            if (d != null && set.contains(d.id)) out.add(d);
        }
        if (!main) return out;
        ArrayList<TLRPC.Dialog> archive = MessagesController.getInstance(account).getDialogs(1);
        for (int i = 0; i < archive.size(); i++) {
            TLRPC.Dialog d = archive.get(i);
            if (d == null || !set.contains(d.id) || out.contains(d)) continue;
            int at = 0;
            while (at < out.size() && (out.get(at).pinned || out.get(at).last_message_date > d.last_message_date)) at++;
            out.add(at, d);
        }
        return out;
    }

    public static ArrayList<TLRPC.TL_contact> contacts(int account, ArrayList<TLRPC.TL_contact> list) {
        if (!second() || list == null) return list;
        Set<Long> set = chats(account);
        ArrayList<TLRPC.TL_contact> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) if (set.contains(list.get(i).user_id)) out.add(list.get(i));
        return out;
    }

    /** Контакты по буквам. Готовый ответ запоминаем: список спрашивает его на каждую строку. */
    @SuppressWarnings("unchecked")
    public static HashMap<String, ArrayList<TLRPC.TL_contact>> sections(int account, HashMap<String, ArrayList<TLRPC.TL_contact>> all) {
        if (!second()) return all;
        Object ready = contacts.get(all);
        if (ready == null) {
            HashMap<String, ArrayList<TLRPC.TL_contact>> out = new HashMap<>();
            for (String letter : all.keySet()) {
                ArrayList<TLRPC.TL_contact> left = contacts(account, all.get(letter));
                if (!left.isEmpty()) out.put(letter, left);
            }
            contacts.put(all, ready = out);
        }
        return (HashMap<String, ArrayList<TLRPC.TL_contact>>) ready;
    }

    @SuppressWarnings("unchecked")
    public static ArrayList<String> letters(int account, HashMap<String, ArrayList<TLRPC.TL_contact>> all, ArrayList<String> letters) {
        if (!second()) return letters;
        Object ready = contacts.get(letters);
        if (ready == null) {
            ArrayList<String> out = new ArrayList<>(letters);
            out.retainAll(sections(account, all).keySet());
            contacts.put(letters, ready = out);
        }
        return (ArrayList<String>) ready;
    }

    /** Частые собеседники над поиском. */
    public static ArrayList<TLRPC.TL_topPeer> hints(int account, ArrayList<TLRPC.TL_topPeer> list) {
        if (!second()) return list;
        ArrayList<TLRPC.TL_topPeer> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) if (!hides(account, DialogObject.getPeerDialogId(list.get(i).peer))) out.add(list.get(i));
        return out;
    }

    /** Убрать спрятанные сообщения из списка. Сам список не трогаем, если прятать нечего. */
    public static ArrayList<MessageObject> messages(int account, ArrayList<MessageObject> list) {
        if (!second() || list == null || list.isEmpty()) return list;
        ArrayList<MessageObject> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            MessageObject m = list.get(i);
            if (m != null && !hides(account, m.getDialogId())) out.add(m);
        }
        return out;
    }

    /** Результаты поиска по базе: два списка, которые идут рядом. */
    static void results(int account, ArrayList<Object> objects, ArrayList<CharSequence> names) {
        if (!second()) return;
        for (int i = objects.size() - 1; i >= 0; i--) {
            Object o = objects.get(i);
            long did = o instanceof TLRPC.User ? ((TLRPC.User) o).id : o instanceof TLRPC.Chat ? -((TLRPC.Chat) o).id
                    : o instanceof TLRPC.EncryptedChat ? DialogObject.makeEncryptedDialogId(((TLRPC.EncryptedChat) o).id) : 0;
            if (did == 0 || !hides(account, did)) continue;
            objects.remove(i);
            if (i < names.size()) names.remove(i);
        }
    }

    private SladkiyDouble() {
    }
}

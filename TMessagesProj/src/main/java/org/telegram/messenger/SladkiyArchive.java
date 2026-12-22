package org.telegram.messenger;

import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** SladkiyGram: все сохранённые удалённые и изменённые сообщения. Сами сообщения лежат в базе Telegram, у нас только их номера. */
public class SladkiyArchive {

    public static class Row {
        public final TLRPC.Message message;
        public final long dialogId;
        private final int account;
        private String haystack;
        private MessageObject object;

        private Row(int account, long dialogId, TLRPC.Message message) {
            this.account = account;
            this.dialogId = dialogId;
            this.message = message;
        }

        /** Создаётся только для строк, которые попали на экран. */
        public MessageObject object() {
            if (object == null) object = new MessageObject(account, message, false, false);
            return object;
        }

        public boolean matches(String query) {
            if (TextUtils.isEmpty(query)) return true;
            if (haystack == null) {
                String was = SladkiyEdits.saved(account, message);
                haystack = (message.message + "\n" + (was == null ? "" : was) + "\n" + name(account, dialogId) + "\n"
                        + name(account, MessageObject.getFromChatId(message))).toLowerCase(Locale.ROOT);
            }
            return haystack.contains(query);
        }
    }

    public static class Result {
        public final ArrayList<Row> deleted = new ArrayList<>(), edited = new ArrayList<>();
    }

    private static String name(int account, long did) {
        if (did == 0) return "";
        if (did > 0) {
            TLRPC.User user = MessagesController.getInstance(account).getUser(did);
            return user == null ? "" : ContactsController.formatName(user.first_name, user.last_name);
        }
        TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-did);
        return chat == null || chat.title == null ? "" : chat.title;
    }

    /** Ответ приходит в главном потоке. Скрытые чаты и чаты под PIN не показываем, пока они закрыты. */
    public static void load(int account, Utilities.Callback<Result> done) {
        Set<String> deleted = SladkiyConfig.deletedKeys();
        Map<String, String> edits = SladkiyEdits.all();
        MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            Result result = new Result();
            ArrayList<Long> users = new ArrayList<>(), chats = new ArrayList<>();
            ArrayList<TLRPC.User> loadedUsers = new ArrayList<>();
            ArrayList<TLRPC.Chat> loadedChats = new ArrayList<>();
            try {
                read(account, storage, deleted, null, result.deleted, users, chats);
                read(account, storage, edits.keySet(), edits, result.edited, users, chats);
                if (!users.isEmpty()) storage.getUsersInternal(users, loadedUsers);
                if (!chats.isEmpty()) storage.getChatsInternal(TextUtils.join(",", chats), loadedChats);
            } catch (Exception e) {
                FileLog.e(e);
            }
            Collections.sort(result.deleted, (a, b) -> Integer.compare(b.message.date, a.message.date));
            Collections.sort(result.edited, (a, b) -> Integer.compare(b.message.date, a.message.date));
            AndroidUtilities.runOnUIThread(() -> {
                MessagesController.getInstance(account).putUsers(loadedUsers, true);
                MessagesController.getInstance(account).putChats(loadedChats, true);
                done.run(result);
            });
        });
    }

    /** Ключ: аккаунт_чат_номер. Чат 0 — личные и обычные группы: там номера сообщений общие на весь аккаунт. */
    private static void read(int account, MessagesStorage storage, Set<String> keys, Map<String, String> old,
                             ArrayList<Row> out, ArrayList<Long> users, ArrayList<Long> chats) throws Exception {
        HashMap<Long, ArrayList<Integer>> byDialog = new HashMap<>();
        for (String key : keys) {
            String[] p = key.split("_");
            if (p.length != 3 || !p[0].equals(String.valueOf(account))) continue;
            try {
                long did = Long.parseLong(p[1]);
                ArrayList<Integer> ids = byDialog.get(did);
                if (ids == null) byDialog.put(did, ids = new ArrayList<>());
                ids.add(Integer.parseInt(p[2]));
            } catch (NumberFormatException ignore) {
            }
        }
        long self = UserConfig.getInstance(account).getClientUserId();
        for (Map.Entry<Long, ArrayList<Integer>> e : byDialog.entrySet()) {
            long did = e.getKey();
            ArrayList<Integer> ids = e.getValue();
            for (int from = 0; from < ids.size(); from += 400) {
                String in = TextUtils.join(",", ids.subList(from, Math.min(ids.size(), from + 400)));
                SQLiteCursor cursor = storage.getDatabase().queryFinalized("SELECT uid, mid, data FROM messages_v2 WHERE mid IN(" + in + ") AND "
                        + (did == 0 ? "is_channel = 0" : "uid = " + did));
                try {
                    while (cursor.next()) {
                        long uid = cursor.longValue(0);
                        NativeByteBuffer data = cursor.byteBufferValue(2);
                        if (data == null) continue;
                        TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                        if (m != null) m.readAttachPath(data, self);
                        data.reuse();
                        if (m == null || m instanceof TLRPC.TL_messageService || closed(account, uid)) continue;
                        if (m.media != null && m.media.ttl_seconds != 0) continue; // исчезающие и одноразовые не собираем
                        m.id = cursor.intValue(1);
                        m.dialog_id = uid;
                        if (old != null) {
                            String was = old.get(account + "_" + did + "_" + m.id);
                            if (was == null || was.equals(m.message)) continue;
                            m.message = was; // в этом списке показываем, что было до правки
                            m.entities.clear();
                        }
                        MessagesStorage.addUsersAndChatsFromMessage(m, users, chats, null);
                        if (uid > 0 && !users.contains(uid)) users.add(uid);
                        if (uid < 0 && !chats.contains(-uid)) chats.add(-uid);
                        out.add(new Row(account, uid, m));
                    }
                } finally {
                    cursor.dispose();
                }
            }
        }
    }

    private static boolean closed(int account, long did) {
        return SladkiyDouble.hides(account, did) || !SladkiyExtras.unlocked && SladkiyExtras.isHidden(account, did) || SladkiyFeatures.needsUnlock(account, did);
    }
}

package org.telegram.messenger;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * SladkiyGram: хуки плагинов exteraGram (.plugin) — запросы к серверу, обновления и отправка сообщений.
 * Python-сторона (base_plugin.add_hook) сообщает, какие имена ей интересны, чтобы не дёргать Python на каждый запрос.
 */
public class SladkiyPluginHooks {

    /** Точные имена: TL_messages_sendMessage → кол-во подписчиков. */
    private static volatile HashMap<String, Boolean> exact = new HashMap<>();
    /** Подстроки (match_substring=True). */
    private static volatile String[] substrings = new String[0];
    /** Есть ли включённые плагины с on_send_message_hook. */
    public static volatile boolean sendHooks;

    /** Вызывается из Python: строки "имя\t1" (1 — подстрока). */
    public static void setHooks(String spec, boolean send) {
        HashMap<String, Boolean> e = new HashMap<>();
        ArrayList<String> s = new ArrayList<>();
        if (spec != null && !spec.isEmpty()) {
            for (String line : spec.split("\n")) {
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                String name = line.substring(0, tab);
                if (line.endsWith("1")) s.add(name); else e.put(name, Boolean.TRUE);
            }
        }
        exact = e;
        substrings = s.toArray(new String[0]);
        sendHooks = send;
    }

    public static boolean wants(String name) {
        if (name == null) return false;
        if (exact.containsKey(name)) return true;
        for (String s : substrings) {
            if (name.contains(s)) return true;
        }
        return false;
    }

    public static boolean any() {
        return !exact.isEmpty() || substrings.length > 0;
    }

    public static String nameOf(Object o) {
        return o == null ? "" : o.getClass().getSimpleName();
    }

    private static Object call(String fn, Object... args) {
        SladkiyPython.Engine eng = SladkiyPython.engine;
        if (eng == null || SladkiyPluginGuard.active()) return null;
        try {
            return eng.call(fn, args);
        } catch (Throwable t) {
            FileLog.e(t);
            return null;
        }
    }

    /** Перед отправкой запроса. @return тот же/новый запрос или null — отменить. */
    public static TLObject preRequest(int account, TLObject request) {
        if (request == null || !any()) return request;
        String name = nameOf(request);
        if (!wants(name)) return request;
        Object r = call("pre_request", name, account, request);
        if (r == Boolean.FALSE) return null;
        if (r instanceof TLObject) return (TLObject) r;
        return request;
    }

    /** Ответ на запрос. [ответ, ошибка] */
    public static Object[] postRequest(int account, TLObject request, TLObject response, TLRPC.TL_error error) {
        Object[] out = {response, error};
        if (request == null || !any()) return out;
        String name = nameOf(request);
        if (!wants(name)) return out;
        Object r = call("post_request", name, account, response, error);
        if (r instanceof Object[] && ((Object[]) r).length == 2) {
            Object[] a = (Object[]) r;
            out[0] = a[0] instanceof TLObject ? a[0] : null;
            out[1] = a[1] instanceof TLRPC.TL_error ? a[1] : null;
        }
        return out;
    }

    /** Одно обновление. @return тот же/новый объект или null — пропустить. */
    public static TLRPC.Update onUpdate(int account, TLRPC.Update update) {
        if (update == null || !any()) return update;
        String name = nameOf(update);
        if (!wants(name)) return update;
        Object r = call("on_update", name, account, update);
        if (r == Boolean.FALSE) return null;
        if (r instanceof TLRPC.Update) return (TLRPC.Update) r;
        return update;
    }

    /** Контейнер обновлений (TL_updates, TL_updateShort…). @return тот же/новый или null — пропустить. */
    public static TLRPC.Updates onUpdates(int account, TLRPC.Updates updates) {
        if (updates == null || !any()) return updates;
        String name = nameOf(updates);
        if (!wants(name)) return updates;
        Object r = call("on_updates", name, account, updates);
        if (r == Boolean.FALSE) return null;
        if (r instanceof TLRPC.Updates) return (TLRPC.Updates) r;
        return updates;
    }

    /** Отфильтровать массив обновлений через on_update_hook. */
    public static void filterUpdates(int account, ArrayList<TLRPC.Update> updates) {
        if (updates == null || updates.isEmpty() || !any()) return;
        for (int i = 0; i < updates.size(); i++) {
            TLRPC.Update u = updates.get(i);
            TLRPC.Update r = onUpdate(account, u);
            if (r == null) {
                updates.remove(i--);
            } else if (r != u) {
                updates.set(i, r);
            }
        }
    }

    /**
     * on_send_message_hook с настоящими SendMessageParams.
     * @return null — продолжать с теми же params; Boolean.FALSE — не отправлять; другой SendMessageParams — отправить его вместо.
     */
    public static Object onSendMessage(int account, SendMessagesHelper.SendMessageParams params) {
        if (!sendHooks || params == null) return null;
        Object r = call("send_hook", account, params);
        if (r == Boolean.FALSE) return Boolean.FALSE;
        if (r instanceof SendMessagesHelper.SendMessageParams && r != params) return r;
        return null;
    }

    /** События приложения: START, STOP, PAUSE, RESUME. */
    public static void appEvent(String event) {
        if (SladkiyPython.engine == null || SladkiyPluginGuard.active()) return;
        Utilities.globalQueue.postRunnable(() -> call("app_event", event));
    }
}

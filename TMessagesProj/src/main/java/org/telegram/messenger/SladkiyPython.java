package org.telegram.messenger;

/**
 * SladkiyGram: мост к Python-плагинам. Сам Python (Chaquopy) живёт в модуле приложения,
 * он регистрирует здесь свою реализацию Engine.
 */
public class SladkiyPython {

    public interface Engine {
        /** @return [ошибка или "", имя, описание, автор, версия, on_send "1"/"0", on_command "1"/"0", on_message "1"/"0"] */
        String[] load(String id, String path);

        /** @return ["text", новый текст] / ["none"] / ["cancel"] / ["error", сообщение] */
        String[] onSend(String id, String text, long chatId);

        /** @return ["text", ответ] / ["none"] / ["error", сообщение] */
        String[] onCommand(String id, String cmd, String args, long chatId);

        void unload(String id);

        /** Проверка без запуска: [ошибка или "", имя, описание, автор, версия, функции, риски, строк] */
        String[] inspect(String path);

        /** @return ["text", ответ] / ["none"] / ["error", сообщение] */
        String[] onMessage(String id, String text, long chatId, long senderId);

        /** @return ["text", результат] / ["none"] / ["error", сообщение] */
        String[] onMenu(String id, String item, String text, long chatId);

        /** Общий вызов функции из sladkiy_host: результат уже переведён в Java (String, Boolean, Long, массивы, Java-объекты). */
        Object call(String fn, Object... args);
    }

    public static volatile Engine engine;

    public static boolean available() {
        return engine != null;
    }

    // ---- вызывается из Python (модуль sladkiy_host) ----

    public static void toast(String text) {
        SladkiyPlugins.HOST.toast(text);
    }

    public static void log(String pluginId, String text) {
        SladkiyPlugins.HOST.log(pluginId, text);
    }

    public static String get(String pluginId, String key) {
        return SladkiyPlugins.HOST.get(pluginId, key);
    }

    public static void set(String pluginId, String key, String value) {
        SladkiyPlugins.HOST.set(pluginId, key, value);
    }

    public static Object call(String fn, Object... args) {
        Engine e = engine;
        if (e == null) return null;
        if (SladkiyPluginGuard.active() && !"validate_source".equals(fn)) return null; // безопасный режим: только проверка кода
        try {
            return e.call(fn, args);
        } catch (Throwable t) {
            FileLog.e(t);
            return null;
        }
    }

    public static String callString(String fn, Object... args) {
        Object r = call(fn, args);
        return r == null ? null : r.toString();
    }

    public static String version() {
        return SladkiyJs.VERSION;
    }

    /**
     * Отправить файл (client_utils.send_photo / send_video / send_document / send_audio).
     * kind: photo, video, document, audio.
     */
    public static void sendMedia(int account, long peer, String path, String caption, String kind, boolean highQuality,
                                 MessageObject replyTo, boolean spoiler) {
        if (peer == 0 || path == null) return;
        final int acc = account < 0 ? UserConfig.selectedAccount : account;
        AndroidUtilities.runOnUIThread(() -> {
            try {
                AccountInstance ai = AccountInstance.getInstance(acc);
                String cap = caption == null ? "" : caption;
                if ("photo".equals(kind) || "video".equals(kind)) {
                    SendMessagesHelper.SendingMediaInfo info = new SendMessagesHelper.SendingMediaInfo();
                    info.path = path;
                    info.caption = cap;
                    info.isVideo = "video".equals(kind);
                    info.highQuality = highQuality;
                    info.hasMediaSpoilers = spoiler;
                    java.util.ArrayList<SendMessagesHelper.SendingMediaInfo> list = new java.util.ArrayList<>();
                    list.add(info);
                    SendMessagesHelper.prepareSendingMedia(ai, list, peer, replyTo, replyTo, null, null, false, false, null,
                            true, 0, 0, 0, false, null, null, 0, false, 0, 0, null);
                } else {
                    SendMessagesHelper.prepareSendingDocument(ai, path, path, null, cap, null, peer, replyTo, replyTo,
                            null, null, null, true, 0, null, null, false);
                }
            } catch (Throwable t) {
                FileLog.e(t);
            }
        });
    }

    /** Отправить текст в чат от имени пользователя (client_utils.send_message в плагинах .plugin). */
    public static void sendText(long chatId, String text) {
        if (chatId == 0 || text == null || text.isEmpty()) return;
        AndroidUtilities.runOnUIThread(() -> {
            int acc = UserConfig.selectedAccount;
            SendMessagesHelper.getInstance(acc).sendMessage(SendMessagesHelper.SendMessageParams.of(text, chatId));
        });
    }
}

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

    public static String version() {
        return SladkiyJs.VERSION;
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

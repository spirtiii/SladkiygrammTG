package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** SladkiyGram: менеджер плагинов (.js файлы в памяти приложения). */
public class SladkiyPlugins {

    private static final String PREFS = "sladkiy_plugins";
    private static final String DATA_PREFS = "sladkiy_plugin_data";
    private static final String ASSETS = "sladkiy_plugins";
    private static final int BUILTIN_VERSION = 4;
    private static final String[] DEFAULT_ON = {"commands.py", "zabor.py", "translit.py"};
    private static final String[] OLD_BUILTINS = {"commands.js", "zabor.js", "translit.js", "signature.js"};
    private static final Pattern COMMAND = Pattern.compile("^\\.([A-Za-zА-Яа-яЁё0-9_]+)(?:\\s+([\\s\\S]*))?$");

    private static final LinkedHashMap<String, SladkiyJs.Plugin> loaded = new LinkedHashMap<>();
    private static boolean ready;

    static final SladkiyJs.Host HOST = new SladkiyJs.Host() {
        @Override
        public void toast(String text) {
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    Toast.makeText(ApplicationLoader.applicationContext, text, Toast.LENGTH_SHORT).show();
                } catch (Exception ignore) {
                }
            });
        }

        @Override
        public void log(String pluginId, String text) {
            FileLog.d("[plugin " + pluginId + "] " + text);
        }

        @Override
        public String get(String pluginId, String key) {
            return data().getString(pluginId + ":" + key, null);
        }

        @Override
        public void set(String pluginId, String key, String value) {
            data().edit().putString(pluginId + ":" + key, value).apply();
        }
    };

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SharedPreferences data() {
        return ApplicationLoader.applicationContext.getSharedPreferences(DATA_PREFS, Context.MODE_PRIVATE);
    }

    public static File dir() {
        File d = new File(ApplicationLoader.applicationContext.getFilesDir(), "sladkiy_plugins");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static synchronized void ensureReady() {
        if (ready) return;
        ready = true;
        SharedPreferences p = prefs();
        if (p.getInt("builtin", 0) < BUILTIN_VERSION) {
            try {
                String[] files = ApplicationLoader.applicationContext.getAssets().list(ASSETS);
                if (files != null) {
                    for (String f : files) {
                        InputStream in = ApplicationLoader.applicationContext.getAssets().open(ASSETS + "/" + f);
                        writeFile(new File(dir(), f), readAll(in));
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            SharedPreferences.Editor e = p.edit().putInt("builtin", BUILTIN_VERSION);
            HashSet<String> enabled = new HashSet<>(p.getStringSet("enabled", new HashSet<>(Arrays.asList(DEFAULT_ON))));
            // переход со встроенных JS-плагинов на Python
            for (String old : OLD_BUILTINS) {
                new File(dir(), old).delete();
                if (enabled.remove(old)) enabled.add(old.replace(".js", ".py"));
            }
            e.putStringSet("enabled", enabled);
            e.apply();
        }
        reload();
    }

    public static synchronized void reload() {
        loaded.clear();
        File[] files = dir().listFiles();
        if (files == null) return;
        Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        for (File f : files) {
            if (f.getName().endsWith(".py")) {
                loaded.put(f.getName(), loadPython(f));
                continue;
            }
            if (!f.getName().endsWith(".js")) continue;
            try {
                String code = new String(readAll(new java.io.FileInputStream(f)), StandardCharsets.UTF_8);
                loaded.put(f.getName(), SladkiyJs.load(f.getName(), code, HOST));
            } catch (Exception e) {
                SladkiyJs.Plugin p = new SladkiyJs.Plugin();
                p.id = p.name = f.getName();
                p.error = e.getMessage();
                loaded.put(f.getName(), p);
            }
        }
    }

    private static SladkiyJs.Plugin loadPython(File f) {
        SladkiyJs.Plugin p = new SladkiyJs.Plugin();
        p.id = p.name = f.getName();
        p.py = true;
        SladkiyPython.Engine eng = SladkiyPython.engine;
        if (eng == null) {
            p.error = "Python недоступен в этой сборке";
            return p;
        }
        String[] r = eng.load(f.getName(), f.getAbsolutePath());
        if (r == null || r.length == 0 || (r[0] != null && !r[0].isEmpty())) {
            p.error = r == null || r.length == 0 ? "Не удалось загрузить" : r[0];
            return p;
        }
        if (r.length >= 7) {
            p.name = r[1];
            p.description = r[2];
            p.author = r[3];
            p.version = r[4];
            p.pySend = "1".equals(r[5]);
            p.pyCommand = "1".equals(r[6]);
            p.pyMessage = r.length > 7 && "1".equals(r[7]);
            if (r.length > 8 && r[8] != null && !r[8].isEmpty()) {
                for (String line : r[8].split("\n")) {
                    int tab = line.indexOf('\t');
                    if (tab > 0) p.menu.add(new String[]{line.substring(0, tab), line.substring(tab + 1)});
                }
            }
        }
        return p;
    }

    /** Запустить Python и загрузить плагины заранее, чтобы первое сообщение не тормозило. */
    public static void warmup() {
        SladkiyBackup.refreshBadges();
        Utilities.globalQueue.postRunnable(SladkiyPlugins::list);
    }

    private static Object callSend(SladkiyJs.Plugin p, String text, long chatId) {
        if (!p.py) return SladkiyJs.onSend(p, text, chatId);
        SladkiyPython.Engine eng = SladkiyPython.engine;
        if (eng == null) return null;
        String[] r = eng.onSend(p.id, text, chatId);
        if (r == null || r.length == 0) return null;
        if ("cancel".equals(r[0])) return Boolean.FALSE;
        if ("text".equals(r[0]) && r.length > 1) return r[1];
        if ("error".equals(r[0]) && r.length > 1) p.error = r[1];
        return null;
    }

    private static Object callCommand(SladkiyJs.Plugin p, String cmd, String args, long chatId) {
        if (!p.py) return SladkiyJs.onCommand(p, cmd, args, chatId);
        SladkiyPython.Engine eng = SladkiyPython.engine;
        if (eng == null) return null;
        String[] r = eng.onCommand(p.id, cmd, args, chatId);
        if (r == null || r.length == 0) return null;
        if ("cancel".equals(r[0])) return Boolean.FALSE;
        if ("text".equals(r[0]) && r.length > 1) return r[1];
        if ("error".equals(r[0]) && r.length > 1) p.error = r[1];
        return null;
    }

    public static synchronized ArrayList<SladkiyJs.Plugin> list() {
        ensureReady();
        return new ArrayList<>(loaded.values());
    }

    public static boolean isEnabled(String id) {
        return prefs().getStringSet("enabled", new HashSet<>()).contains(id);
    }

    public static void setEnabled(String id, boolean on) {
        HashSet<String> set = new HashSet<>(prefs().getStringSet("enabled", new HashSet<>()));
        if (on) set.add(id); else set.remove(id);
        prefs().edit().putStringSet("enabled", set).apply();
    }

    public static synchronized void delete(String id) {
        new File(dir(), id).delete();
        if (id.endsWith(".py") && SladkiyPython.engine != null) SladkiyPython.engine.unload(id);
        setEnabled(id, false);
        loaded.remove(id);
    }

    /** Скачать плагин по ссылке (в фоне). callback(ошибка или null) — на UI-потоке. */
    public static void install(String url, Utilities.Callback<String> callback) {
        Utilities.globalQueue.postRunnable(() -> {
            String err = null;
            try {
                String u = url.trim();
                if (u.contains("github.com/") && u.contains("/blob/")) {
                    u = u.replace("github.com/", "raw.githubusercontent.com/").replace("/blob/", "/");
                }
                HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                byte[] body = readAll(c.getInputStream());
                if (body.length > 512 * 1024) throw new Exception("Файл слишком большой");
                String name = u.substring(u.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9_.-]", "_");
                int q = name.indexOf('?');
                if (q > 0) name = name.substring(0, q);
                if (!name.endsWith(".js") && !name.endsWith(".py")) name = name + ".py";
                SladkiyJs.Plugin test;
                if (name.endsWith(".py")) {
                    File f = new File(dir(), name);
                    writeFile(f, body);
                    test = loadPython(f);
                    if (test.error != null) {
                        f.delete();
                        throw new Exception("Ошибка в плагине: " + test.error);
                    }
                } else {
                    test = SladkiyJs.load(name, new String(body, StandardCharsets.UTF_8), HOST);
                    if (test.error != null) throw new Exception("Ошибка в плагине: " + test.error);
                    writeFile(new File(dir(), name), body);
                }
                synchronized (SladkiyPlugins.class) {
                    loaded.put(name, test);
                }
                setEnabled(name, true);
            } catch (Exception e) {
                err = e.getMessage() == null ? "Не удалось скачать" : e.getMessage();
            }
            final String result = err;
            AndroidUtilities.runOnUIThread(() -> callback.run(result));
        });
    }

    /**
     * Обработка исходящего текста: команды «.cmd» и onSend всех включённых плагинов.
     * @return новый текст или null — не отправлять.
     */
    public static synchronized String processOutgoing(String text, long chatId) {
        if (text == null || text.isEmpty()) return text;
        if (SladkiyExtras.handleCommand(text, chatId)) return null; // .hide, .stats
        ensureReady();
        Set<String> enabled = prefs().getStringSet("enabled", new HashSet<>());
        if (enabled.isEmpty()) return text;
        String result = text;
        Matcher m = COMMAND.matcher(text.trim());
        if (m.matches()) {
            String cmd = m.group(1).toLowerCase();
            String args = m.group(2) == null ? "" : m.group(2);
            for (SladkiyJs.Plugin p : loaded.values()) {
                if (!enabled.contains(p.id) || !p.hasOnCommand()) continue;
                Object r = callCommand(p, cmd, args, chatId);
                if (r == Boolean.FALSE) return null;
                if (r instanceof String) {
                    result = (String) r;
                    break;
                }
            }
        }
        for (SladkiyJs.Plugin p : loaded.values()) {
            if (!enabled.contains(p.id) || !p.hasOnSend()) continue;
            Object r = callSend(p, result, chatId);
            if (r == Boolean.FALSE) return null;
            if (r instanceof String) result = (String) r;
        }
        return result;
    }

    // ===================== пункты в меню сообщения =====================

    public static final int MENU_BASE = 5000;
    private static final ArrayList<String[]> lastMenu = new ArrayList<>(); // [pluginId, itemId]

    /** Добавить пункты плагинов в меню сообщения. */
    public static synchronized void addMenuItems(MessageObject msg, ArrayList<CharSequence> items, ArrayList<Integer> options, ArrayList<Integer> icons) {
        lastMenu.clear();
        if (msg == null || msg.messageOwner == null || android.text.TextUtils.isEmpty(msg.messageOwner.message)) return;
        Set<String> enabled = prefs().getStringSet("enabled", new HashSet<>());
        if (enabled.isEmpty()) return;
        ensureReady();
        for (SladkiyJs.Plugin p : loaded.values()) {
            if (!enabled.contains(p.id) || p.error != null) continue;
            for (String[] m : p.menu) {
                if (lastMenu.size() >= 8) return;
                items.add(m[1]);
                options.add(MENU_BASE + lastMenu.size());
                icons.add(R.drawable.msg_addbot);
                lastMenu.add(new String[]{p.id, m[0]});
            }
        }
    }

    /** Нажат пункт плагина: выполнить и показать результат. */
    public static void runMenuItem(int index, MessageObject msg, long dialogId, int account) {
        final String[] entry;
        synchronized (SladkiyPlugins.class) {
            if (index < 0 || index >= lastMenu.size()) return;
            entry = lastMenu.get(index);
        }
        final String text = msg != null && msg.messageOwner != null ? msg.messageOwner.message : "";
        queue.postRunnable(() -> {
            Object r = null;
            synchronized (SladkiyPlugins.class) {
                SladkiyJs.Plugin p = loaded.get(entry[0]);
                if (p == null) return;
                if (p.py) {
                    SladkiyPython.Engine eng = SladkiyPython.engine;
                    if (eng != null) {
                        String[] res = eng.onMenu(p.id, entry[1], text, dialogId);
                        if (res != null && res.length > 1 && "text".equals(res[0])) r = res[1];
                        if (res != null && res.length > 1 && "error".equals(res[0])) r = "⚠ " + res[1];
                    }
                } else {
                    r = SladkiyJs.onMenu(p, entry[1], text, dialogId);
                }
            }
            if (!(r instanceof String)) return;
            final String result = (String) r;
            AndroidUtilities.runOnUIThread(() -> {
                org.telegram.ui.ActionBar.BaseFragment f = org.telegram.ui.LaunchActivity.getLastFragment();
                if (f == null || f.getParentActivity() == null) return;
                f.showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(f.getParentActivity())
                        .setTitle("🧩 Плагин")
                        .setMessage(result)
                        .setPositiveButton("Отправить", (d, w) -> SendMessagesHelper.getInstance(account)
                                .sendMessage(SendMessagesHelper.SendMessageParams.of(result, dialogId)))
                        .setNeutralButton("Копировать", (d, w) -> AndroidUtilities.addToClipboard(result))
                        .setNegativeButton("Закрыть", null)
                        .create());
            });
        });
    }

    // ===================== входящие сообщения =====================

    private static final DispatchQueue queue = new DispatchQueue("sladkiyPlugins");
    private static final java.util.HashMap<Long, Long> lastReply = new java.util.HashMap<>();

    /** Новое входящее сообщение: отдать плагинам с on_message, их ответ отправить в тот же чат. */
    public static void onIncoming(int account, org.telegram.tgnet.TLRPC.Message m) {
        if (m == null || m.out || m.post || m.id <= 0 || m.message == null || m.message.isEmpty()) return;
        // только свежие сообщения: не отвечаем на то, что догрузилось после долгого офлайна
        if (Math.abs(org.telegram.tgnet.ConnectionsManager.getInstance(account).getCurrentTime() - m.date) > 120) return;
        if (prefs().getStringSet("enabled", new HashSet<>()).isEmpty()) return;
        final long dialogId = MessageObject.getDialogId(m);
        final long senderId = MessageObject.getFromChatId(m);
        final String text = m.message;
        queue.postRunnable(() -> {
            String reply = null;
            synchronized (SladkiyPlugins.class) {
                ensureReady();
                Set<String> enabled = prefs().getStringSet("enabled", new HashSet<>());
                for (SladkiyJs.Plugin p : loaded.values()) {
                    if (!enabled.contains(p.id) || !p.hasOnMessage()) continue;
                    Object r;
                    if (p.py) {
                        SladkiyPython.Engine eng = SladkiyPython.engine;
                        if (eng == null) continue;
                        String[] res = eng.onMessage(p.id, text, dialogId, senderId);
                        r = res != null && res.length > 1 && "text".equals(res[0]) ? res[1] : null;
                        if (res != null && res.length > 1 && "error".equals(res[0])) p.error = res[1];
                    } else {
                        r = SladkiyJs.onMessage(p, text, dialogId, senderId);
                    }
                    if (r instanceof String && !((String) r).isEmpty()) {
                        reply = (String) r;
                        break;
                    }
                }
            }
            if (reply == null) return;
            long now = System.currentTimeMillis();
            synchronized (lastReply) {
                Long prev = lastReply.get(dialogId);
                if (prev != null && now - prev < 10_000) return; // не чаще раза в 10 секунд на чат
                lastReply.put(dialogId, now);
            }
            final String out = reply;
            AndroidUtilities.runOnUIThread(() ->
                    SendMessagesHelper.getInstance(account).sendMessage(SendMessagesHelper.SendMessageParams.of(out, dialogId)));
        });
    }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static void writeFile(File f, byte[] data) throws java.io.IOException {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(data);
        }
    }
}

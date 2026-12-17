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
    private static final int BUILTIN_VERSION = 1;
    private static final String[] DEFAULT_ON = {"commands.js", "zabor.js", "translit.js"};
    private static final Pattern COMMAND = Pattern.compile("^\\.([A-Za-zА-Яа-яЁё0-9_]+)(?:\\s+([\\s\\S]*))?$");

    private static final LinkedHashMap<String, SladkiyJs.Plugin> loaded = new LinkedHashMap<>();
    private static boolean ready;

    private static final SladkiyJs.Host HOST = new SladkiyJs.Host() {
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
            if (!p.contains("enabled")) {
                e.putStringSet("enabled", new HashSet<>(Arrays.asList(DEFAULT_ON)));
            }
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
                if (!name.endsWith(".js")) name = name + ".js";
                SladkiyJs.Plugin test = SladkiyJs.load(name, new String(body, StandardCharsets.UTF_8), HOST);
                if (test.error != null) throw new Exception("Ошибка в плагине: " + test.error);
                writeFile(new File(dir(), name), body);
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
                Object r = SladkiyJs.onCommand(p, cmd, args, chatId);
                if (r instanceof String) {
                    result = (String) r;
                    break;
                }
            }
        }
        for (SladkiyJs.Plugin p : loaded.values()) {
            if (!enabled.contains(p.id) || !p.hasOnSend()) continue;
            Object r = SladkiyJs.onSend(p, result, chatId);
            if (r == Boolean.FALSE) return null;
            if (r instanceof String) result = (String) r;
        }
        return result;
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

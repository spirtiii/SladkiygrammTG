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
    private static final int BUILTIN_VERSION = 5;
    private static final int MAX_SIZE = 2 * 1024 * 1024;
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
                        if (!isPy(f) && !f.endsWith(".js")) continue; // папки (__pycache__) и прочее пропускаем
                        try {
                            InputStream in = ApplicationLoader.applicationContext.getAssets().open(ASSETS + "/" + f);
                            writeFile(new File(dir(), f), readAll(in));
                        } catch (Exception e) {
                            FileLog.e(e);
                        }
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

    /** .py — наш формат, .plugin — формат exteraGram (тоже Python). */
    public static boolean isPy(String name) {
        String l = name.toLowerCase();
        return l.endsWith(".py") || l.endsWith(".plugin");
    }

    public static String editorSource(String id) throws java.io.IOException {
        if (id == null || !new File(id).getName().equals(id)) throw new java.io.IOException("Неверное имя");
        File f = new File(dir(), id);
        if (f.length() > 512 * 1024) throw new java.io.IOException("Файл больше 512 КБ");
        return new String(new android.util.AtomicFile(f).readFully(), StandardCharsets.UTF_8);
    }

    public static String validateSource(String name, String code) {
        if (code.trim().isEmpty()) return "Код пуст";
        if (code.getBytes(StandardCharsets.UTF_8).length > 512 * 1024) return "Файл больше 512 КБ";
        if (name.endsWith(".js")) return SladkiyJs.checkSyntax(code);
        if (!isPy(name)) return "Нужно расширение .py, .plugin или .js";
        String error = SladkiyPython.callString("validate_source", code);
        return error == null ? "Не удалось запустить проверку Python" : error;
    }

    /** Called only after syntax validation and explicit confirmation to run code. */
    public static SladkiyJs.Plugin saveEditor(String id, String source, String previous) throws java.io.IOException {
        if (!new File(id).getName().equals(id) || !(isPy(id) || id.endsWith(".js"))
                || previous == null && !id.matches("[\\p{L}\\p{N}_-]{1,60}\\.(py|plugin|js)")) {
            throw new java.io.IOException("Имя файла — буквы, цифры, дефис или подчёркивание и расширение .py, .js или .plugin");
        }
        File f = new File(dir(), id);
        synchronized (SladkiyPlugins.class) {
            if (previous == null && f.exists()) throw new java.io.IOException("Это имя уже занято");
            if (previous != null && !previous.equals(editorSource(id))) throw new java.io.IOException("Файл изменился. Открой его заново");
            android.util.AtomicFile file = new android.util.AtomicFile(f);
            FileOutputStream out = file.startWrite();
            try {
                out.write(source.getBytes(StandardCharsets.UTF_8));
                file.finishWrite(out);
            } catch (java.io.IOException e) {
                file.failWrite(out);
                throw e;
            }
        }
        SladkiyJs.Plugin p = isPy(id) ? loadPython(f) : SladkiyJs.load(id, source, HOST);
        synchronized (SladkiyPlugins.class) { loaded.put(id, p); }
        return p;
    }

    public static synchronized void reload() {
        loaded.clear();
        File[] files = dir().listFiles();
        if (files == null) return;
        Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        for (File f : files) {
            if (SladkiyPluginGuard.active()) {
                if (isPy(f.getName()) || f.getName().endsWith(".js")) loaded.put(f.getName(), asleep(f.getName()));
                continue;
            }
            if (isPy(f.getName())) {
                loaded.put(f.getName(), loadPython(f));
                continue;
            }
            if (!f.getName().endsWith(".js")) continue;
            try {
                String code = new String(readAll(new java.io.FileInputStream(f)), StandardCharsets.UTF_8);
                SladkiyJs.Plugin p = SladkiyJs.load(f.getName(), code, HOST);
                loaded.put(f.getName(), p);
                remember(p);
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
        if (SladkiyPluginGuard.active()) { // поставили или поправили в безопасном режиме: читаем, но не запускаем
            String[] r = eng.inspect(f.getAbsolutePath());
            if (r != null && r.length >= 5 && r[0].isEmpty()) {
                if (!r[1].isEmpty()) p.name = r[1];
                p.description = r[2];
                p.author = r[3];
                p.version = r[4];
                p.extera = f.getName().endsWith(".plugin");
                p.asleep = true;
                remember(p);
            } else {
                p.error = r == null || r.length == 0 ? "Не удалось прочитать" : r[0];
            }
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
            p.extera = r.length > 9 && "1".equals(r[9]);
            p.hasSettings = r.length > 10 && "1".equals(r[10]);
            remember(p);
        }
        if (p.extera && isEnabled(f.getName())) {
            String err = SladkiyPython.callString("set_enabled", f.getName(), true);
            if (err != null && !err.isEmpty()) p.error = err;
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

    /** Что включил человек, даже если сейчас безопасный режим. */
    static Set<String> chosen() {
        return prefs().getStringSet("enabled", java.util.Collections.emptySet());
    }

    /** Кто работает прямо сейчас. */
    private static Set<String> working() {
        return SladkiyPluginGuard.active() ? java.util.Collections.emptySet() : chosen();
    }

    /** Плагины остановились или запустились заново: безопасный режим включили или выключили. */
    static void restart(Runnable done) {
        queue.postRunnable(() -> {
            synchronized (SladkiyPlugins.class) {
                if (SladkiyPluginGuard.active() && SladkiyPython.engine != null) {
                    for (SladkiyJs.Plugin p : loaded.values()) {
                        if (p.py && !p.asleep) SladkiyPython.engine.unload(p.id);
                    }
                }
                if (ready) reload();
                else ensureReady();
            }
            if (done != null) AndroidUtilities.runOnUIThread(done);
        });
    }

    // ----- описание с прошлого раза: в безопасном режиме файлы не запускаются -----

    private static void remember(SladkiyJs.Plugin p) {
        if (p.error != null) return;
        String about = new org.json.JSONArray(Arrays.asList(p.name, p.description, p.author, p.version, p.extera ? "1" : "", p.hasSettings ? "1" : "")).toString();
        if (!about.equals(prefs().getString("about:" + p.id, null))) prefs().edit().putString("about:" + p.id, about).apply();
    }

    private static SladkiyJs.Plugin asleep(String id) {
        SladkiyJs.Plugin p = new SladkiyJs.Plugin();
        p.id = p.name = id;
        p.py = isPy(id);
        p.asleep = true;
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString("about:" + id, "[]"));
            if (a.length() >= 6) {
                p.name = a.getString(0);
                p.description = a.getString(1);
                p.author = a.getString(2);
                p.version = a.getString(3);
                p.extera = !a.getString(4).isEmpty();
                p.hasSettings = !a.getString(5).isEmpty();
            }
        } catch (Exception ignore) {
        }
        return p;
    }

    /** Название для человека. Без блокировок: спрашивают и во время вылета. */
    static String nameOf(String id) {
        return asleep(id).name;
    }

    /** Сколько плагинов включено (без загрузки самих плагинов — можно звать из UI). */
    public static int enabledCount() {
        return working().size();
    }

    public static boolean isEnabled(String id) {
        return chosen().contains(id);
    }

    public static void setEnabled(String id, boolean on) {
        HashSet<String> set = new HashSet<>(chosen());
        if (on) set.add(id); else set.remove(id);
        prefs().edit().putStringSet("enabled", set).apply();
        SladkiyJs.Plugin p;
        synchronized (SladkiyPlugins.class) {
            p = loaded.get(id);
        }
        if (p != null && p.extera && !SladkiyPluginGuard.active()) {
            // on_plugin_load / on_plugin_unload — не на UI-потоке
            queue.postRunnable(() -> {
                String err = SladkiyPython.callString("set_enabled", id, on);
                p.error = err == null || err.isEmpty() ? null : err;
            });
        }
    }

    /** Последняя ошибка плагина (из хуков, меню, настроек). */
    public static String runtimeError(SladkiyJs.Plugin p) {
        if (p == null) return null;
        if (p.error != null) return p.error;
        if (!p.extera) return null;
        String e = SladkiyPython.callString("error", p.id);
        return e == null || e.isEmpty() ? null : e;
    }

    public static synchronized void delete(String id) {
        new File(dir(), id).delete();
        if (isPy(id) && SladkiyPython.engine != null && !SladkiyPluginGuard.active()) SladkiyPython.engine.unload(id);
        prefs().edit().remove("about:" + id).apply();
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
                if (body.length > MAX_SIZE) throw new Exception("Файл слишком большой");
                String name = u.substring(u.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9_.-]", "_");
                int q = name.indexOf('?');
                if (q > 0) name = name.substring(0, q);
                if (!name.endsWith(".js") && !isPy(name)) name = name + ".py";
                SladkiyJs.Plugin test;
                if (isPy(name)) {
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
        Set<String> enabled = working();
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

    // ===================== установка из файла в чате =====================

    /** Нажали на файл .py / .js в чате: показать проверку и предложить установить. @return true — обработано */
    public static boolean tryOpenFile(File f, String fileName) {
        if (fileName == null || f == null || !f.exists()) return false;
        final String lower = fileName.toLowerCase();
        final boolean py = isPy(lower);
        if (!py && !lower.endsWith(".js")) return false;
        if (f.length() > MAX_SIZE) return false;
        final String safeName = fileName.replaceAll("[^A-Za-z0-9_.-]", "_");
        queue.postRunnable(() -> {
            String error = null, name = safeName, desc = "", author = "", version = "", hooks = "", risks = "", lines = "";
            try {
                if (py) {
                    SladkiyPython.Engine eng = SladkiyPython.engine;
                    if (eng == null) {
                        error = "Python недоступен в этой сборке";
                    } else {
                        String[] r = eng.inspect(f.getAbsolutePath());
                        if (r == null || r.length == 0 || (r[0] != null && !r[0].isEmpty())) {
                            error = r == null || r.length == 0 ? "Не удалось прочитать" : r[0];
                        } else if (r.length >= 8) {
                            if (!r[1].isEmpty()) name = r[1];
                            desc = r[2];
                            author = r[3];
                            version = r[4];
                            hooks = r[5];
                            risks = r[6];
                            lines = r[7];
                        }
                    }
                } else {
                    String code = new String(readAll(new java.io.FileInputStream(f)), StandardCharsets.UTF_8);
                    SladkiyJs.Plugin p = SladkiyJs.load(safeName, code, HOST);
                    if (p.error != null) {
                        error = p.error;
                    } else {
                        name = p.name;
                        desc = p.description;
                        author = p.author;
                        version = p.version;
                        ArrayList<String> h = new ArrayList<>();
                        if (p.hasOnSend()) h.add("on_send");
                        if (p.hasOnCommand()) h.add("on_command");
                        if (p.hasOnMessage()) h.add("on_message");
                        if (!p.menu.isEmpty()) h.add("menu");
                        hooks = android.text.TextUtils.join(",", h);
                        lines = String.valueOf(code.split("\n").length);
                    }
                }
            } catch (Exception e) {
                error = e.getMessage();
            }
            final StringBuilder sb = new StringBuilder();
            sb.append("📄 Файл: ").append(fileName).append("\n");
            sb.append("📦 Размер: ").append(Math.max(1, f.length() / 1024)).append(" КБ");
            if (!lines.isEmpty()) sb.append(" · ").append(lines).append(" строк");
            sb.append("\n");
            if (error != null) {
                sb.append("\n❌ Плагин не прошёл проверку:\n").append(error);
            } else {
                if (!desc.isEmpty()) sb.append("\n").append(desc).append("\n");
                if (!author.isEmpty()) sb.append("\n👤 Автор: ").append(author);
                if (!version.isEmpty()) sb.append("\n🏷 Версия: ").append(version);
                sb.append("\n\n🧩 Что умеет:");
                if (hooks.isEmpty()) sb.append("\n• ничего (нет функций плагина)");
                for (String hk : hooks.split(",")) {
                    switch (hk) {
                        case "on_send": sb.append("\n• меняет твои сообщения перед отправкой"); break;
                        case "on_command": sb.append("\n• команды в чате (.команда)"); break;
                        case "on_message": sb.append("\n• видит входящие сообщения и может отвечать"); break;
                        case "menu": sb.append("\n• кнопки в меню сообщения"); break;
                    }
                }
                sb.append("\n\n🔍 Проверка: ");
                if (!py) {
                    sb.append("✅ JavaScript работает в песочнице — без доступа к файлам и аккаунту.");
                } else if (risks.isEmpty()) {
                    sb.append("✅ подозрительного не найдено.\nPython-плагин всё равно получает полный доступ к приложению — ставь только от тех, кому доверяешь.");
                } else {
                    sb.append("⚠️ найдено:\n").append(risks).append("\n\nЭто не обязательно вирус, но ставь только если доверяешь автору.");
                }
                if (new File(dir(), safeName).exists()) sb.append("\n\n♻️ Уже установлен — будет обновлён.");
            }
            final String title = "🧩 " + name;
            final boolean ok = error == null;
            final boolean danger = !risks.isEmpty();
            AndroidUtilities.runOnUIThread(() -> {
                org.telegram.ui.ActionBar.BaseFragment frag = org.telegram.ui.LaunchActivity.getLastFragment();
                if (frag == null || frag.getParentActivity() == null) return;
                org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(frag.getParentActivity())
                        .setTitle(title)
                        .setMessage(sb.toString())
                        .setNegativeButton("Отмена", null);
                if (ok) {
                    b.setPositiveButton(danger ? "Всё равно установить" : "Установить", (d, w) -> installFromFile(f, safeName));
                }
                org.telegram.ui.ActionBar.AlertDialog dialog = b.create();
                frag.showDialog(dialog);
                if (danger) {
                    android.view.View btn = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
                    if (btn instanceof android.widget.TextView) {
                        ((android.widget.TextView) btn).setTextColor(0xFFE53935);
                    }
                }
            });
        });
        return true;
    }

    private static void installFromFile(File f, String safeName) {
        queue.postRunnable(() -> {
            String err = null;
            try {
                File target = new File(dir(), safeName);
                writeFile(target, readAll(new java.io.FileInputStream(f)));
                synchronized (SladkiyPlugins.class) {
                    ensureReady();
                    SladkiyJs.Plugin p = isPy(safeName) ? loadPython(target)
                            : SladkiyJs.load(safeName, new String(readAll(new java.io.FileInputStream(target)), StandardCharsets.UTF_8), HOST);
                    loaded.put(safeName, p);
                    if (p.error != null) err = p.error;
                }
                if (err == null) setEnabled(safeName, true);
            } catch (Exception e) {
                err = e.getMessage() == null ? "Не удалось установить" : e.getMessage();
            }
            HOST.toast(err == null ? SladkiyPluginGuard.active() ? "Плагин установлен, заработает после безопасного режима" : "🍬 Плагин установлен и включён" : "Ошибка: " + err);
        });
    }

    // ===================== пункты в меню сообщения =====================

    public static final int MENU_BASE = 5000;
    private static final ArrayList<String[]> lastMenu = new ArrayList<>(); // [pluginId, itemId]

    /** Пункты меню плагинов нужного вида: message, chat, profile, drawer. [pluginId, itemId, название, иконка] */
    public static synchronized ArrayList<String[]> menuItems(String kind) {
        ArrayList<String[]> out = new ArrayList<>();
        Set<String> enabled = working();
        if (enabled.isEmpty()) return out;
        ensureReady();
        for (SladkiyJs.Plugin p : loaded.values()) {
            if (!enabled.contains(p.id) || p.error != null) continue;
            if (p.py) {
                String lines = SladkiyPython.callString("menu", p.id, kind);
                if (lines == null || lines.isEmpty()) continue;
                for (String line : lines.split("\n")) {
                    String[] parts = line.split("\t", -1);
                    if (parts.length >= 2) out.add(new String[]{p.id, parts[0], parts[1], parts.length > 2 ? parts[2] : ""});
                }
            } else if ("message".equals(kind)) {
                for (String[] m : p.menu) out.add(new String[]{p.id, m[0], m[1], ""});
            }
        }
        return out;
    }

    /** Иконка по имени (msg_copy и т.п.), иначе значок плагина. */
    public static int icon(String name) {
        if (name != null && !name.isEmpty()) {
            try {
                int id = ApplicationLoader.applicationContext.getResources().getIdentifier(name, "drawable", ApplicationLoader.applicationContext.getPackageName());
                if (id != 0) return id;
            } catch (Exception ignore) {
            }
        }
        return R.drawable.msg_addbot;
    }

    /** Добавить пункты плагинов в меню сообщения. */
    public static synchronized void addMenuItems(MessageObject msg, ArrayList<CharSequence> items, ArrayList<Integer> options, ArrayList<Integer> icons) {
        lastMenu.clear();
        if (msg == null || msg.messageOwner == null) return;
        boolean hasText = !android.text.TextUtils.isEmpty(msg.messageOwner.message);
        for (String[] m : menuItems("message")) {
            if (lastMenu.size() >= 12) return;
            SladkiyJs.Plugin p = loaded.get(m[0]);
            if (p == null || (!p.extera && !hasText)) continue;
            items.add(m[2]);
            options.add(MENU_BASE + lastMenu.size());
            icons.add(icon(m[3]));
            lastMenu.add(new String[]{m[0], m[1]});
        }
    }

    /** Пункт плагина exteraGram в меню чата/профиля/бокового меню. */
    public static void clickExtera(String pluginId, String itemId, int account, long dialogId, MessageObject msg) {
        final org.telegram.ui.ActionBar.BaseFragment frag = org.telegram.ui.LaunchActivity.getLastFragment();
        queue.postRunnable(() -> {
            String err = SladkiyPython.callString("menu_click", pluginId, itemId, account, dialogId, msg, frag);
            if (err != null && !err.isEmpty()) HOST.toast("⚠ " + err);
        });
    }

    /** Нажат пункт плагина: выполнить и показать результат. */
    public static void runMenuItem(int index, MessageObject msg, long dialogId, int account) {
        final String[] entry;
        synchronized (SladkiyPlugins.class) {
            if (index < 0 || index >= lastMenu.size()) return;
            entry = lastMenu.get(index);
        }
        final String text = msg != null && msg.messageOwner != null && msg.messageOwner.message != null ? msg.messageOwner.message : "";
        SladkiyJs.Plugin ep;
        synchronized (SladkiyPlugins.class) {
            ep = loaded.get(entry[0]);
        }
        if (ep != null && ep.extera) {
            clickExtera(entry[0], entry[1], account, dialogId, msg);
            return;
        }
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
        if (working().isEmpty()) return;
        final long dialogId = MessageObject.getDialogId(m);
        final long senderId = MessageObject.getFromChatId(m);
        final String text = m.message;
        queue.postRunnable(() -> {
            String reply = null;
            synchronized (SladkiyPlugins.class) {
                ensureReady();
                Set<String> enabled = working();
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

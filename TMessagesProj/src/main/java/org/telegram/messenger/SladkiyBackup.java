package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** SladkiyGram: резервная копия настроек мода и значки 🍬 для пользователей SladkiyGram. */
public class SladkiyBackup {

    private static final String[] PREFS = {"sladkiygram", "sladkiy_extras", "sladkiy_plugins", "sladkiy_plugin_data", "sladkiy_edits",
            "sladkiy_features", "sg_local_pins", SladkiyRules.PREFS, SladkiyLook.PREFS, SladkiyMusic.PREFS};

    /** Что остаётся только на этом телефоне: PIN чатов и отпечаток обоев для темы Material You. */
    private static boolean localOnly(String prefs, String key) {
        return "sladkiy_features".equals(prefs) && (key.startsWith("pin_") || SladkiyMonet.KEY_HASH.equals(key));
    }

    // ===================== резервная копия =====================

    /** Сохранить все настройки, темы и плагины в файл. @return файл или null */
    public static File export() {
        try {
            Context ctx = ApplicationLoader.applicationContext;
            JSONObject root = new JSONObject();
            root.put("app", "SladkiyGram");
            root.put("version", SladkiyJs.VERSION);
            root.put("time", System.currentTimeMillis());
            JSONObject prefs = new JSONObject();
            for (String name : PREFS) {
                JSONObject one = new JSONObject();
                for (Map.Entry<String, ?> e : ctx.getSharedPreferences(name, Context.MODE_PRIVATE).getAll().entrySet()) {
                    if (localOnly(name, e.getKey())) continue;
                    Object v = e.getValue();
                    JSONObject item = new JSONObject();
                    if (v instanceof Boolean) item.put("t", "b").put("v", v);
                    else if (v instanceof Integer) item.put("t", "i").put("v", v);
                    else if (v instanceof Long) item.put("t", "l").put("v", v);
                    else if (v instanceof Float) item.put("t", "f").put("v", ((Float) v).doubleValue());
                    else if (v instanceof String) item.put("t", "s").put("v", v);
                    else if (v instanceof Set) item.put("t", "set").put("v", new JSONArray((Set<?>) v));
                    else continue;
                    one.put(e.getKey(), item);
                }
                prefs.put(name, one);
            }
            root.put("prefs", prefs);
            root.put("theme", SladkiyThemes.currentId());
            root.put("bubbleRadius", SharedConfig.bubbleRadius);
            JSONObject plugins = new JSONObject();
            File[] files = SladkiyPlugins.dir().listFiles();
            if (files != null) {
                for (File f : files) {
                    plugins.put(f.getName(), Base64.encodeToString(read(new FileInputStream(f)), Base64.NO_WRAP));
                }
            }
            root.put("plugins", plugins);
            File out = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), "SladkiyGram-backup.json");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(root.toString(1).getBytes(StandardCharsets.UTF_8));
            }
            return out;
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Восстановить из файла. @return null — успех, иначе текст ошибки */
    public static String restore(Uri uri) {
        try {
            Context ctx = ApplicationLoader.applicationContext;
            InputStream in = ctx.getContentResolver().openInputStream(uri);
            JSONObject root = new JSONObject(new String(read(in), StandardCharsets.UTF_8));
            if (!"SladkiyGram".equals(root.optString("app"))) return "Это не копия SladkiyGram";
            JSONObject prefs = root.getJSONObject("prefs");
            for (String name : PREFS) {
                JSONObject one = prefs.optJSONObject(name);
                if (one == null) continue;
                SharedPreferences now = ctx.getSharedPreferences(name, Context.MODE_PRIVATE);
                SharedPreferences.Editor ed = now.edit();
                for (String k : now.getAll().keySet()) {
                    if (!localOnly(name, k)) ed.remove(k);
                }
                Iterator<String> keys = one.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    if (localOnly(name, k)) continue;
                    JSONObject item = one.getJSONObject(k);
                    switch (item.getString("t")) {
                        case "b": ed.putBoolean(k, item.getBoolean("v")); break;
                        case "i": ed.putInt(k, item.getInt("v")); break;
                        case "l": ed.putLong(k, item.getLong("v")); break;
                        case "f": ed.putFloat(k, (float) item.getDouble("v")); break;
                        case "s": ed.putString(k, item.getString("v")); break;
                        case "set": {
                            JSONArray arr = item.getJSONArray("v");
                            HashSet<String> set = new HashSet<>();
                            for (int i = 0; i < arr.length(); i++) set.add(arr.getString(i));
                            ed.putStringSet(k, set);
                            break;
                        }
                    }
                }
                ed.commit();
            }
            SladkiyConfig.reload(); // иначе перезапуск запишет поверх старые значения из памяти
            SharedPreferences.Editor main = MessagesController.getGlobalMainSettings().edit()
                    .putInt("bubbleRadius", root.optInt("bubbleRadius", SharedConfig.bubbleRadius));
            SladkiyThemes.returnLater(main, root.optInt("theme", 0));
            main.commit();
            JSONObject plugins = root.optJSONObject("plugins");
            if (plugins != null) {
                Iterator<String> keys = plugins.keys();
                while (keys.hasNext()) {
                    String name = keys.next();
                    if (!name.matches("[A-Za-z0-9_.-]+")) continue;
                    try (FileOutputStream fos = new FileOutputStream(new File(SladkiyPlugins.dir(), name))) {
                        fos.write(Base64.decode(plugins.getString(name), Base64.NO_WRAP));
                    }
                }
            }
            return null;
        } catch (Exception e) {
            FileLog.e(e);
            return "Не удалось прочитать файл";
        }
    }

    private static byte[] read(InputStream in) throws java.io.IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    // ===================== значки 🍬 =====================

    public static final String BADGES_URL = "https://raw.githubusercontent.com/spirtiii/SladkiygrammTG/main/plugins/sg_users.json";
    private static volatile HashSet<Long> badges;
    private static Boolean badgesOn;

    private static SharedPreferences extras() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", Context.MODE_PRIVATE);
    }

    public static boolean badgesEnabled() {
        if (badgesOn == null) {
            if (ApplicationLoader.applicationContext == null) return false;
            badgesOn = extras().getBoolean("badges", true);
        }
        return badgesOn;
    }

    public static void setBadgesEnabled(boolean on) {
        badgesOn = on;
        extras().edit().putBoolean("badges", on).apply();
    }

    private static HashSet<Long> badges() {
        if (badges == null) {
            HashSet<Long> set = new HashSet<>();
            for (String s : extras().getStringSet("badge_ids", new HashSet<>())) {
                try {
                    set.add(Long.parseLong(s));
                } catch (Exception ignore) {
                }
            }
            badges = set;
        }
        return badges;
    }

    /** Имя с 🍬 для тех, кто есть в списке пользователей SladkiyGram (и для тебя самого). */
    public static String decorateName(long userId, String name) {
        if (name == null || userId == 0 || !badgesEnabled()) return name;
        boolean self = false;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated() && UserConfig.getInstance(a).getClientUserId() == userId) {
                self = true;
                break;
            }
        }
        if (self || badges().contains(userId)) return name + " 🍬";
        return name;
    }

    /** Скачать список пользователей SladkiyGram (раз в 6 часов). */
    public static void refreshBadges() {
        if (System.currentTimeMillis() - extras().getLong("badge_time", 0) < 6 * 3600_000L) return;
        Utilities.globalQueue.postRunnable(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(BADGES_URL).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                JSONArray arr = new JSONObject(new String(read(c.getInputStream()), StandardCharsets.UTF_8)).getJSONArray("users");
                HashSet<String> ids = new HashSet<>();
                for (int i = 0; i < arr.length(); i++) ids.add(String.valueOf(arr.getLong(i)));
                extras().edit().putStringSet("badge_ids", ids).putLong("badge_time", System.currentTimeMillis()).apply();
                badges = null;
            } catch (Exception ignore) {
            }
        });
    }
}

package org.telegram.messenger;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;

import org.json.JSONObject;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.SladkiyPluginsActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SladkiyGram 12.0: безопасный режим плагинов. Если приложение вылетело или зависло из-за плагина, при следующем запуске
 * не включается ни один: даже Python не стартует. Сам список включённых не меняется, поэтому всё можно вернуть одной кнопкой.
 * Виноватого ищем в месте ошибки, а когда падает нативный код — в метке, которую Python ставит перед каждым вызовом плагина (sg_guard.py).
 */
public final class SladkiyPluginGuard {

    /** Включать безопасный режим самому. */
    public static final String KEY = "pluginGuard";
    public static final String HAND = "hand", CRASH = "crash", HANG = "hang", LOOP = "loop";

    private static final String FILE = "sladkiy_safe.json", MARK = "sladkiy_plugin_now";
    private static final int SLOT = 96, SLOTS = 64; // как в sg_guard.py; первый кусок — сколько перехвачено методов и чьи они
    private static final long LOOP_WINDOW = 10 * 60_000;
    /** Признаки плагина в месте ошибки. */
    private static final String[] TRACES = {"com.chaquo.python", "<python>", "top.canyie.pine", "org.mozilla.javascript",
            "messenger.SladkiyHookBridge", "messenger.SladkiyPluginHooks", "messenger.SladkiyPython", "messenger.SladkiyJs", "messenger.SladkiyPlugins"};

    private static volatile boolean checked;
    private static volatile boolean on;
    private static String why = "", id = "", name = "";
    private static long time;
    private static boolean told = true;

    /** Методы, которые перехватили плагины: «класс.метод» → плагин. */
    private static final ConcurrentHashMap<String, String> hooked = new ConcurrentHashMap<>();

    // ===================== состояние =====================

    /** Безопасный режим включён: плагины не работают. */
    public static boolean active() {
        check();
        return on;
    }

    public static boolean auto() {
        return SladkiyFeatures.bool(KEY, true);
    }

    /** Кого подозреваем: имя файла или пустая строка. */
    public static String suspect() {
        return on ? id : "";
    }

    /** Почему включился, одной фразой. */
    public static String reason() {
        if (!on) return "";
        String when = new SimpleDateFormat("d MMMM, HH:mm", new Locale("ru")).format(new Date(time));
        switch (why) {
            case HAND:
                return "Плагины выключены вручную.";
            case LOOP:
                return when + ": приложение дважды подряд вылетело при запуске.";
            case HANG:
                return when + ": приложение зависло" + because();
            default:
                return when + ": приложение вылетело" + because();
        }
    }

    private static String because() {
        return id.isEmpty() ? ", и в месте ошибки видны плагины." : " из-за плагина «" + name + "».";
    }

    /** Один раз за запуск: прошлый конец и то, что сохранено. До первого обращения к плагинам. */
    static void check() {
        if (checked) return;
        synchronized (SladkiyPluginGuard.class) {
            if (checked || ApplicationLoader.applicationContext == null) return;
            read();
            try {
                if (!on && auto()) lastExit();
            } catch (Throwable e) {
                FileLog.e(e);
            }
            file(MARK).delete(); // новую метку заведёт Python
            checked = true;
        }
    }

    private static void read() {
        JSONObject j = load(ApplicationLoader.applicationContext);
        if (j == null) return;
        why = j.optString("why");
        id = j.optString("id");
        name = j.optString("name", id);
        time = j.optLong("time");
        told = j.optBoolean("told", true);
        on = j.optBoolean("on");
    }

    private static JSONObject load(Context context) {
        try (FileInputStream in = new FileInputStream(new File(context.getFilesDir(), FILE))) {
            byte[] b = new byte[4096];
            int n = in.read(b);
            return n <= 0 ? null : new JSONObject(new String(b, 0, n, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    private static void save() {
        try (FileOutputStream out = new FileOutputStream(file(FILE))) {
            JSONObject j = new JSONObject().put("on", on).put("why", why).put("id", id).put("name", name).put("time", time).put("told", told);
            out.write(j.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync(); // дальше процесс умрёт
        } catch (Exception ignore) {
        }
    }

    private static File file(String name) {
        return new File(ApplicationLoader.applicationContext.getFilesDir(), name);
    }

    private static void start(String why, String id) {
        SladkiyPluginGuard.why = why;
        SladkiyPluginGuard.id = id == null ? "" : id;
        name = id == null ? "" : SladkiyPlugins.nameOf(id);
        time = System.currentTimeMillis();
        told = HAND.equals(why);
        on = true;
        save();
    }

    /** Из экрана плагинов: выключить все разом. */
    public static void pause(Runnable done) {
        check();
        start(HAND, null);
        SladkiyPlugins.restart(done);
    }

    /** Вернуть плагины. @param without этот оставить выключенным, null — вернуть все */
    public static void resume(String without, Runnable done) {
        if (!TextUtils.isEmpty(without)) SladkiyPlugins.setEnabled(without, false);
        on = false;
        told = true;
        save();
        SladkiyPlugins.restart(done);
    }

    // ===================== вылет =====================

    static void onHook(String member, String plugin) {
        if (member != null && plugin != null) hooked.put(member, plugin);
    }

    /** Приложение падает прямо сейчас. */
    static void onCrash(String trace) {
        if (active() || !auto()) return;
        Set<String> enabled = SladkiyPlugins.chosen();
        if (enabled.isEmpty() || !isPlugin(trace)) return;
        start(CRASH, find(trace, enabled));
    }

    /** Второй ранний вылет подряд, а плагины включены: место ошибки могло быть уже далеко от виновника. */
    static void onLoop() {
        if (active() || !auto() || SladkiyPlugins.chosen().isEmpty()) return;
        start(LOOP, null);
    }

    static boolean isPlugin(String trace) {
        for (String s : TRACES) {
            if (trace.contains(s)) return true;
        }
        return false;
    }

    /**
     * Файл плагина по месту ошибки: «(имя.plugin:12)» или модуль sgplugin_ и имя файла, где всё, кроме букв и цифр, заменено на «_».
     * Одного модуля мало: плагины exteraGram пишут в __name__ своё название.
     */
    static String find(String trace, Set<String> enabled) {
        int first = Integer.MAX_VALUE;
        String who = null;
        for (String p : enabled) {
            String module = "sgplugin_" + p.replaceAll("[^\\p{L}\\p{N}_]", "_");
            for (int at = trace.indexOf(module); at >= 0; at = trace.indexOf(module, at + 1)) {
                int end = at + module.length();
                if (end < trace.length() && (Character.isLetterOrDigit(trace.charAt(end)) || trace.charAt(end) == '_')) continue; // это другой, с похожим именем
                if (at < first) {
                    first = at;
                    who = p;
                }
                break;
            }
            for (String s : new String[]{"(" + p + ":", "/" + p + ":", "/" + p + "\""}) {
                int at = trace.indexOf(s);
                if (at >= 0 && at < first) {
                    first = at;
                    who = p;
                }
            }
        }
        if (who == null) {
            for (java.util.Map.Entry<String, String> h : hooked.entrySet()) {
                if (enabled.contains(h.getValue()) && trace.contains(h.getKey() + "(")) return h.getValue();
            }
        }
        return who != null ? who : enabled.size() == 1 ? enabled.iterator().next() : null;
    }

    // ===================== прошлый запуск: зависания и падения нативного кода (Android 11+) =====================

    private static void lastExit() throws Exception {
        if (Build.VERSION.SDK_INT < 30) return;
        Context ctx = ApplicationLoader.applicationContext;
        SharedPreferences prefs = ctx.getSharedPreferences("sladkiy_crash", Context.MODE_PRIVATE);
        long seen = Math.max(prefs.getLong("plugins", 0), ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).lastUpdateTime);
        prefs.edit().putLong("plugins", System.currentTimeMillis()).apply();
        Set<String> enabled = SladkiyPlugins.chosen();
        if (enabled.isEmpty()) return;
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ArrayList<ApplicationExitInfo> exits = new ArrayList<>();
        for (ApplicationExitInfo i : am.getHistoricalProcessExitReasons(ctx.getPackageName(), 0, 10)) { // новые первыми
            if (ctx.getPackageName().equals(i.getProcessName())) exits.add(i);
        }
        if (exits.isEmpty() || exits.get(0).getTimestamp() <= seen) return;
        ApplicationExitInfo last = exits.get(0);
        byte[] mark = readMark();
        if (last.getReason() == ApplicationExitInfo.REASON_ANR) {
            String main = SladkiyCrash.mainThread(last), who = markOf(mark, last.getPid());
            if (enabled.contains(who) || isPlugin(main)) start(HANG, enabled.contains(who) ? who : find(main, enabled));
        } else if (last.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE) {
            SladkiyTombstone t = SladkiyTombstone.of(last);
            String who = blame(t, mark, enabled);
            if (who != null) {
                start(CRASH, who.isEmpty() ? null : who);
            } else if (t != null && t.uptime < 20 && exits.size() > 1 && exits.get(1).getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE
                    && last.getTimestamp() - exits.get(1).getTimestamp() < LOOP_WINDOW) {
                SladkiyTombstone past = SladkiyTombstone.of(exits.get(1));
                if (past != null && past.uptime < 20) start(LOOP, null);
            }
        }
    }

    /** @return плагин, пустая строка — какой-то из плагинов, null — плагины ни при чём */
    static String blame(SladkiyTombstone t, byte[] mark, Set<String> enabled) {
        String who = t == null ? anyMark(mark) : markOf(mark, t.tid);
        if (enabled.contains(who)) return who;
        if (t == null) return null;
        String only = enabled.size() == 1 ? enabled.iterator().next() : "";
        if (t.has("libpine", "libpython", "libchaquopy", "chaquopy_java")) return only;
        // перехват методов правит код самой среды Java: после него чаще всего падает libart
        int hooks = mark.length < SLOT ? 0 : ByteBuffer.wrap(mark).order(ByteOrder.LITTLE_ENDIAN).getInt();
        if (hooks > 0 && t.top(4, "libart.so")) {
            String owner = text(mark, 0);
            return enabled.contains(owner) ? owner : only;
        }
        return null;
    }

    private static byte[] readMark() {
        File f = file(MARK);
        byte[] b = new byte[(int) Math.min(f.length(), SLOT * (SLOTS + 1))];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = 0, r;
            while (n < b.length && (r = in.read(b, n, b.length - n)) > 0) n += r;
            return b;
        } catch (Exception e) {
            return new byte[0];
        }
    }

    /** Какой плагин выполнялся в этом потоке. */
    static String markOf(byte[] mark, int tid) {
        ByteBuffer b = ByteBuffer.wrap(mark).order(ByteOrder.LITTLE_ENDIAN);
        for (int at = SLOT; at + SLOT <= mark.length; at += SLOT) {
            if (tid != 0 && b.getInt(at) == tid) return text(mark, at);
        }
        return "";
    }

    private static String anyMark(byte[] mark) {
        ByteBuffer b = ByteBuffer.wrap(mark).order(ByteOrder.LITTLE_ENDIAN);
        for (int at = SLOT; at + SLOT <= mark.length; at += SLOT) {
            if (b.getInt(at) != 0) return text(mark, at);
        }
        return "";
    }

    private static String text(byte[] mark, int at) {
        int n = Math.min(mark[at + 4] & 0xFF, SLOT - 5);
        return new String(mark, at + 5, n, StandardCharsets.UTF_8);
    }

    /** Вызывается из Python (sg_guard.py). */
    public static String markPath() {
        check();
        return file(MARK).getAbsolutePath();
    }

    // ===================== окно =====================

    /** @return true, если о включении режима ещё не рассказали */
    static boolean wantsDialog() {
        return active() && !told;
    }

    static void showDialog(Activity activity) {
        told = true;
        save();
        String who = id;
        boolean others = SladkiyPlugins.chosen().size() > 1;
        String text;
        if (LOOP.equals(why)) {
            text = "Приложение дважды подряд вылетело при запуске. Чтобы оно открылось, все плагины выключены.\n\nВключай их обратно по одному, так найдётся тот, что мешает.";
        } else {
            text = "Приложение " + (HANG.equals(why) ? "зависло" : "вылетело") + (who.isEmpty() ? ", и в месте ошибки видны плагины" : " из-за плагина «" + name + "»") + ". Все плагины выключены, чтобы это не повторилось.\n\n"
                    + (who.isEmpty() ? "Включай их обратно по одному, так найдётся тот, что мешает." : others ? "Остальные можно вернуть, а этот лучше обновить или удалить." : "Его лучше обновить или удалить.");
        }
        AlertDialog.Builder b = new AlertDialog.Builder(activity).setTitle("Плагины выключены").setMessage(text);
        if (!who.isEmpty() && others) {
            b.setPositiveButton("Вернуть остальные", (d, w) -> resume(who, () -> SladkiyFeatures.toast("Плагины снова работают")));
        } else {
            b.setPositiveButton("Открыть плагины", (d, w) -> {
                BaseFragment f = LaunchActivity.getLastFragment();
                if (f != null) f.presentFragment(new SladkiyPluginsActivity());
            });
        }
        b.setNegativeButton("Оставить так", null);
        if (SladkiyCrash.has(activity)) b.setNeutralButton("Отчёт", (d, w) -> SladkiyCrash.show(activity, "Отчёт о вылете"));
        b.show();
    }

    /** Для экрана отчёта, который живёт в своём процессе. */
    public static boolean isOnFor(Context context) {
        JSONObject j = load(context);
        return j != null && j.optBoolean("on") && !HAND.equals(j.optString("why"));
    }
}

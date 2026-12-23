package org.telegram.messenger;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;

import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LaunchActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * SladkiyGram: отчёт о вылете. Пишется в файл в момент падения и показывается при следующем запуске.
 * Никуда сам не отправляется. Если приложение падает прямо на старте, отчёт сразу открывает SladkiyCrashActivity в своём процессе.
 */
public class SladkiyCrash {

    public static final String PROCESS = ":sgcrash", VPN = ":sgvpn";
    private static final String FILE = "sladkiy_crash.txt", LOOP = "sladkiy_crash_loop.txt";
    private static final int MAX = 14000;
    private static final long EARLY = 20_000, LOOP_WINDOW = 10 * 60_000;

    private static volatile boolean writing;
    private static boolean checked;

    // ---------- запись ----------

    /** Отдельные процессы с отчётом и с VPN: клиент в них не запускается. */
    public static boolean isOwnProcess() {
        String name = null;
        if (Build.VERSION.SDK_INT >= 28) {
            name = Application.getProcessName();
        } else {
            try (InputStream in = new FileInputStream("/proc/self/cmdline")) {
                byte[] b = new byte[256];
                int n = in.read(b), end = 0;
                while (end < n && b[end] != 0) end++;
                name = new String(b, 0, end, StandardCharsets.UTF_8);
            } catch (Exception ignore) {
            }
        }
        return name != null && (name.endsWith(PROCESS) || name.endsWith(VPN));
    }

    public static void install() {
        final Thread.UncaughtExceptionHandler past = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            if (!writing) { // ошибка внутри самого отчёта не должна зациклиться
                writing = true;
                try {
                    String report = build(thread, error);
                    write(FILE, report);
                    boolean loop = countEarly() >= 2;
                    try { // SladkiyGram 12.0: виноват плагин — дальше без плагинов
                        SladkiyPluginGuard.onCrash(report);
                        if (loop) SladkiyPluginGuard.onLoop();
                    } catch (Throwable ignore) {
                    }
                    if (loop) openReport();
                } catch (Throwable ignore) {
                }
            }
            if (past != null) past.uncaughtException(thread, error);
        });
    }

    private static String build(Thread thread, Throwable error) {
        StringWriter trace = new StringWriter();
        error.printStackTrace(new PrintWriter(trace, true));
        return header("Вылет") + "Поток: " + thread.getName() + "\n" + screens() + "\n" + shorten(trace.toString());
    }

    private static String header(String what) {
        StringBuilder sb = new StringBuilder();
        sb.append("SladkiyGram ").append(SladkiyJs.VERSION).append(", сборка ").append(SladkiyUpdater.currentBuild());
        try {
            PackageInfo info = ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0);
            sb.append(" (Telegram ").append(info.versionName).append(')');
        } catch (Throwable ignore) {
        }
        sb.append('\n').append(what).append(": ").append(new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US).format(new Date())).append('\n');
        sb.append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(", Android ").append(Build.VERSION.RELEASE).append('\n');
        try {
            sb.append("Включено плагинов: ").append(SladkiyPlugins.enabledCount()).append(SladkiyPluginGuard.active() ? " (безопасный режим)" : "").append('\n');
        } catch (Throwable ignore) {
        }
        return sb.toString();
    }

    /** Только названия экранов, без чатов и имён. */
    private static String screens() {
        try {
            LaunchActivity activity = LaunchActivity.instance;
            if (activity == null || activity.getActionBarLayout() == null) return "Экран: ещё не открыт\n";
            List<BaseFragment> stack = activity.getActionBarLayout().getFragmentStack();
            StringBuilder sb = new StringBuilder("Экран: ");
            for (int i = Math.max(0, stack.size() - 4); i < stack.size(); i++) {
                if (sb.length() > 7) sb.append(" > ");
                sb.append(stack.get(i).getClass().getSimpleName());
            }
            return sb.append('\n').toString();
        } catch (Throwable e) {
            return "";
        }
    }

    /** Начало и конец: в конце обычно настоящая причина. */
    private static String shorten(String s) {
        return s.length() <= MAX ? s : s.substring(0, MAX * 2 / 3) + "\n…\n" + s.substring(s.length() - MAX / 3);
    }

    /** Сколько раз подряд приложение упало в первые секунды. */
    private static int countEarly() {
        long uptime = Build.VERSION.SDK_INT >= 24 ? SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime() : EARLY;
        if (uptime >= EARLY) {
            file(LOOP).delete();
            return 0;
        }
        int count = 0;
        String old = read(ApplicationLoader.applicationContext.getFilesDir(), LOOP);
        String[] parts = old.trim().split(" ");
        if (parts.length == 2) {
            try {
                if (Math.abs(System.currentTimeMillis() - Long.parseLong(parts[1])) < LOOP_WINDOW) count = Integer.parseInt(parts[0]);
            } catch (Exception ignore) {
            }
        }
        write(LOOP, ++count + " " + System.currentTimeMillis());
        return count;
    }

    private static void openReport() {
        Context ctx = ApplicationLoader.applicationContext;
        ctx.startActivity(new Intent(ctx, org.telegram.ui.SladkiyCrashActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    // ---------- показ ----------

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_crash", Context.MODE_PRIVATE);
    }

    /** Вызывается после открытия приложения. Показывает окно один раз на каждый вылет. */
    public static void onResume() {
        if (checked) return;
        checked = true;
        Utilities.globalQueue.postRunnable(() -> {
            boolean safe = SladkiyPluginGuard.wantsDialog(); // до checkSystem: в отчёте должно быть видно, что режим включён
            checkSystem();
            long time = file(FILE).lastModified();
            if (!safe && (time == 0 || time == prefs().getLong("shown", 0))) return;
            AndroidUtilities.runOnUIThread(() -> {
                Activity activity = LaunchActivity.instance;
                if (activity == null || activity.isFinishing() || ApplicationLoader.mainInterfacePaused) {
                    checked = false; // покажем, когда вернутся
                    return;
                }
                prefs().edit().putLong("shown", time).apply();
                if (safe) SladkiyPluginGuard.showDialog(activity); // SladkiyGram 12.0
                else show(activity, "В прошлый раз приложение вылетело");
            });
        });
    }

    public static boolean has(Context context) {
        return new File(context.getFilesDir(), FILE).length() > 0;
    }

    public static void show(Activity activity, String title) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage("Скопируй отчёт и пришли его разработчику: там видно, что сломалось.\n\nВ нём модель телефона, версия, названия экранов и место ошибки. Сам он никуда не отправляется.")
                .setPositiveButton("Скопировать отчёт", (d, w) -> {
                    copy(activity);
                    if (Build.VERSION.SDK_INT < 33) { // новее Android сам показывает, что скопировано
                        android.widget.Toast.makeText(activity, "Отчёт скопирован", android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Закрыть", null)
                .show();
    }

    public static void copy(Context context) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("SladkiyGram", read(context.getFilesDir(), FILE)));
    }

    public static String text(Context context) {
        return read(context.getFilesDir(), FILE);
    }

    /** Зависания и падения в нативном коде наш обработчик не видит: о них рассказывает система (Android 11+). */
    private static void checkSystem() {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            Context ctx = ApplicationLoader.applicationContext;
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            // то, что случилось до установки этой версии, не поднимаем
            long seen = Math.max(prefs().getLong("system", 0), ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).lastUpdateTime);
            prefs().edit().putLong("system", System.currentTimeMillis()).apply();
            for (ApplicationExitInfo info : am.getHistoricalProcessExitReasons(ctx.getPackageName(), 0, 10)) { // новые первыми
                if (!ctx.getPackageName().equals(info.getProcessName())) continue;
                if (info.getTimestamp() <= seen || info.getReason() == ApplicationExitInfo.REASON_CRASH) return; // этот вылет уже в файле
                boolean anr = info.getReason() == ApplicationExitInfo.REASON_ANR;
                if (!anr && info.getReason() != ApplicationExitInfo.REASON_CRASH_NATIVE) continue;
                String when = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US).format(new Date(info.getTimestamp()));
                write(FILE, header("Отчёт") + (anr ? "Приложение зависло " : "Упал нативный код ") + when + "\n"
                        + info.getDescription() + "\n\n" + (anr ? mainThread(info) : nativePlace(info)));
                return;
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private static String nativePlace(ApplicationExitInfo info) {
        SladkiyTombstone t = SladkiyTombstone.of(info);
        return t == null ? "" : t.text();
    }

    /** Из длинного отчёта о зависании нужен только главный поток. */
    static String mainThread(ApplicationExitInfo info) throws Exception {
        if (Build.VERSION.SDK_INT < 30) return "";
        StringBuilder sb = new StringBuilder();
        try (InputStream in = info.getTraceInputStream()) {
            if (in == null) return "";
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            boolean main = false;
            for (String line; (line = reader.readLine()) != null && sb.length() < MAX; ) {
                if (line.startsWith("\"main\"")) main = true;
                else if (main && line.trim().isEmpty()) break;
                if (main) sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    // ---------- файлы ----------

    private static File file(String name) {
        return new File(ApplicationLoader.applicationContext.getFilesDir(), name);
    }

    private static void write(String name, String text) {
        try (FileOutputStream out = new FileOutputStream(file(name))) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (Exception ignore) {
        }
    }

    private static String read(File dir, String name) {
        File f = new File(dir, name);
        byte[] b = new byte[(int) Math.min(f.length(), 200_000)];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = 0, r;
            while (n < b.length && (r = in.read(b, n, b.length - n)) > 0) n += r;
            return new String(b, 0, n, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }
}

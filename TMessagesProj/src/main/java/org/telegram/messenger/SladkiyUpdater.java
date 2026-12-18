package org.telegram.messenger;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.LaunchActivity;
import org.telegram.messenger.browser.Browser;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** SladkiyGram: проверка обновлений мода. Показывает окно «Обновить / Позже», скачивает и ставит APK. */
public class SladkiyUpdater {

    private static final String API = "https://api.github.com/repos/spirtiii/SladkiygrammTG/releases/latest";
    private static final long CHECK_EVERY = 3 * 60 * 60 * 1000L;
    private static final long LATER_FOR = 24 * 60 * 60 * 1000L;

    private static boolean busy, dialogShown;
    private static int buildCache = -1;

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", 0);
    }

    public static boolean enabled() {
        return prefs().getBoolean("autoUpdate", true);
    }

    public static void setEnabled(boolean on) {
        prefs().edit().putBoolean("autoUpdate", on).apply();
    }

    /** Номер сборки, вшитый GitHub Actions (0 — собрано вручную). */
    public static int currentBuild() {
        if (buildCache >= 0) return buildCache;
        int b = 0;
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("sladkiy_build.txt")) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in));
            b = Integer.parseInt(r.readLine().trim());
        } catch (Throwable ignore) {
        }
        return buildCache = b;
    }

    /** Вызывается при каждом открытии приложения. */
    public static void onResume() {
        if (!enabled() || busy || dialogShown) return;
        long now = System.currentTimeMillis();
        SharedPreferences p = prefs();
        if (now - p.getLong("updLastCheck", 0) < CHECK_EVERY) return;
        if (now < p.getLong("updLaterUntil", 0)) return;
        check(false);
    }

    /** manual = кнопка «Проверить обновления» в настройках. */
    public static void check(boolean manual) {
        if (busy) return;
        busy = true;
        Utilities.globalQueue.postRunnable(() -> {
            try {
                JSONObject rel = new JSONObject(get(API));
                prefs().edit().putLong("updLastCheck", System.currentTimeMillis()).apply();
                String tag = rel.optString("tag_name", "");
                int latest = tag.startsWith("build-") ? Integer.parseInt(tag.substring(6)) : 0;
                String apk = null;
                long size = 0;
                JSONArray assets = rel.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.getJSONObject(i);
                        if (a.optString("name").endsWith(".apk")) {
                            apk = a.optString("browser_download_url");
                            size = a.optLong("size");
                        }
                    }
                }
                String notes = cleanNotes(rel.optString("body", ""));
                final String apkUrl = apk;
                final long apkSize = size;
                boolean newer = latest > currentBuild() && apk != null
                        && (manual || latest != prefs().getInt("updSkipped", 0));
                AndroidUtilities.runOnUIThread(() -> {
                    busy = false;
                    if (newer) {
                        showDialog(latest, notes, apkUrl, apkSize);
                    } else if (manual) {
                        toast("У тебя последняя версия SladkiyGram 🍬");
                    }
                });
            } catch (Throwable e) {
                FileLog.e(e);
                AndroidUtilities.runOnUIThread(() -> {
                    busy = false;
                    if (manual) toast("Не получилось проверить обновления");
                });
            }
        });
    }

    private static String cleanNotes(String body) {
        StringBuilder sb = new StringBuilder();
        for (String line : body.split("\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("Скачай") || l.startsWith("Подпись")) continue;
            sb.append(l.replaceAll("^[-*]\\s*", "• ")).append('\n');
        }
        return sb.toString().trim();
    }

    private static void showDialog(int build, String notes, String url, long size) {
        Activity a = LaunchActivity.instance;
        if (a == null || a.isFinishing()) return;
        dialogShown = true;
        String mb = size > 0 ? String.format(java.util.Locale.US, " · %.0f МБ", size / 1048576f) : "";
        String msg = "Вышла новая версия SladkiyGram (сборка " + build + mb + ")."
                + (TextUtils.isEmpty(notes) ? "" : "\n\nЧто нового:\n" + notes);
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle("🍬 Доступно обновление")
                .setMessage(msg)
                .setPositiveButton("Обновить", (di, w) -> download(url, build))
                .setNegativeButton("Позже", (di, w) -> prefs().edit()
                        .putLong("updLaterUntil", System.currentTimeMillis() + LATER_FOR).apply())
                .setNeutralButton("Пропустить", (di, w) -> prefs().edit().putInt("updSkipped", build).apply())
                .create();
        d.setOnDismissListener(di -> dialogShown = false);
        d.show();
    }

    private static void download(String url, int build) {
        Activity a = LaunchActivity.instance;
        if (a == null) return;
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            toast("Разреши SladkiyGram устанавливать приложения и нажми «Обновить» ещё раз");
            try {
                a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName())));
            } catch (Throwable e) {
                Browser.openUrl(a, url);
            }
            return;
        }
        AlertDialog progress = new AlertDialog(a, AlertDialog.ALERT_TYPE_LOADING);
        progress.setCanCancel(false);
        progress.show();
        Utilities.globalQueue.postRunnable(() -> {
            File dir = new File(ApplicationLoader.applicationContext.getFilesDir(), "cache");
            dir.mkdirs();
            File out = new File(dir, "SladkiyGram-" + build + ".apk");
            try {
                HttpURLConnection c = open(url);
                try (InputStream in = c.getInputStream(); FileOutputStream fo = new FileOutputStream(out)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
                }
                AndroidUtilities.runOnUIThread(() -> {
                    try { progress.dismiss(); } catch (Throwable ignore) {}
                    install(out);
                });
            } catch (Throwable e) {
                FileLog.e(e);
                AndroidUtilities.runOnUIThread(() -> {
                    try { progress.dismiss(); } catch (Throwable ignore) {}
                    toast("Не скачалось — открываю ссылку в браузере");
                    Browser.openUrl(LaunchActivity.instance, url);
                });
            }
        });
    }

    private static void install(File apk) {
        Activity a = LaunchActivity.instance;
        if (a == null) return;
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        Uri uri = Build.VERSION.SDK_INT >= 24
                ? FileProvider.getUriForFile(a, ApplicationLoader.getApplicationId() + ".provider", apk)
                : Uri.fromFile(apk);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        try {
            a.startActivity(i);
        } catch (Throwable e) {
            toast("Не удалось открыть установщик");
        }
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "SladkiyGram");
        c.setRequestProperty("Accept", "application/vnd.github+json");
        int code = c.getResponseCode();
        if (code / 100 == 3) {
            String loc = c.getHeaderField("Location");
            c.disconnect();
            return open(loc);
        }
        if (code != 200) throw new Exception("HTTP " + code);
        return c;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = open(url);
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
        }
        return sb.toString();
    }

    private static void toast(String s) {
        try {
            android.widget.Toast.makeText(ApplicationLoader.applicationContext, s, android.widget.Toast.LENGTH_LONG).show();
        } catch (Throwable ignore) {
        }
    }
}

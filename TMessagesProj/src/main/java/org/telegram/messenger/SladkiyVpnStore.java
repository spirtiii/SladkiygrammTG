package org.telegram.messenger;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * SladkiyGram 12.0: серверы и настройки VPN. Пишет приложение, читает служба в своём процессе.
 * Лежит в закрытой папке, которую Android не копирует в облако. В резервную копию и отчёты о вылетах не попадает: ключ даёт доступ к серверу.
 */
final class SladkiyVpnStore {

    static final class Server {
        String id, name = "", source = "", sub = "", kind = "";
        /** Задержка в миллисекундах, 0 — не проверяли, -1 — не отвечает. */
        int delay;
    }

    static final class Sub {
        String id, url = "", name = "", info = "";
        long updated, tried;
    }

    final ArrayList<Server> servers = new ArrayList<>();
    final ArrayList<Sub> subs = new ArrayList<>();
    String chosen = "";
    boolean auto = true, whole, wait, spare = true, icon = true;
    /** Через сколько минут после выхода выключать, -1 — не выключать. */
    int leave = 5;

    private static File file(Context context) {
        return new File(context.getNoBackupFilesDir(), "sladkiy_vpn.json");
    }

    static SladkiyVpnStore load(Context context) {
        SladkiyVpnStore s = new SladkiyVpnStore();
        try {
            File f = file(context);
            if (!f.exists()) return s;
            byte[] b = new byte[(int) f.length()];
            int n = 0;
            try (FileInputStream in = new FileInputStream(f)) {
                for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r;
            }
            JSONObject j = new JSONObject(new String(b, 0, n, StandardCharsets.UTF_8));
            s.chosen = j.optString("chosen");
            s.auto = j.optBoolean("auto", true);
            s.whole = j.optBoolean("whole");
            s.wait = j.optBoolean("wait");
            s.spare = j.optBoolean("spare", true);
            s.leave = j.optInt("leave", 5);
            s.icon = j.optBoolean("icon", true);
            JSONArray a = j.optJSONArray("servers");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Server v = new Server();
                v.id = o.getString("id");
                v.name = o.optString("name");
                v.source = o.getString("source");
                v.sub = o.optString("sub");
                v.kind = o.optString("kind");
                v.delay = o.optInt("delay");
                s.servers.add(v);
            }
            a = j.optJSONArray("subs");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Sub v = new Sub();
                v.id = o.getString("id");
                v.url = o.getString("url");
                v.name = o.optString("name");
                v.info = o.optString("info");
                v.updated = o.optLong("updated");
                s.subs.add(v);
            }
        } catch (Exception e) {
            android.util.Log.e("sgvpn", "store", e);
        }
        return s;
    }

    synchronized void save(Context context) {
        File f = file(context), fresh = new File(f.getPath() + ".new");
        try {
            JSONObject j = new JSONObject().put("chosen", chosen).put("auto", auto).put("whole", whole).put("wait", wait).put("spare", spare).put("leave", leave).put("icon", icon);
            JSONArray a = new JSONArray();
            for (Server v : servers) {
                a.put(new JSONObject().put("id", v.id).put("name", v.name).put("source", v.source).put("sub", v.sub).put("kind", v.kind).put("delay", v.delay));
            }
            j.put("servers", a);
            a = new JSONArray();
            for (Sub v : subs) {
                a.put(new JSONObject().put("id", v.id).put("url", v.url).put("name", v.name).put("info", v.info).put("updated", v.updated));
            }
            j.put("subs", a);
            // целиком в новый файл и потом на место старого: служба в другом процессе не прочитает половину
            try (FileOutputStream out = new FileOutputStream(fresh)) {
                out.write(j.toString().getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (!fresh.renameTo(f)) throw new java.io.IOException("rename");
        } catch (Exception e) {
            android.util.Log.e("sgvpn", "store", e);
        }
    }

    Server server(String id) {
        for (Server s : servers) if (s.id.equals(id)) return s;
        return null;
    }

    Server chosen() {
        Server s = server(chosen);
        return s != null || servers.isEmpty() ? s : servers.get(0);
    }

    /** Кого пробовать: выбранный, потом запасные, самые быстрые первыми. */
    ArrayList<Server> order(int max) {
        ArrayList<Server> out = new ArrayList<>();
        Server first = chosen();
        if (first == null) return out;
        out.add(first);
        if (!spare) return out;
        ArrayList<Server> rest = new ArrayList<>(servers);
        rest.remove(first);
        java.util.Collections.sort(rest, (a, b) -> Integer.compare(rank(a), rank(b)));
        for (Server s : rest) if (out.size() < max) out.add(s);
        return out;
    }

    private static int rank(Server s) {
        return s.delay > 0 ? s.delay : s.delay == 0 ? 100_000 : 1_000_000;
    }
}

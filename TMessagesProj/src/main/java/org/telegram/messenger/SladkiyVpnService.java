package org.telegram.messenger;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * SladkiyGram 12.0: сам VPN. Живёт в отдельном процессе :sgvpn, поэтому его сбой не роняет переписку.
 * Адреса и ключи никуда не пишет, наружу ходит только к серверу из ключа и за проверкой связи.
 */
public class SladkiyVpnService extends VpnService {

    static final String CONNECT = "sladkiy.vpn.CONNECT", DISCONNECT = "sladkiy.vpn.DISCONNECT", TALK = "sladkiy.vpn.TALK", FORCE = "force";

    // разговор с приложением
    static final int HELLO = 1, STATE = 2, STATS = 3, PROBE = 4, PROBED = 5, FRONT = 6, AWAY = 7, STOP = 8;

    private static final String CHANNEL = "sladkiy_vpn";
    private static final int NOTIFICATION = 7_120;
    /** Страницы для проверки связи: пустой ответ, без личных данных. */
    private static final String[] PAGES = {"https://www.gstatic.com/generate_204", "https://telegram.org/robots.txt"};
    private static final long[] RETRY = {5_000, 15_000, 30_000, 60_000};
    private static final int WATCH = 60_000, SPARES = 5;

    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler work;
    private ExecutorService probes;
    private ConnectivityManager networks;
    private ConnectivityManager.NetworkCallback watcher;

    /** Хотят ли, чтобы VPN работал. Меняется с любого потока, номер попытки отменяет начатое. */
    private volatile boolean wanted;
    private volatile int run;

    private ParcelFileDescriptor tun;
    private volatile Network under;
    private int fails, misses;
    private volatile boolean front = true;
    private final Object watching = new Object();

    private volatile int state = SladkiyVpn.OFF;
    private volatile String serverId = "", serverName = "", note = "";
    private volatile long since;
    private volatile int delay;
    private volatile boolean onlyIPv4 = true, byHand;

    private Messenger app;
    private final Messenger talk = new Messenger(new Handler(Looper.getMainLooper(), this::onMessage));

    @Override
    public void onCreate() {
        super.onCreate();
        SladkiyVpnCore.service = this;
        thread = new HandlerThread("sgvpn");
        thread.start();
        work = new Handler(thread.getLooper());
        networks = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        watchNetworks();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return intent != null && TALK.equals(intent.getAction()) ? talk.getBinder() : super.onBind(intent);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && DISCONNECT.equals(intent.getAction())) {
            off(true);
            return START_NOT_STICKY;
        }
        // CONNECT, запуск самой системой («Постоянная VPN») или возвращение после нехватки памяти
        foreground();
        if (intent == null) away(SladkiyVpnStore.load(this).leave); // приложения рядом может и не быть
        else main.removeCallbacks(leave);
        if (wanted && state != SladkiyVpn.FAILED && (intent == null || !intent.getBooleanExtra(FORCE, false))) {
            send(); // уже работает
            return START_STICKY;
        }
        wanted = true;
        byHand = false;
        fails = 0;
        restart(0);
        return START_STICKY;
    }

    /** Разрешение забрали: включился другой VPN. */
    @Override
    public void onRevoke() {
        note = "Включился другой VPN";
        off(true);
    }

    @Override
    public void onDestroy() {
        wanted = false;
        run++;
        try {
            if (watcher != null) networks.unregisterNetworkCallback(watcher);
        } catch (Exception ignore) {
        }
        work.post(this::down);
        thread.quitSafely(); // начатое увидит, что устарело, и закончится само
        if (probes != null) probes.shutdownNow();
        super.onDestroy();
    }

    // ---------- включение ----------

    private void restart(long after) {
        final int my = ++run;
        work.removeCallbacksAndMessages(null);
        work.postDelayed(() -> up(my), after);
    }

    private boolean stale(int my) {
        return !wanted || my != run;
    }

    private void up(int my) {
        if (stale(my)) return;
        if (!SladkiyVpnCore.load()) {
            set(SladkiyVpn.FAILED, "Движок VPN не загрузился");
            return;
        }
        SladkiyVpnStore store = SladkiyVpnStore.load(this);
        ArrayList<SladkiyVpnStore.Server> order = store.order(SPARES);
        if (order.isEmpty()) {
            note = "Нет ни одного сервера";
            off(false);
            return;
        }
        Network network = under;
        if (network == null) {
            down();
            set(SladkiyVpn.WAITING, "Нет интернета");
            return; // продолжит watchNetworks
        }
        String trouble = "";
        for (SladkiyVpnStore.Server s : order) {
            serverId = s.id;
            serverName = s.name;
            set(SladkiyVpn.CONNECTING, trouble.isEmpty() ? "" : "Пробую запасной сервер");
            String error;
            try {
                error = open(store, s, network, my);
            } catch (SladkiyVpnKey.Bad e) {
                error = e.getMessage();
            } catch (Throwable e) {
                error = "Не получилось включить VPN";
            }
            if (stale(my)) return;
            if (error == null) {
                fails = misses = 0;
                since = SystemClock.elapsedRealtime();
                set(SladkiyVpn.ON, "");
                later(my, WATCH);
                return;
            }
            if (trouble.isEmpty()) trouble = error;
        }
        down();
        SladkiyVpnStore.Server first = order.get(0);
        serverId = first.id;
        serverName = first.name;
        set(SladkiyVpn.FAILED, trouble);
        long wait = RETRY[Math.min(fails++, RETRY.length - 1)];
        work.postDelayed(() -> up(my), wait);
    }

    /** @return null, если сервер ответил, иначе причина для человека. */
    private String open(SladkiyVpnStore store, SladkiyVpnStore.Server s, Network network, int my) throws Exception {
        SladkiyVpnKey key = SladkiyVpnKey.read(s.source);
        String config = key.config(find(key, network), true);
        if (stale(my)) return "";
        Builder b = new Builder().setSession("SladkiyGram").setBlocking(false);
        boolean v4 = false, v6 = false;
        if (key.wireguard) {
            b.setMtu(key.mtu);
            for (String a : key.addresses.split(",")) {
                int slash = a.indexOf('/');
                InetAddress ip = InetAddress.getByName(slash < 0 ? a : a.substring(0, slash));
                boolean four = ip instanceof Inet4Address;
                b.addAddress(ip, slash < 0 ? (four ? 32 : 128) : Integer.parseInt(a.substring(slash + 1)));
                v4 |= four;
                v6 |= !four;
            }
            for (String r : key.routes.split(",")) {
                int slash = r.indexOf('/');
                InetAddress ip = InetAddress.getByName(slash < 0 ? r : r.substring(0, slash));
                boolean four = ip instanceof Inet4Address;
                if (four ? !v4 : !v6) continue;
                int bits = slash < 0 ? (four ? 32 : 128) : Integer.parseInt(r.substring(slash + 1));
                b.addRoute(net(ip, bits), bits);
            }
            boolean named = false;
            for (String d : key.dns.split(",")) {
                if (d.isEmpty() || !SladkiyVpnKey.isAddress(d) || d.indexOf(':') >= 0 && !v6) continue;
                b.addDnsServer(d);
                named = true;
            }
            if (!named) b.addDnsServer("1.1.1.1");
        } else {
            v4 = true;
            b.setMtu(1500).addAddress(SladkiyVpnKey.TUN_ADDRESS, 30).addRoute("0.0.0.0", 0).addDnsServer(SladkiyVpnKey.TUN_DNS);
        }
        // семейства адресов, которого у сервера нет, у приложений тоже нет: мимо VPN оно не пойдёт
        if (!store.whole) b.addAllowedApplication(getPackageName());
        if (Build.VERSION.SDK_INT >= 29) b.setMetered(false);
        PendingIntent open = openApp();
        if (open != null) b.setConfigureIntent(open);
        ParcelFileDescriptor next = b.establish();
        if (next == null) return "Нет разрешения на VPN";
        ParcelFileDescriptor old = tun;
        SladkiyVpnCore.stop();
        tun = next;
        close(old);
        onlyIPv4 = !v6;
        if (stale(my)) return "";
        String error = SladkiyVpnCore.start(next.dup().detachFd(), config, key.wireguard);
        if (error != null) return "Сервер с таким ключом не запускается";
        int ms = check(6_000); // две страницы по очереди, поэтому второй круг не нужен
        if (ms < 0) return key.insecure ? "Сервер не отвечает. В ключе отключена проверка сертификата, а без неё нельзя: попроси новый ключ" : "Сервер не отвечает";
        delay = ms;
        return null;
    }

    private static InetAddress net(InetAddress ip, int bits) throws Exception {
        byte[] b = ip.getAddress();
        for (int i = bits; i < b.length * 8; i++) b[i / 8] &= (byte) ~(128 >> i % 8);
        return InetAddress.getByAddress(b);
    }

    private void down() {
        quiet();
        close(tun);
        tun = null;
    }

    private static void quiet() {
        try {
            SladkiyVpnCore.stop();
        } catch (UnsatisfiedLinkError ignore) { // движок ещё не загружали
        }
    }

    private static void close(ParcelFileDescriptor f) {
        try {
            if (f != null) f.close();
        } catch (Exception ignore) {
        }
    }

    private void off(boolean hand) {
        wanted = false;
        byHand = hand;
        run++;
        main.removeCallbacks(leave);
        work.removeCallbacksAndMessages(null);
        work.post(() -> {
            down();
            since = 0;
            set(SladkiyVpn.OFF, note);
            note = "";
            main.post(() -> {
                if (!wanted) ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(NOTIFICATION);
            });
        });
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    // ---------- связь ----------

    /** Сеть под VPN: Wi‑Fi или мобильная. Сменилась — переподключаемся сразу, а не ждём, пока старые соединения отвалятся. */
    private void watchNetworks() {
        watcher = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                main.post(() -> {
                    Network best = Build.VERSION.SDK_INT >= 31 ? network : other(null); // старые версии называют все сети подряд, а не лучшую
                    if (best == null || best.equals(under)) return;
                    under = best;
                    if (wanted) restart(state == SladkiyVpn.ON ? 700 : 200);
                });
            }

            @Override
            public void onLost(Network network) {
                main.post(() -> {
                    if (!network.equals(under)) return;
                    under = other(network);
                    if (wanted) restart(under == null ? 1_500 : 200);
                });
            }
        };
        NetworkRequest request = new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build();
        try {
            if (Build.VERSION.SDK_INT >= 31) networks.registerBestMatchingNetworkCallback(request, watcher, main);
            else networks.registerNetworkCallback(request, watcher);
        } catch (Exception ignore) {
        }
        if (under == null) under = other(null);
    }

    private Network other(Network except) {
        Network found = null;
        try {
            for (Network n : networks.getAllNetworks()) {
                NetworkCapabilities c = networks.getNetworkCapabilities(n);
                if (n.equals(except) || c == null || c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) || !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue;
                if (found == null || c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) found = n;
            }
        } catch (Exception ignore) {
        }
        return found;
    }

    /** Адреса серверов ищем в обычной сети: через VPN их искать ещё нечем. */
    private Map<String, List<String>> find(SladkiyVpnKey key, Network network) throws SladkiyVpnKey.Bad {
        HashMap<String, List<String>> out = new HashMap<>();
        for (String host : key.hosts()) {
            ArrayList<String> found = new ArrayList<>();
            try {
                for (InetAddress a : network.getAllByName(host)) {
                    if (a.isLoopbackAddress() || a.isAnyLocalAddress()) continue; // так отвечает провайдер, который прячет сайт
                    if (a instanceof Inet4Address) found.add(0, a.getHostAddress());
                    else found.add(a.getHostAddress().replaceAll("%.*", ""));
                }
            } catch (Exception ignore) {
            }
            if (found.isEmpty()) found = ask(host, network);
            if (found.isEmpty()) throw new SladkiyVpnKey.Bad("Не получилось найти адрес сервера " + host);
            out.put(host, found);
        }
        return out;
    }

    /** Обычный DNS не ответил, спрашиваем по HTTPS. */
    private static ArrayList<String> ask(String host, Network network) {
        ArrayList<String> out = new ArrayList<>();
        for (String dns : new String[]{"https://1.1.1.1/dns-query", "https://8.8.8.8/resolve"}) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) network.openConnection(new URL(dns + "?type=A&name=" + java.net.URLEncoder.encode(java.net.IDN.toASCII(host), "UTF-8")));
                c.setConnectTimeout(4_000);
                c.setReadTimeout(4_000);
                c.setRequestProperty("Accept", "application/dns-json");
                byte[] b = new byte[16_384];
                int n = 0;
                try (InputStream in = c.getInputStream()) {
                    for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r;
                }
                JSONArray a = new JSONObject(new String(b, 0, n, "UTF-8")).optJSONArray("Answer");
                for (int i = 0; a != null && i < a.length(); i++) {
                    if (a.getJSONObject(i).optInt("type") == 1) out.add(a.getJSONObject(i).optString("data"));
                }
                if (!out.isEmpty()) return out;
            } catch (Exception ignore) {
            } finally {
                if (c != null) c.disconnect();
            }
        }
        return out;
    }

    /** Открывает пустую страницу именно через наш VPN. @return задержка или -1 */
    private int check(int timeout) {
        Network vpn = null;
        for (int i = 0; i < 30 && vpn == null; i++) {
            for (Network n : networks.getAllNetworks()) {
                NetworkCapabilities c = networks.getNetworkCapabilities(n);
                if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) vpn = n;
            }
            if (vpn == null) SystemClock.sleep(100);
        }
        if (vpn == null) return -1;
        for (String page : PAGES) {
            int best = -1;
            for (int i = 0; i < 2; i++) { // второй раз по готовому соединению: это и есть задержка
                long start = SystemClock.elapsedRealtime();
                if (!load(vpn, page, timeout)) break;
                int ms = (int) Math.max(1, SystemClock.elapsedRealtime() - start);
                best = best < 0 ? ms : Math.min(best, ms);
            }
            if (best > 0 || !wanted) return best;
        }
        return -1;
    }

    private static boolean load(Network network, String page, int timeout) {
        try {
            HttpURLConnection c = (HttpURLConnection) network.openConnection(new URL(page));
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "Mozilla/5.0");
            boolean ok = c.getResponseCode() > 0;
            InputStream in = c.getErrorStream() != null ? c.getErrorStream() : c.getInputStream();
            if (in != null) {
                byte[] b = new byte[2048];
                while (in.read(b) > 0) ;
                in.close();
            }
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    /** Пока приложение открыто, раз в минуту смотрим, жив ли сервер. */
    private void watch(int my) {
        if (stale(my)) return;
        if (front) {
            int ms = check(8_000);
            if (stale(my)) return;
            if (ms > 0) {
                misses = 0;
                delay = ms;
                send();
            } else if (++misses >= 2) {
                misses = 0;
                up(my);
                return;
            }
        }
        later(my, misses > 0 ? 5_000 : WATCH);
    }

    private void later(int my, long ms) {
        work.removeCallbacksAndMessages(watching);
        work.postAtTime(() -> watch(my), watching, SystemClock.uptimeMillis() + ms);
    }

    // ---------- проверка серверов из списка ----------

    private void probe(String[] ids, Messenger to) {
        if (probes == null) probes = Executors.newFixedThreadPool(5);
        final SladkiyVpnStore store = SladkiyVpnStore.load(this);
        for (String id : ids) {
            final SladkiyVpnStore.Server s = store.server(id);
            if (s == null) continue;
            probes.execute(() -> {
                long ms = -1;
                try {
                    Network network = under;
                    if (network != null && SladkiyVpnCore.load()) {
                        SladkiyVpnKey key = SladkiyVpnKey.read(s.source);
                        String ip = "";
                        if (key.wireguard) {
                            for (InetAddress a : network.getAllByName(new URL(PAGES[0]).getHost())) {
                                if (a instanceof Inet4Address) ip = a.getHostAddress();
                            }
                        }
                        ms = SladkiyVpnCore.probe(key.config(find(key, network), false), key.wireguard, key.addresses, PAGES[0], ip, 7_000);
                    }
                } catch (Throwable ignore) {
                }
                Bundle b = new Bundle();
                b.putString("id", s.id);
                b.putInt("ms", (int) ms);
                post(to, PROBED, b);
            });
        }
    }

    // ---------- разговор с приложением ----------

    private boolean onMessage(Message m) {
        if (m.sendingUid != android.os.Process.myUid()) return true;
        switch (m.what) {
            case HELLO:
                app = m.replyTo;
                try {
                    app.getBinder().linkToDeath(() -> main.post(() -> { // приложение выгрузили: считаем, что из него вышли
                        if (wanted) away(SladkiyVpnStore.load(this).leave);
                    }), 0);
                } catch (Exception ignore) {
                }
                send();
                break;
            case STATS:
                Bundle b = new Bundle();
                long[] t = {0, 0};
                try {
                    if (state == SladkiyVpn.ON) t = SladkiyVpnCore.traffic();
                } catch (UnsatisfiedLinkError ignore) {
                }
                b.putLongArray("traffic", t);
                post(m.replyTo, STATS, b);
                break;
            case PROBE:
                probe(m.getData().getStringArray("ids"), m.replyTo);
                break;
            case FRONT:
                main.removeCallbacks(leave);
                boolean back = !front;
                front = true;
                if (!back || !wanted) break;
                if (state == SladkiyVpn.ON) later(run, 0); // пока приложение было закрыто, сервер мог замолчать
                else if (state == SladkiyVpn.FAILED) {
                    fails = 0;
                    restart(0);
                }
                break;
            case AWAY:
                away(m.arg1);
                break;
            case STOP:
                off(true);
                break;
        }
        return true;
    }

    private void away(int minutes) {
        front = false;
        main.removeCallbacks(leave);
        if (Build.VERSION.SDK_INT >= 29 && isAlwaysOn()) return; // в настройках Android выбрано держать всегда
        if (minutes >= 0) main.postDelayed(leave, Math.max(20_000, minutes * 60_000L)); // мигом не выключаем: вдруг выбирают фото в другом приложении
    }

    private final Runnable leave = () -> off(false);

    private void post(Messenger to, int what, Bundle data) {
        try {
            Message m = Message.obtain(null, what);
            m.setData(data);
            if (to != null) to.send(m);
        } catch (Exception ignore) {
        }
    }

    private void set(int next, String text) {
        state = next;
        note = text;
        send();
        if (next != SladkiyVpn.OFF && wanted) {
            try {
                ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION, notification());
            } catch (Exception ignore) {
            }
        }
    }

    private void send() {
        Bundle b = new Bundle();
        b.putInt("state", state);
        b.putString("id", serverId);
        b.putString("name", serverName);
        b.putString("note", note);
        b.putLong("since", since);
        b.putInt("delay", delay);
        b.putBoolean("v4", onlyIPv4);
        b.putBoolean("hand", byHand);
        main.post(() -> post(app, STATE, b));
    }

    // ---------- уведомление ----------

    private void foreground() {
        NotificationManager m = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CHANNEL, "VPN", NotificationManager.IMPORTANCE_LOW);
            c.setShowBadge(false);
            m.createNotificationChannel(c);
        }
        for (int type : Build.VERSION.SDK_INT >= 34 ? new int[]{ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE} : new int[]{0}) {
            try {
                if (type != 0) startForeground(NOTIFICATION, notification(), type);
                else startForeground(NOTIFICATION, notification());
                return;
            } catch (Exception e) {
                android.util.Log.e("sgvpn", "foreground", e); // VPN работает и без уведомления, просто система может выгрузить его раньше
            }
        }
    }

    private Notification notification() {
        String title, text = serverName;
        switch (state) {
            case SladkiyVpn.ON:
                title = "VPN включён";
                break;
            case SladkiyVpn.FAILED:
                title = "VPN не включился";
                text = note;
                break;
            case SladkiyVpn.WAITING:
                title = "VPN ждёт интернет";
                break;
            default:
                title = "Включаю VPN";
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.outline_shield_check).setContentTitle(title).setContentText(text).setOngoing(true).setShowWhen(false)
                .setContentIntent(openApp()).setCategory(Notification.CATEGORY_SERVICE);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, SladkiyVpnService.class).setAction(DISCONNECT), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        b.addAction(new Notification.Action.Builder(null, "Выключить", stop).build());
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    private PendingIntent openApp() {
        Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
        return i == null ? null : PendingIntent.getActivity(this, 2, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}

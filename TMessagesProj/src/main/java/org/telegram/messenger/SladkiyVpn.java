package org.telegram.messenger;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.SystemClock;
import android.util.Base64;

import org.telegram.messenger.voip.VoIPService;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.Components.ForegroundDetector;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * SladkiyGram 12.0: VPN внутри приложения. Здесь список серверов, включение при входе и разговор со службой
 * ({@link SladkiyVpnService}), которая работает в своём процессе. Своих серверов нет: ключ приносит человек.
 */
public final class SladkiyVpn {

    public static final int OFF = 0, CONNECTING = 1, ON = 2, WAITING = 3, FAILED = 4;

    public static final int[] LEAVE = {0, 1, 5, 30, -1};
    public static final String[] LEAVE_NAMES = {"Сразу", "Через минуту", "Через 5 минут", "Через полчаса", "Не выключать"};

    private static final int MAX_SERVERS = 300;
    private static final long DAY = 24 * 60 * 60_000L, FORGET_HAND = 60_000L;

    /** Что показывает экран. */
    public static final class Server {
        public final String id, name, kind, sub;
        public final int delay;
        public final boolean chosen;

        Server(SladkiyVpnStore.Server s, boolean chosen) {
            id = s.id;
            name = s.name;
            kind = s.kind;
            sub = s.sub;
            delay = s.delay;
            this.chosen = chosen;
        }
    }

    public static final class Sub {
        public final String id, name, info;

        Sub(SladkiyVpnStore.Sub s) {
            id = s.id;
            name = s.name;
            info = s.info;
        }
    }

    private static SladkiyVpnStore store;
    private static volatile boolean waits, has;

    private static volatile int state = OFF;
    private static volatile boolean onlyIPv4, foreign;
    private static String serverId = "", serverName = "", note = "";
    private static long since, rx, tx, trafficAt, leftAt;
    private static int delay;
    private static boolean handOff, inited, bound, watching;
    private static Messenger service, prober;
    private static ArrayList<String> toProbe;
    private static final HashSet<String> probing = new HashSet<>();

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Messenger inbox = new Messenger(new Handler(Looper.getMainLooper(), SladkiyVpn::onMessage));

    private static synchronized SladkiyVpnStore store() {
        if (store == null) {
            store = SladkiyVpnStore.load(ApplicationLoader.applicationContext);
            sync();
        }
        return store;
    }

    private static void sync() {
        waits = store.wait;
        has = !store.servers.isEmpty();
    }

    private static void save() {
        store().save(ApplicationLoader.applicationContext);
        sync();
        notifyChanged();
    }

    // ---------- жизнь приложения ----------

    /** Зовётся один раз при запуске клиента, до первого экрана. */
    static void init() {
        if (inited) return;
        inited = true;
        try {
            start();
        } catch (Throwable e) { // без VPN приложение всё равно должно открыться
            FileLog.e(e);
        }
    }

    private static void start() {
        store();
        ForegroundDetector.getInstance().addListener(new ForegroundDetector.Listener() {
            @Override
            public void onBecameForeground() {
                enter();
            }

            @Override
            public void onBecameBackground() {
                leave();
            }
        });
        if (has) link();
    }

    private static void enter() {
        main.removeCallbacks(leaveLater);
        if (!has) return;
        link();
        if (leftAt == 0 || SystemClock.elapsedRealtime() - leftAt > FORGET_HAND) handOff = false;
        if (state != OFF) {
            tell(service, SladkiyVpnService.FRONT, 0);
        } else if (store().auto && !handOff && !foreign() && permission() == null) {
            connect(false);
        }
        main.removeCallbacks(refreshSubs);
        main.postDelayed(refreshSubs, 8_000); // пусть сначала включится VPN: сайт подписки без него может не открыться
    }

    private static void leave() {
        leftAt = SystemClock.elapsedRealtime();
        main.removeCallbacks(leaveLater);
        leaveLater.run();
    }

    /** Разговор и музыку не обрываем: ждём, пока закончатся. */
    private static final Runnable leaveLater = new Runnable() {
        @Override
        public void run() {
            if (state == OFF) return;
            boolean busy = false;
            try {
                MediaController player = MediaController.getInstance();
                busy = VoIPService.getSharedInstance() != null || player.getPlayingMessageObject() != null && !player.isMessagePaused();
            } catch (Exception ignore) {
            }
            tell(service, SladkiyVpnService.AWAY, busy ? -1 : store().leave);
            if (busy) main.postDelayed(this, 60_000);
        }
    };

    // ---------- включение ----------

    /** Разрешение Android на VPN. @return окно, которое надо показать, или null, если разрешили раньше */
    public static Intent permission() {
        try {
            return VpnService.prepare(ApplicationLoader.applicationContext);
        } catch (Exception e) {
            FileLog.e(e);
            return new Intent();
        }
    }

    /** Работает чужой VPN. Сами его не выключаем. */
    public static boolean foreign() {
        if (state != OFF) return false;
        try {
            ConnectivityManager m = (ConnectivityManager) ApplicationLoader.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE);
            for (Network n : m.getAllNetworks()) {
                NetworkCapabilities c = m.getNetworkCapabilities(n);
                if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
            }
        } catch (Exception ignore) {
        }
        return false;
    }

    /** @param force переподключиться, даже если уже работает: выбран другой сервер или изменилась настройка */
    public static void connect(boolean force) {
        if (!has) return;
        handOff = false;
        link();
        Context context = ApplicationLoader.applicationContext;
        Intent i = new Intent(context, SladkiyVpnService.class).setAction(SladkiyVpnService.CONNECT).putExtra(SladkiyVpnService.FORCE, force);
        try {
            context.startService(i);
        } catch (Exception e) { // приложение не на экране, например нажали плитку в шторке
            try {
                androidx.core.content.ContextCompat.startForegroundService(context, i);
            } catch (Exception e2) {
                FileLog.e(e2);
                return;
            }
        }
        SladkiyVpnStore.Server s = store().chosen();
        if (s != null && (force || state == OFF || state == FAILED)) {
            serverId = s.id;
            serverName = s.name;
            change(CONNECTING, "");
        }
    }

    public static void disconnect() {
        handOff = true;
        leftAt = SystemClock.elapsedRealtime();
        if (service != null) {
            tell(service, SladkiyVpnService.STOP, 0);
            return;
        }
        try {
            Context context = ApplicationLoader.applicationContext;
            context.startService(new Intent(context, SladkiyVpnService.class).setAction(SladkiyVpnService.DISCONNECT));
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public static boolean active() {
        return state != OFF;
    }

    // ---------- что спрашивает приложение ----------

    public static int state() {
        return state;
    }

    public static boolean has() {
        return has;
    }

    /** Чаты ждут VPN: выбрано «Без VPN не подключаться», а он ещё не работает. */
    public static boolean blocks() {
        if (store == null) store();
        return waits && has && state != ON && !foreign;
    }

    /** Через VPN ходят только адреса IPv4, поэтому Telegram не должен пробовать другие. */
    public static boolean onlyIPv4() {
        return state == ON && onlyIPv4;
    }

    public static boolean iconVisible() {
        return has && store().icon;
    }

    public static String title() {
        switch (state) {
            case ON: return "VPN включён";
            case CONNECTING: return "Включаю VPN";
            case WAITING: return "Жду интернет";
            case FAILED: return "Не включился";
            default: return has ? "VPN выключен" : "Нужен ключ";
        }
    }

    /** Что писать вместо «Ожидание сети», пока чаты ждут VPN. */
    public static int waitTitle() {
        return state == FAILED ? R.string.sg_vpn_failed : state == OFF ? R.string.sg_vpn_off : R.string.sg_vpn_wait;
    }

    public static String note() {
        return note == null ? "" : note;
    }

    public static String serverName() {
        SladkiyVpnStore.Server s = state == OFF ? store().chosen() : store().server(serverId);
        return s != null ? s.name : serverName;
    }

    public static String serverId() {
        return serverId;
    }

    public static int delay() {
        return state == ON ? delay : 0;
    }

    /** Сколько работает, в секундах. */
    public static long seconds() {
        return state == ON && since > 0 ? (SystemClock.elapsedRealtime() - since) / 1000 : 0;
    }

    public static long received() {
        return rx;
    }

    public static long sent() {
        return tx;
    }

    /** Свежие цифры придут через уведомление sladkiyVpnChanged. */
    public static void askTraffic() {
        if (state == ON) tell(service, SladkiyVpnService.STATS, 0);
    }

    // ---------- настройки ----------

    public static boolean auto() {
        return store().auto;
    }

    public static void setAuto(boolean on) {
        store().auto = on;
        save();
    }

    public static boolean whole() {
        return store().whole;
    }

    public static void setWhole(boolean on) {
        store().whole = on;
        save();
        if (active()) connect(true);
    }

    public static boolean strict() {
        return store().wait;
    }

    public static void setStrict(boolean on) {
        store().wait = on;
        if (on) store.leave = -1; // иначе после выхода сообщения перестали бы приходить
        save();
        reconnect();
    }

    public static boolean spare() {
        return store().spare;
    }

    public static void setSpare(boolean on) {
        store().spare = on;
        save();
    }

    public static boolean icon() {
        return store().icon;
    }

    public static void setIcon(boolean on) {
        store().icon = on;
        save();
    }

    /** Место в {@link #LEAVE}. */
    public static int leaveIndex() {
        for (int i = 0; i < LEAVE.length; i++) if (LEAVE[i] == store().leave) return i;
        return 2;
    }

    public static void setLeaveIndex(int i) {
        store().leave = LEAVE[i];
        save();
    }

    // ---------- серверы ----------

    public static ArrayList<Server> servers() {
        ArrayList<Server> out = new ArrayList<>();
        SladkiyVpnStore.Server chosen = store().chosen();
        for (SladkiyVpnStore.Server s : store.servers) out.add(new Server(s, s == chosen));
        return out;
    }

    public static ArrayList<Sub> subs() {
        ArrayList<Sub> out = new ArrayList<>();
        for (SladkiyVpnStore.Sub s : store().subs) out.add(new Sub(s));
        return out;
    }

    public static void choose(String id) {
        if (id.equals(store().chosen)) return;
        store.chosen = id;
        save();
        if (active()) connect(true);
    }

    public static void rename(String id, String name) {
        SladkiyVpnStore.Server s = store().server(id);
        if (s == null || name.isEmpty()) return;
        s.name = name;
        save();
    }

    public static String source(String id) {
        SladkiyVpnStore.Server s = store().server(id);
        return s == null ? "" : s.source;
    }

    public static void remove(String id) {
        SladkiyVpnStore.Server s = store().server(id);
        if (s == null) return;
        boolean current = active() && id.equals(serverId);
        store.servers.remove(s);
        save();
        if (!has) disconnect();
        else if (current) connect(true);
    }

    public static void removeSub(String id) {
        boolean current = false;
        for (int i = store().servers.size() - 1; i >= 0; i--) {
            if (!store.servers.get(i).sub.equals(id)) continue;
            current |= active() && store.servers.get(i).id.equals(serverId);
            store.servers.remove(i);
        }
        for (int i = store.subs.size() - 1; i >= 0; i--) if (store.subs.get(i).id.equals(id)) store.subs.remove(i);
        save();
        if (!has) disconnect();
        else if (current) connect(true);
    }

    /** Похоже ли на ключ. Быстро и без разбора: спрашивают на каждое сообщение. */
    public static boolean looksLikeKey(CharSequence text) {
        if (text == null || text.length() < 16 || text.length() > 100_000) return false;
        String t = text.toString();
        for (String s : new String[]{"vless://", "vmess://", "trojan://", "ss://", "hysteria2://", "hy2://", "wireguard://", "vpn://", "ssconf://"}) {
            int at = t.indexOf(s);
            if (at >= 0 && (at == 0 || !Character.isLetterOrDigit(t.charAt(at - 1)))) return true;
        }
        return t.contains("[Interface]") && t.contains("PrivateKey");
    }

    /** Пункт меню сообщения «Подключить VPN». */
    public static final int OPTION = 0x5a4001;

    /** В сообщении ключ или файл с настройками VPN. */
    public static boolean hasKey(MessageObject m) {
        if (m == null || m.messageOwner == null) return false;
        if (looksLikeKey(m.messageOwner.message)) return true;
        String name = m.getDocument() == null ? null : FileLoader.getDocumentFileName(m.getDocument());
        return name != null && m.getDocument().size < 262_144 && (name.endsWith(".conf") || name.endsWith(".vpn"));
    }

    /** @return null, если файл ещё не скачан */
    public static String keyFrom(int account, MessageObject m) {
        if (looksLikeKey(m.messageOwner.message)) return m.messageOwner.message;
        java.io.File f = FileLoader.getInstance(account).getPathToMessage(m.messageOwner);
        if (f == null || !f.exists()) f = FileLoader.getInstance(account).getPathToAttach(m.getDocument(), true);
        if (f == null || !f.exists()) return null;
        try (InputStream in = new java.io.FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int r; (r = in.read(b)) > 0 && out.size() < 262_144; ) out.write(b, 0, r);
            return out.toString("UTF-8");
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    /**
     * Добавляет ключ, список ключей или подписку.
     * @param done получит null или причину, почему не вышло. Приходит в главном потоке
     */
    public static void add(String text, Utilities.Callback2<String, Integer> done) {
        final String t = text == null ? "" : text.trim();
        if (SladkiyVpnKey.isSubscription(t)) {
            for (SladkiyVpnStore.Sub s : store().subs) {
                if (s.url.equals(t)) {
                    refresh(s.id, done);
                    return;
                }
            }
            SladkiyVpnStore.Sub sub = new SladkiyVpnStore.Sub();
            sub.id = UUID.randomUUID().toString();
            sub.url = t;
            fetch(sub, true, done);
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            ArrayList<SladkiyVpnKey> keys = null;
            String error = null;
            try {
                keys = SladkiyVpnKey.readAll(t);
            } catch (SladkiyVpnKey.Bad e) {
                error = e.getMessage();
            } catch (Throwable e) {
                error = "Не получилось прочитать ключ";
            }
            final ArrayList<SladkiyVpnKey> found = keys;
            final String wrong = error;
            main.post(() -> {
                if (found == null) {
                    done.run(wrong, 0);
                    return;
                }
                int n = 0;
                String first = null;
                for (SladkiyVpnKey k : found) {
                    SladkiyVpnStore.Server same = null;
                    for (SladkiyVpnStore.Server s : store().servers) if (s.source.equals(k.source)) same = s;
                    if (same == null && store.servers.size() < MAX_SERVERS) {
                        same = server(k, "");
                        store.servers.add(same);
                        n++;
                    }
                    if (first == null && same != null) first = same.id;
                }
                boolean fresh = n > 0;
                if (first != null && (fresh || found.size() == 1)) store.chosen = first;
                save();
                link();
                done.run(null, n);
            });
        });
    }

    private static SladkiyVpnStore.Server server(SladkiyVpnKey k, String sub) {
        SladkiyVpnStore.Server s = new SladkiyVpnStore.Server();
        s.id = UUID.randomUUID().toString();
        s.name = k.name.isEmpty() ? k.host : k.name;
        s.kind = k.kind;
        s.source = k.source;
        s.sub = sub;
        return s;
    }

    // ---------- подписки ----------

    public static void refresh(String id, Utilities.Callback2<String, Integer> done) {
        for (SladkiyVpnStore.Sub s : store().subs) {
            if (s.id.equals(id)) {
                fetch(s, false, done);
                return;
            }
        }
    }

    private static final Runnable refreshSubs = () -> {
        long now = System.currentTimeMillis();
        for (SladkiyVpnStore.Sub s : new ArrayList<>(store().subs)) {
            if (now - s.updated < DAY || now - s.tried < DAY / 24) continue;
            s.tried = now;
            fetch(s, false, (error, n) -> {
            });
        }
    };

    private static void fetch(SladkiyVpnStore.Sub sub, boolean fresh, Utilities.Callback2<String, Integer> done) {
        final String url = sub.url.startsWith("ssconf://") ? "https://" + sub.url.substring(9) : sub.url;
        Utilities.globalQueue.postRunnable(() -> {
            String error = null, title = "", info = "";
            ArrayList<SladkiyVpnKey> keys = null;
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(12_000);
                c.setReadTimeout(12_000);
                c.setRequestProperty("User-Agent", "SladkiyGram/" + SladkiyJs.VERSION);
                int code = c.getResponseCode();
                if (code != 200) throw new SladkiyVpnKey.Bad("Подписка не открылась, сайт ответил " + code);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] b = new byte[16_384];
                    for (int r; (r = in.read(b)) > 0; ) {
                        out.write(b, 0, r);
                        if (out.size() > 2_000_000) throw new SladkiyVpnKey.Bad("Подписка слишком большая");
                    }
                }
                keys = SladkiyVpnKey.readAll(SladkiyVpnKey.text(out.toByteArray()));
                title = subTitle(c.getHeaderField("profile-title"));
                info = subInfo(c.getHeaderField("subscription-userinfo"));
            } catch (SladkiyVpnKey.Bad e) {
                error = e.getMessage();
            } catch (Throwable e) {
                error = "Подписка не открылась";
            } finally {
                if (c != null) c.disconnect();
            }
            final String wrong = error, name = title.isEmpty() ? hostOf(url) : title, about = info;
            final ArrayList<SladkiyVpnKey> found = keys;
            main.post(() -> {
                if (found == null || found.isEmpty()) {
                    done.run(wrong == null ? "В подписке нет серверов" : wrong, 0);
                    return;
                }
                if (!fresh && !store().subs.contains(sub)) return; // пока грузилась, её удалили
                sub.name = name;
                sub.info = about;
                sub.updated = System.currentTimeMillis();
                if (fresh) store().subs.add(sub);
                merge(sub, found);
                if (fresh) for (SladkiyVpnStore.Server s : store.servers) if (s.sub.equals(sub.id)) {
                    store.chosen = s.id;
                    break;
                }
                save();
                link();
                done.run(null, found.size());
            });
        });
    }

    /** Новый список вместо старого. Выбор и задержки остаются у тех же серверов, даже если ключ сменился, а название нет. */
    private static void merge(SladkiyVpnStore.Sub sub, List<SladkiyVpnKey> keys) {
        ArrayList<SladkiyVpnStore.Server> old = new ArrayList<>();
        for (SladkiyVpnStore.Server s : store.servers) if (s.sub.equals(sub.id)) old.add(s);
        int at = old.isEmpty() ? store.servers.size() : store.servers.indexOf(old.get(0));
        SladkiyVpnStore.Server chosen = store.chosen();
        boolean lost = chosen != null && old.contains(chosen);
        store.servers.removeAll(old);
        at = Math.min(at, store.servers.size());
        for (SladkiyVpnKey k : keys) {
            if (store.servers.size() >= MAX_SERVERS) break;
            SladkiyVpnStore.Server s = server(k, sub.id), was = null;
            for (SladkiyVpnStore.Server o : old) if (o.source.equals(s.source)) was = o;
            if (was == null) for (SladkiyVpnStore.Server o : old) if (o.name.equals(s.name)) was = o;
            if (was != null) {
                old.remove(was);
                s.id = was.id;
                s.delay = was.delay;
                if (chosen != null && was.id.equals(chosen.id)) lost = false;
            }
            store.servers.add(at++, s);
        }
        if (lost) store.chosen = "";
    }

    private static String hostOf(String url) {
        try {
            return new URL(url).getHost();
        } catch (Exception e) {
            return "Подписка";
        }
    }

    private static String subTitle(String header) {
        if (header == null) return "";
        try {
            if (header.startsWith("base64:")) header = new String(Base64.decode(header.substring(7), Base64.DEFAULT), "UTF-8");
        } catch (Exception e) {
            return "";
        }
        header = header.trim();
        return header.length() > 40 ? header.substring(0, 40) : header;
    }

    /** upload=1; download=2; total=3; expire=4 → «осталось 40 ГБ, до 5 января». */
    private static String subInfo(String header) {
        if (header == null) return "";
        long used = 0, total = 0, expire = 0;
        for (String part : header.split(";")) {
            String[] kv = part.trim().split("=");
            if (kv.length != 2) continue;
            long v;
            try {
                v = (long) Double.parseDouble(kv[1].trim());
            } catch (Exception e) {
                continue;
            }
            switch (kv[0].trim()) {
                case "upload": case "download": used += v; break;
                case "total": total = v; break;
                case "expire": expire = v; break;
            }
        }
        String out = total > 0 ? "осталось " + AndroidUtilities.formatFileSize(Math.max(0, total - used)) : "";
        if (expire > 0) {
            boolean over = expire * 1000 < System.currentTimeMillis();
            String day = new java.text.SimpleDateFormat("d MMMM", new java.util.Locale("ru")).format(new java.util.Date(expire * 1000));
            out += (out.isEmpty() ? "" : ", ") + (over ? "закончилась " : "до ") + day;
        }
        return out;
    }

    // ---------- проверка задержки ----------

    public static boolean isProbing(String id) {
        return probing.contains(id);
    }

    public static void probe(List<Server> list) {
        ArrayList<String> ids = new ArrayList<>();
        for (Server s : list) if (probing.add(s.id)) ids.add(s.id);
        if (ids.isEmpty()) return;
        if (toProbe == null) toProbe = new ArrayList<>();
        toProbe.addAll(ids);
        if (prober != null) sendProbe();
        else ApplicationLoader.applicationContext.bindService(talk(), probeLink, Context.BIND_AUTO_CREATE);
        main.removeCallbacks(probeEnd);
        main.postDelayed(probeEnd, 40_000 + ids.size() * 2_000L); // на случай, если служба не ответила
        notifyChanged();
    }

    private static void sendProbe() {
        Bundle b = new Bundle();
        b.putStringArray("ids", toProbe.toArray(new String[0]));
        toProbe = null;
        Message m = Message.obtain(null, SladkiyVpnService.PROBE);
        m.setData(b);
        m.replyTo = inbox;
        try {
            prober.send(m);
        } catch (Exception e) {
            probeEnd.run();
        }
    }

    private static final Runnable probeEnd = () -> {
        probing.clear();
        toProbe = null;
        prober = null;
        try {
            ApplicationLoader.applicationContext.unbindService(SladkiyVpn.probeLink);
        } catch (Exception ignore) {
        }
        save();
    };

    private static final ServiceConnection probeLink = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            prober = new Messenger(binder);
            if (toProbe != null) sendProbe();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            prober = null;
        }
    };

    // ---------- разговор со службой ----------

    private static Intent talk() {
        return new Intent(ApplicationLoader.applicationContext, SladkiyVpnService.class).setAction(SladkiyVpnService.TALK);
    }

    /** Подписаны на службу всегда, но сами её не запускаем: соединение появится, когда она включится. */
    private static void link() {
        if (!watching) {
            watching = true;
            watchForeign();
        }
        if (bound) return;
        try {
            bound = ApplicationLoader.applicationContext.bindService(talk(), link, 0);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static final ServiceConnection link = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = new Messenger(binder);
            tell(service, SladkiyVpnService.HELLO, 0);
            tell(service, SladkiyVpnService.FRONT, 0);
            if (!ForegroundDetector.getInstance().isForeground()) leaveLater.run();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            change(OFF, state == ON || state == CONNECTING ? "VPN остановился" : note);
        }

        @Override
        public void onBindingDied(ComponentName name) {
            service = null;
            try {
                ApplicationLoader.applicationContext.unbindService(this);
            } catch (Exception ignore) {
            }
            bound = false;
            link();
        }
    };

    private static void tell(Messenger to, int what, int arg) {
        if (to == null) return;
        Message m = Message.obtain(null, what, arg, 0);
        m.replyTo = inbox;
        try {
            to.send(m);
        } catch (Exception ignore) { // служба уже выключилась, об этом скажет link
        }
    }

    private static boolean onMessage(Message m) {
        Bundle b = m.getData();
        switch (m.what) {
            case SladkiyVpnService.STATE:
                serverId = b.getString("id", "");
                serverName = b.getString("name", "");
                since = b.getLong("since");
                delay = b.getInt("delay");
                onlyIPv4 = b.getBoolean("v4");
                if (b.getBoolean("hand")) {
                    handOff = true;
                    if (ForegroundDetector.getInstance().isBackground()) leftAt = SystemClock.elapsedRealtime();
                }
                change(b.getInt("state"), b.getString("note", ""));
                break;
            case SladkiyVpnService.STATS:
                long[] t = b.getLongArray("traffic");
                if (t != null) {
                    rx = t[0];
                    tx = t[1];
                    trafficAt = SystemClock.elapsedRealtime();
                    notifyChanged();
                }
                break;
            case SladkiyVpnService.PROBED:
                SladkiyVpnStore.Server s = store().server(b.getString("id", ""));
                if (s != null) s.delay = b.getInt("ms");
                probing.remove(b.getString("id", ""));
                if (probing.isEmpty()) {
                    main.removeCallbacks(probeEnd);
                    probeEnd.run();
                } else notifyChanged();
                break;
        }
        return true;
    }

    private static void change(int next, String text) {
        int was = state;
        state = next;
        note = text;
        if (next != ON) rx = tx = 0;
        if ((was == ON) != (next == ON)) {
            org.webrtc.NetworkMonitorAutoDetect.sgOnlyVpn = next == ON;
            reconnect();
        } else if (was != next) titles();
        if (was != next) SladkiyVpnTile.refresh();
        notifyChanged();
    }

    private static void notifyChanged() {
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.sladkiyVpnChanged);
    }

    /** Старые соединения идут прежней дорогой, поэтому просим Telegram открыть новые. */
    private static void reconnect() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated() || a == UserConfig.selectedAccount) ConnectionsManager.getInstance(a).sgReconnect();
        }
        titles();
    }

    /** Надпись «Включаю VPN» вместо «Ожидание сети». */
    private static void titles() {
        if (waits && has) NotificationCenter.getInstance(UserConfig.selectedAccount).postNotificationName(NotificationCenter.didUpdateConnectionState);
    }

    /** Чужой VPN тоже считается: с ним «Без VPN не подключаться» чаты не держит. */
    private static void watchForeign() {
        try {
            ConnectivityManager m = (ConnectivityManager) ApplicationLoader.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE);
            m.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_VPN).removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), new ConnectivityManager.NetworkCallback() {
                private final HashSet<Network> all = new HashSet<>();

                @Override
                public void onAvailable(Network network) {
                    main.post(() -> set(all.add(network)));
                }

                @Override
                public void onLost(Network network) {
                    main.post(() -> set(all.remove(network)));
                }

                private void set(boolean changed) {
                    boolean now = !all.isEmpty() && state == OFF;
                    if (now == foreign) return;
                    foreign = now;
                    if (waits) reconnect();
                }
            });
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}

package org.telegram.messenger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/**
 * SladkiyGram 12.0: разбор ключа VPN. Чистая Java, без Android: проверяется на компьютере.
 * Понимает ссылки vless, vmess, trojan, ss, hysteria2 и wireguard, файлы .conf (WireGuard и AmneziaWG),
 * ключи vpn:// из AmneziaVPN, настройки Xray в JSON и списки из подписок.
 */
public final class SladkiyVpnKey {

    /** Ключ не подошёл. Текст показываем человеку как есть. */
    public static final class Bad extends Exception {
        Bad(String message) {
            super(message);
        }
    }

    /** Адреса внутри туннеля Xray. Имена сайтов спрашивают у DNS, запрос перехватывает сам движок. */
    public static final String TUN_ADDRESS = "172.19.0.1", TUN_DNS = "172.19.0.2";
    private static final int MAX = 512 * 1024, MAX_KEYS = 500;

    /** То, из чего ключ разобран: по нему же он разбирается снова. */
    public String source;
    public String name = "", kind = "", host = "";
    public int port;
    /** Ведёт движок WireGuard, а не Xray. */
    public boolean wireguard;
    /** В ключе просили не проверять сертификат. Движок так больше не умеет, проверяем всегда. */
    public boolean insecure;

    // WireGuard
    public String addresses = "", dns = "", routes = "";
    public int mtu;
    private String deviceLines = "", peerLines = "";

    // Xray: первым стоит сам сервер, дальше то, на что он ссылается
    private JSONArray outbounds;

    private SladkiyVpnKey() {
    }

    // ---------- чтение ----------

    /** Один ключ. */
    public static SladkiyVpnKey read(String text) throws Bad {
        ArrayList<SladkiyVpnKey> all = readAll(text);
        return all.get(0);
    }

    /** Ссылка на список серверов, а не сам ключ. */
    public static boolean isSubscription(String text) {
        String s = text == null ? "" : text.trim();
        String low = s.toLowerCase(Locale.ROOT);
        return (low.startsWith("https://") || low.startsWith("http://") || low.startsWith("ssconf://")) && s.indexOf('\n') < 0 && s.indexOf(' ') < 0;
    }

    /** Все ключи из текста: ссылки по строкам, список из подписки, файл .conf или JSON. */
    public static ArrayList<SladkiyVpnKey> readAll(String text) throws Bad {
        if (text == null || text.trim().isEmpty()) throw new Bad("Здесь пусто");
        if (text.length() > MAX) throw new Bad("Слишком большой файл");
        String s = text.trim();
        if (s.charAt(0) == '\uFEFF') s = s.substring(1).trim();
        ArrayList<SladkiyVpnKey> out = new ArrayList<>();
        Bad first = null;
        try {
            if (s.startsWith("{") || s.startsWith("[{") || s.startsWith("[\n") || s.startsWith("[ ")) {
                return json(s);
            }
            if (s.contains("[Interface]") || s.contains("[interface]")) {
                out.add(conf(s, ""));
                return out;
            }
            if (!s.contains("://")) {
                String list = decode(s);
                if (list == null || !list.contains("://") && !list.trim().startsWith("{")) throw new Bad("Это не похоже на ключ VPN");
                return readAll(list);
            }
            for (String line : s.split("[\\r\\n]+")) {
                line = fromKey(line.trim());
                if (!line.contains("://") || line.startsWith("#") || line.startsWith("//")) continue;
                try {
                    out.add(link(line));
                } catch (Bad e) {
                    if (first == null) first = e;
                }
                if (out.size() >= MAX_KEYS) break;
            }
        } catch (JSONException e) {
            throw new Bad("Файл настроек повреждён");
        }
        if (out.isEmpty()) throw first != null ? first : new Bad("Это не похоже на ключ VPN");
        return out;
    }

    /** Ключ внутри сообщения: «Ваш ключ: vless://…». Название после решётки бывает с пробелами, поэтому берём строку до конца. */
    private static String fromKey(String line) {
        int best = -1;
        for (String scheme : new String[]{"vless://", "vmess://", "trojan://", "ss://", "hysteria2://", "hy2://", "wireguard://", "awg://", "vpn://"}) {
            for (int at = line.indexOf(scheme); at >= 0; at = line.indexOf(scheme, at + 1)) {
                if (at > 0 && Character.isLetterOrDigit(line.charAt(at - 1))) continue;
                if (best < 0 || at < best) best = at;
                break;
            }
        }
        if (best < 0) return line;
        char quote = best > 0 ? line.charAt(best - 1) : 0;
        int end = quote == '`' || quote == '"' ? line.indexOf(quote, best) : quote == '«' ? line.indexOf('»', best) : -1;
        return end < 0 ? line.substring(best) : line.substring(best, end);
    }

    private static SladkiyVpnKey link(String s) throws Bad, JSONException {
        String scheme = s.substring(0, s.indexOf("://")).toLowerCase(Locale.ROOT);
        try {
            SladkiyVpnKey key;
            switch (scheme) {
                case "vless":
                    key = vless(new Url(s));
                    break;
                case "vmess":
                    key = vmess(s);
                    break;
                case "trojan":
                    key = trojan(new Url(s));
                    break;
                case "ss":
                    key = shadowsocks(s);
                    break;
                case "hysteria2":
                case "hy2":
                    key = hysteria(new Url(s));
                    break;
                case "wireguard":
                case "wg":
                case "awg":
                    key = wireguardLink(new Url(s));
                    break;
                case "vpn":
                    key = amnezia(s.substring(6));
                    break;
                case "hysteria":
                    throw new Bad("Первая версия Hysteria не поддерживается, нужна вторая: hysteria2");
                case "tuic":
                case "ssr":
                case "naive+https":
                case "anytls":
                case "juicity":
                    throw new Bad("Ключи " + scheme + " не поддерживаются. Подойдут vless, vmess, trojan, ss, hysteria2 и WireGuard");
                case "tg":
                case "mtproto":
                    throw new Bad("Это прокси Telegram, а не VPN. Открой ссылку в любом чате, и он добавится сам");
                case "http":
                case "https":
                case "ssconf":
                    throw new Bad("Это ссылка на список серверов: добавь её одну, без других ключей");
                default:
                    throw new Bad("Ключи " + scheme + " не поддерживаются");
            }
            key.source = s;
            key.check();
            return key;
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            throw new Bad("В ключе ошибка: похоже, скопирован не целиком");
        }
    }

    private void check() throws Bad {
        if (host.isEmpty()) throw new Bad("В ключе нет адреса сервера");
        if (port <= 0 || port > 65535) throw new Bad("В ключе неверный порт");
        if (name.trim().isEmpty()) name = host;
        name = name.trim().replaceAll("[\\p{Cntrl}]+", " ");
        if (name.length() > 80) name = name.substring(0, 80);
    }

    // ---------- ссылки Xray ----------

    private static SladkiyVpnKey vless(Url u) throws Bad, JSONException {
        SladkiyVpnKey k = of(u, "VLESS");
        JSONObject user = new JSONObject().put("id", need(u.user, "номера пользователя")).put("encryption", u.get("encryption", "none"));
        String flow = u.get("flow", "");
        if (!flow.isEmpty()) user.put("flow", flow);
        JSONObject server = new JSONObject().put("address", k.host).put("port", k.port).put("users", new JSONArray().put(user));
        k.outbound("vless", new JSONObject().put("vnext", new JSONArray().put(server)), k.stream(u, "none"));
        return k;
    }

    private static SladkiyVpnKey trojan(Url u) throws Bad, JSONException {
        SladkiyVpnKey k = of(u, "Trojan");
        JSONObject server = new JSONObject().put("address", k.host).put("port", k.port).put("password", need(u.user, "пароля"));
        k.outbound("trojan", new JSONObject().put("servers", new JSONArray().put(server)), k.stream(u, "tls"));
        return k;
    }

    private static SladkiyVpnKey vmess(String s) throws Bad, JSONException {
        String body = s.substring(8);
        String text = decode(cut(body, '#'));
        if (text == null || !text.trim().startsWith("{")) { // новый вид ссылки, как у vless
            Url u = new Url(s);
            SladkiyVpnKey k = of(u, "VMess");
            k.vmessOut(need(u.user, "номера пользователя"), u.get("encryption", "auto"), 0, k.stream(u, "none"));
            return k;
        }
        JSONObject j = new JSONObject(text);
        LinkedHashMap<String, String> q = new LinkedHashMap<>();
        String net = j.optString("net", "tcp"), type = j.optString("type", "");
        q.put("type", net);
        q.put("security", j.optString("tls", ""));
        q.put("sni", j.optString("sni", ""));
        q.put("alpn", j.optString("alpn", ""));
        q.put("fp", j.optString("fp", ""));
        q.put("host", j.optString("host", ""));
        q.put("path", j.optString("path", ""));
        if ("grpc".equals(net)) {
            q.put("serviceName", j.optString("path", ""));
            q.put("authority", j.optString("host", ""));
            q.put("mode", type);
        } else if ("xhttp".equals(net) || "splithttp".equals(net)) {
            q.put("mode", type);
        } else {
            q.put("headerType", type);
            q.put("seed", j.optString("path", ""));
        }
        Url u = new Url(j.optString("add"), number(j.optString("port")), j.optString("ps"), q);
        SladkiyVpnKey k = of(u, "VMess");
        k.vmessOut(need(j.optString("id"), "номера пользователя"), j.optString("scy", "auto"), (int) number(j.optString("aid", "0")), k.stream(u, "none"));
        return k;
    }

    private void vmessOut(String id, String security, int alterId, JSONObject stream) throws Bad, JSONException {
        if (alterId > 0) throw new Bad("Это VMess старого образца (alterId), движок его больше не поддерживает");
        JSONObject user = new JSONObject().put("id", id).put("security", security.isEmpty() ? "auto" : security);
        JSONObject server = new JSONObject().put("address", host).put("port", port).put("users", new JSONArray().put(user));
        outbound("vmess", new JSONObject().put("vnext", new JSONArray().put(server)), stream);
    }

    private static SladkiyVpnKey shadowsocks(String s) throws Bad, JSONException {
        String body = s.substring(5), name = "";
        int hash = body.indexOf('#');
        if (hash >= 0) {
            name = decodeUrl(body.substring(hash + 1), false);
            body = body.substring(0, hash);
        }
        if (body.indexOf('@') < 0) { // старый вид: всё целиком в base64
            String plain = decode(cut(cut(body, '?'), '/'));
            if (plain == null || plain.indexOf('@') < 0) throw new Bad("В ключе ошибка: похоже, скопирован не целиком");
            int at = plain.lastIndexOf('@'), colon = plain.indexOf(':');
            body = encodeUrl(plain.substring(0, colon)) + ":" + encodeUrl(plain.substring(colon + 1, at)) + plain.substring(at);
        }
        Url u = new Url("ss://" + body);
        SladkiyVpnKey k = of(u, "Shadowsocks");
        k.name = name;
        String user = u.rawUser;
        if (user.indexOf(':') < 0) {
            String plain = decode(decodeUrl(user, false));
            if (plain == null || plain.indexOf(':') < 0) throw new Bad("В ключе не читаются шифр и пароль");
            user = plain;
        } else {
            user = decodeUrl(user, false);
        }
        String plugin = u.get("plugin", "");
        if (!plugin.isEmpty() && !"none".equals(plugin)) throw new Bad("Shadowsocks с дополнением " + cut(plugin, ';') + " не поддерживается");
        String method = user.substring(0, user.indexOf(':')).toLowerCase(Locale.ROOT);
        if (method.startsWith("rc4") || method.endsWith("-cfb") || method.endsWith("-ctr") || method.equals("chacha20") || method.equals("chacha20-ietf")) {
            throw new Bad("Шифр " + method + " устарел и небезопасен, движок его не поддерживает");
        }
        JSONObject server = new JSONObject().put("address", k.host).put("port", k.port)
                .put("method", method).put("password", user.substring(user.indexOf(':') + 1));
        k.outbound("shadowsocks", new JSONObject().put("servers", new JSONArray().put(server)), new JSONObject().put("network", "tcp"));
        return k;
    }

    private static SladkiyVpnKey hysteria(Url u) throws Bad, JSONException {
        SladkiyVpnKey k = of(u, "Hysteria 2");
        if (k.port <= 0) k.port = 443;
        k.insecure = flag(u.get("insecure", ""));
        JSONObject tls = new JSONObject().put("serverName", u.get("sni", k.host)).put("alpn", new JSONArray().put("h3"));
        String pin = u.get("pinSHA256", "");
        if (!pin.isEmpty()) tls.put("pinnedPeerCertSha256", pin);
        JSONObject stream = new JSONObject().put("network", "hysteria").put("security", "tls").put("tlsSettings", tls)
                .put("hysteriaSettings", new JSONObject().put("version", 2).put("auth", u.user));
        JSONObject mask = new JSONObject();
        String obfs = u.get("obfs", "");
        if ("salamander".equals(obfs)) {
            mask.put("udp", new JSONArray().put(new JSONObject().put("type", "salamander")
                    .put("settings", new JSONObject().put("password", u.get("obfs-password", "")))));
        } else if (!obfs.isEmpty() && !"none".equals(obfs)) {
            throw new Bad("Маскировка " + obfs + " в этом ключе не поддерживается");
        }
        String ports = u.get("mport", u.ports);
        if (!ports.isEmpty()) {
            mask.put("quicParams", new JSONObject().put("udpHop", new JSONObject().put("ports", ports).put("interval", "15-30")));
        }
        if (mask.length() > 0) stream.put("finalmask", mask);
        k.outbound("hysteria", new JSONObject().put("version", 2).put("address", k.host).put("port", k.port), stream);
        return k;
    }

    /** Способ связи: общий для vless, vmess и trojan. */
    private JSONObject stream(Url u, String securityByDefault) throws Bad, JSONException {
        String net = u.get("type", "tcp").toLowerCase(Locale.ROOT);
        if (net.isEmpty() || "raw".equals(net)) net = "tcp";
        String host = u.get("host", ""), path = u.get("path", "");
        JSONObject s = new JSONObject();
        String title = "";
        switch (net) {
            case "tcp":
                if ("http".equals(u.get("headerType", ""))) {
                    JSONObject request = new JSONObject().put("path", list(path.isEmpty() ? "/" : path));
                    if (!host.isEmpty()) request.put("headers", new JSONObject().put("Host", list(host)));
                    s.put("tcpSettings", new JSONObject().put("header", new JSONObject().put("type", "http").put("request", request)));
                    title = "HTTP";
                }
                break;
            case "ws":
                s.put("wsSettings", new JSONObject().put("path", path.isEmpty() ? "/" : path).put("host", host));
                title = "WebSocket";
                break;
            case "httpupgrade":
                s.put("httpupgradeSettings", new JSONObject().put("path", path.isEmpty() ? "/" : path).put("host", host));
                title = "HTTPUpgrade";
                break;
            case "grpc":
                s.put("grpcSettings", new JSONObject().put("serviceName", u.get("serviceName", "")).put("authority", u.get("authority", ""))
                        .put("multiMode", "multi".equals(u.get("mode", ""))));
                title = "gRPC";
                break;
            case "xhttp":
            case "splithttp":
                net = "xhttp";
                JSONObject x = new JSONObject().put("path", path.isEmpty() ? "/" : path).put("host", host).put("mode", u.get("mode", "auto"));
                String extra = u.get("extra", "");
                if (!extra.isEmpty()) x.put("extra", new JSONObject(extra));
                s.put("xhttpSettings", x);
                title = "XHTTP";
                break;
            case "kcp":
            case "mkcp":
                net = "kcp";
                s.put("kcpSettings", new JSONObject());
                JSONArray udp = new JSONArray();
                String header = u.get("headerType", "none"), seed = u.get("seed", "");
                if (!header.isEmpty() && !"none".equals(header)) udp.put(new JSONObject().put("type", "header-" + header));
                udp.put(seed.isEmpty() ? new JSONObject().put("type", "mkcp-original")
                        : new JSONObject().put("type", "mkcp-aes128gcm").put("settings", new JSONObject().put("password", seed)));
                s.put("finalmask", new JSONObject().put("udp", udp));
                title = "mKCP";
                break;
            case "h2":
            case "http":
            case "quic":
                throw new Bad("Способ связи " + net + " в этом ключе устарел, движок его больше не поддерживает");
            default:
                throw new Bad("Способ связи " + net + " не поддерживается");
        }
        s.put("network", net);

        String security = u.get("security", securityByDefault).toLowerCase(Locale.ROOT);
        String sni = u.get("sni", u.get("peer", "")), fp = u.get("fp", "");
        if ("reality".equals(security)) {
            s.put("security", "reality");
            s.put("realitySettings", new JSONObject().put("serverName", sni.isEmpty() ? this.host : sni).put("fingerprint", fp.isEmpty() ? "chrome" : fp)
                    .put("publicKey", need(u.get("pbk", ""), "открытого ключа Reality")).put("shortId", u.get("sid", ""))
                    .put("spiderX", u.get("spx", "")).put("mldsa65Verify", u.get("pqv", "")));
            title = title.isEmpty() ? "Reality" : "Reality, " + title;
        } else if ("tls".equals(security) || "xtls".equals(security)) {
            s.put("security", "tls");
            JSONObject tls = new JSONObject().put("serverName", !sni.isEmpty() ? sni : !host.isEmpty() ? cut(host, ',') : this.host);
            if (!fp.isEmpty()) tls.put("fingerprint", fp);
            String alpn = u.get("alpn", "");
            if (!alpn.isEmpty()) tls.put("alpn", list(alpn));
            String ech = u.get("ech", "");
            if (!ech.isEmpty()) tls.put("echConfigList", ech);
            String pin = u.get("pcs", ""), by = u.get("vcn", "");
            if (!pin.isEmpty()) tls.put("pinnedPeerCertSha256", pin);
            if (!by.isEmpty()) tls.put("verifyPeerCertByName", by);
            s.put("tlsSettings", tls);
            insecure = flag(u.get("allowInsecure", u.get("insecure", "")));
            title = title.isEmpty() ? "TLS" : title;
        } else {
            s.put("security", "none");
        }
        if (!title.isEmpty()) kind += ", " + title;
        return s;
    }

    private void outbound(String protocol, JSONObject settings, JSONObject stream) throws JSONException {
        outbounds = new JSONArray().put(new JSONObject().put("tag", "proxy").put("protocol", protocol)
                .put("settings", settings).put("streamSettings", stream));
    }

    // ---------- WireGuard и AmneziaWG ----------

    /** Маскировка AmneziaWG. Порядок важен только для чтения. */
    private static final String[] AWG = {"Jc", "Jmin", "Jmax", "S1", "S2", "S3", "S4", "H1", "H2", "H3", "H4", "I1", "I2", "I3", "I4", "I5"};

    private static SladkiyVpnKey conf(String text, String name) throws Bad {
        SladkiyVpnKey k = new SladkiyVpnKey();
        k.source = text;
        k.name = name;
        k.wireguard = true;
        LinkedHashMap<String, String> face = new LinkedHashMap<>();
        ArrayList<LinkedHashMap<String, String>> peers = new ArrayList<>();
        LinkedHashMap<String, String> now = null;
        for (String line : text.split("[\\r\\n]+")) {
            line = line.trim();
            if (line.startsWith("#") || line.startsWith(";")) {
                if (k.name.isEmpty() && line.toLowerCase(Locale.ROOT).startsWith("# name")) k.name = line.substring(line.indexOf('=') + 1).trim();
                continue;
            }
            if (line.equalsIgnoreCase("[Interface]")) now = face;
            else if (line.equalsIgnoreCase("[Peer]")) peers.add(now = new LinkedHashMap<>());
            else if (now != null && line.indexOf('=') > 0) {
                String key = line.substring(0, line.indexOf('=')).trim().toLowerCase(Locale.ROOT);
                String value = line.substring(line.indexOf('=') + 1).trim();
                if (!key.startsWith("i") || key.length() != 2) { // в I1–I5 решётка бывает частью значения
                    int note = value.indexOf(" #");
                    if (note >= 0) value = value.substring(0, note).trim();
                }
                String old = now.get(key);
                now.put(key, old == null || !key.equals("address") && !key.equals("allowedips") && !key.equals("dns") ? value : old + "," + value);
            }
        }
        if (peers.isEmpty()) throw new Bad("В файле нет сервера, раздела [Peer]");
        k.fill(face, peers);
        k.check();
        return k;
    }

    private void fill(Map<String, String> face, List<LinkedHashMap<String, String>> peers) throws Bad {
        StringBuilder device = new StringBuilder("private_key=").append(hexKey(face.get("privatekey"), "личного ключа")).append('\n');
        boolean masked = false;
        for (String p : AWG) {
            String v = face.get(p.toLowerCase(Locale.ROOT));
            if (v == null || v.isEmpty()) continue;
            boolean plain = "0".equals(v) || p.startsWith("H") && v.equals(p.substring(1)); // так выглядит обычный WireGuard
            masked |= !plain;
            if (!plain) device.append(p.toLowerCase(Locale.ROOT)).append('=').append(v).append('\n');
        }
        kind = masked ? "AmneziaWG" : "WireGuard";
        addresses = clean(face.get("address"));
        if (addresses.isEmpty()) throw new Bad("В файле нет своего адреса, строки Address");
        dns = clean(face.get("dns"));
        mtu = (int) number(face.get("mtu"));
        if (mtu < 1200 || mtu > 1500) mtu = 1280;
        deviceLines = device.append("replace_peers=true\n").toString();

        StringBuilder sb = new StringBuilder();
        for (LinkedHashMap<String, String> p : peers) {
            sb.append("public_key=").append(hexKey(p.get("publickey"), "открытого ключа сервера")).append('\n');
            String shared = p.get("presharedkey");
            if (shared != null && !shared.isEmpty()) sb.append("preshared_key=").append(hexKey(shared, "общего ключа")).append('\n');
            String end = p.get("endpoint");
            if (end == null || end.lastIndexOf(':') <= 0) throw new Bad("В файле нет адреса сервера, строки Endpoint");
            String h = bare(end.substring(0, end.lastIndexOf(':')).trim());
            int at = (int) number(end.substring(end.lastIndexOf(':') + 1));
            if (host.isEmpty()) {
                host = h;
                port = at;
            }
            sb.append("endpoint=\u0001").append(h).append('\u0001').append(at).append('\n'); // адрес подставит config()
            int alive = (int) number(p.get("persistentkeepalive"));
            sb.append("persistent_keepalive_interval=").append(alive > 0 && alive < 65536 ? alive : 25).append('\n');
            sb.append("replace_allowed_ips=true\n");
            String allowed = clean(p.get("allowedips"));
            if (allowed.isEmpty()) allowed = "0.0.0.0/0,::/0";
            for (String ip : allowed.split(",")) sb.append("allowed_ip=").append(ip).append('\n');
            routes = routes.isEmpty() ? allowed : routes + "," + allowed;
        }
        peerLines = sb.toString();
    }

    private static SladkiyVpnKey wireguardLink(Url u) throws Bad {
        SladkiyVpnKey k = of(u, "WireGuard");
        k.wireguard = true;
        LinkedHashMap<String, String> face = new LinkedHashMap<>(), peer = new LinkedHashMap<>();
        face.put("privatekey", u.user);
        face.put("address", u.get("address", u.get("ip", "")));
        face.put("mtu", u.get("mtu", ""));
        face.put("dns", u.get("dns", ""));
        for (String p : AWG) face.put(p.toLowerCase(Locale.ROOT), u.get(p.toLowerCase(Locale.ROOT), ""));
        peer.put("publickey", u.get("publickey", u.get("peer_public_key", "")));
        peer.put("presharedkey", u.get("presharedkey", u.get("pre_shared_key", "")));
        peer.put("endpoint", (k.host.indexOf(':') >= 0 ? "[" + k.host + "]" : k.host) + ":" + k.port);
        peer.put("persistentkeepalive", u.get("keepalive", ""));
        k.host = "";
        ArrayList<LinkedHashMap<String, String>> peers = new ArrayList<>();
        peers.add(peer);
        k.fill(face, peers);
        return k;
    }

    // ---------- ключ AmneziaVPN ----------

    private static SladkiyVpnKey amnezia(String body) throws Bad, JSONException {
        byte[] data = bytes(body);
        String text = null;
        if (data != null && data.length > 6) {
            text = unpack(data, 4); // так пишет сама Amnezia: длина и сжатый JSON
            if (text == null) text = new String(data, StandardCharsets.UTF_8);
        }
        if (text == null || !text.trim().startsWith("{")) throw new Bad("Ключ Amnezia не читается: похоже, скопирован не целиком");
        JSONObject j = new JSONObject(text);
        String name = j.optString("description", j.optString("name", ""));
        JSONArray boxes = j.optJSONArray("containers");
        String best = j.optString("defaultContainer", "");
        SladkiyVpnKey found = null;
        for (int i = 0; boxes != null && i < boxes.length(); i++) {
            JSONObject box = boxes.optJSONObject(i);
            if (box == null) continue;
            SladkiyVpnKey k = container(box, j);
            if (k == null) continue;
            if (found == null || best.equals(box.optString("container"))) found = k;
        }
        if (found == null) {
            throw new Bad(text.contains("api_key") || text.contains("api_config") || text.contains("api_endpoint") || text.contains("auth_data")
                    ? "Ключ Amnezia Free и Premium открывает только само приложение AmneziaVPN. Там можно выгрузить файл AmneziaWG и добавить его сюда"
                    : "В ключе Amnezia нет AmneziaWG, WireGuard или Xray: другие способы не поддерживаются");
        }
        if (!name.isEmpty()) found.name = name;
        return found;
    }

    private static SladkiyVpnKey container(JSONObject box, JSONObject all) throws JSONException {
        for (String type : new String[]{"awg", "wireguard", "xray", "ssxray"}) {
            JSONObject o = box.optJSONObject(type);
            if (o == null) continue;
            String last = o.optString("last_config", "");
            if (last.isEmpty()) continue;
            try {
                if (type.endsWith("xray")) return json(last).get(0);
                String conf = last.trim().startsWith("{") ? new JSONObject(last).optString("config") : last;
                conf = conf.replace("$PRIMARY_DNS", all.optString("dns1", "1.1.1.1")).replace("$SECONDARY_DNS", all.optString("dns2", "1.0.0.1"));
                return conf(conf, "");
            } catch (Bad ignore) {
                // этот способ не подошёл, посмотрим следующий
            }
        }
        return null;
    }

    // ---------- JSON ----------

    private static ArrayList<SladkiyVpnKey> json(String s) throws Bad, JSONException {
        ArrayList<SladkiyVpnKey> out = new ArrayList<>();
        if (s.trim().startsWith("[")) {
            JSONArray a = new JSONArray(s);
            Bad first = null;
            for (int i = 0; i < a.length() && out.size() < MAX_KEYS; i++) {
                try {
                    out.add(xray(a.getJSONObject(i)));
                } catch (Bad e) {
                    if (first == null) first = e;
                }
            }
            if (out.isEmpty()) throw first != null ? first : new Bad("В файле нет серверов");
            return out;
        }
        JSONObject j = new JSONObject(s);
        if (j.has("server") && j.has("method") && j.has("password")) { // ключ Outline
            String host = j.optString("server");
            out.add(link("ss://" + encodeUrl(j.optString("method")) + ":" + encodeUrl(j.optString("password")) + "@"
                    + (host.indexOf(':') >= 0 ? "[" + host + "]" : host) + ":" + j.optInt("server_port") + "#" + encodeUrl(j.optString("name", ""))));
            return out;
        }
        out.add(xray(j));
        return out;
    }

    private static final String SERVERS = " vless vmess trojan shadowsocks hysteria ";

    /** Готовые настройки Xray: берём из них сервер, а правила и входы ставим свои. */
    private static SladkiyVpnKey xray(JSONObject j) throws Bad, JSONException {
        JSONArray all = j.optJSONArray("outbounds");
        if (all == null || all.length() == 0) throw new Bad("В файле нет серверов");
        SladkiyVpnKey k = new SladkiyVpnKey();
        k.source = j.toString();
        k.name = j.optString("remarks", j.optString("name", ""));
        JSONObject main = null;
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            if (!o.has("protocol") && o.has("type")) throw new Bad("Это настройки sing-box, а нужны настройки Xray или ссылка на сервер");
            if (main == null && SERVERS.contains(" " + o.optString("protocol") + " ")) main = o;
        }
        if (main == null) throw new Bad("В файле нет подходящего сервера");
        main = new JSONObject(main.toString());
        JSONObject place = place(main);
        if (place == null) throw new Bad("В файле нет адреса сервера");
        k.host = bare(place.optString("address"));
        k.port = place.optInt("port");
        String protocol = main.optString("protocol");
        k.kind = "vless".equals(protocol) ? "VLESS" : "vmess".equals(protocol) ? "VMess" : "trojan".equals(protocol) ? "Trojan"
                : "hysteria".equals(protocol) ? "Hysteria 2" : "Shadowsocks";
        JSONObject stream = main.optJSONObject("streamSettings");
        if (stream != null && "reality".equals(stream.optString("security"))) k.kind += ", Reality";
        JSONObject tls = stream == null ? null : stream.optJSONObject("tlsSettings");
        if (tls != null && tls.has("allowInsecure")) {
            k.insecure = tls.optBoolean("allowInsecure");
            tls.remove("allowInsecure");
        }
        k.outbounds = new JSONArray().put(main.put("tag", "proxy"));
        JSONObject sockopt = stream == null ? null : stream.optJSONObject("sockopt");
        String via = sockopt == null ? "" : sockopt.optString("dialerProxy"); // например, дробление пакетов
        for (int i = 0; !via.isEmpty() && i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null || !via.equals(o.optString("tag")) || o.optString("protocol").equals(protocol)) continue;
            String tag = via + "-" + Integer.toHexString(k.source.hashCode()); // рядом может работать проверка другого ключа
            k.outbounds.put(new JSONObject(o.toString()).put("tag", tag));
            sockopt.put("dialerProxy", tag);
            break;
        }
        if (k.outbounds.length() == 1 && sockopt != null) sockopt.remove("dialerProxy");
        k.check();
        return k;
    }

    /** Где в настройках сервера записан его адрес. */
    private static JSONObject place(JSONObject outbound) {
        JSONObject s = outbound.optJSONObject("settings");
        if (s == null) return null;
        for (String list : new String[]{"vnext", "servers"}) {
            JSONArray a = s.optJSONArray(list);
            if (a != null && a.length() > 0) return a.optJSONObject(0);
        }
        return s.has("address") ? s : null;
    }

    // ---------- настройки для движка ----------

    /** Имена, адреса которых надо найти до включения: потом искать их пришлось бы через сам VPN. */
    public LinkedHashSet<String> hosts() {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (wireguard) {
            String[] parts = peerLines.split("\u0001");
            for (int i = 1; i < parts.length; i += 2) if (!isAddress(parts[i])) out.add(parts[i]);
            return out;
        }
        if (!isAddress(host)) out.add(host);
        for (JSONObject down : back(outbounds.optJSONObject(0).optJSONObject("streamSettings"))) {
            String h = bare(down.optString("address"));
            if (!h.isEmpty() && !isAddress(h)) out.add(h);
        }
        return out;
    }

    /** XHTTP умеет получать ответ через другой сервер. */
    private static List<JSONObject> back(JSONObject stream) {
        ArrayList<JSONObject> out = new ArrayList<>();
        for (String name : new String[]{"xhttpSettings", "splithttpSettings"}) {
            JSONObject x = stream == null ? null : stream.optJSONObject(name);
            for (JSONObject o : new JSONObject[]{x, x == null ? null : x.optJSONObject("extra")}) {
                JSONObject down = o == null ? null : o.optJSONObject("downloadSettings");
                if (down != null) out.add(down);
            }
        }
        return out;
    }

    /**
     * Ставит в настройки адрес вместо имени: искать имя движку пришлось бы через сам себя.
     * Само имя остаётся там, где сервер ждёт его увидеть.
     */
    private static void pin(JSONObject place, JSONObject stream, Map<String, List<String>> found) throws Bad, JSONException {
        String h = bare(place.optString("address"));
        if (h.isEmpty() || isAddress(h)) return;
        List<String> a = found.get(h);
        if (a == null || a.isEmpty()) throw new Bad("Не получилось найти адрес сервера " + h);
        place.put("address", a.get(0));
        String security = stream.optString("security");
        boolean secure = "tls".equals(security) || "reality".equals(security);
        if (secure) {
            String box = security + "Settings";
            if (stream.optJSONObject(box) == null) stream.put(box, new JSONObject());
            if (stream.getJSONObject(box).optString("serverName").isEmpty()) stream.getJSONObject(box).put("serverName", h);
        }
        for (String box : new String[]{"wsSettings", "httpupgradeSettings", "xhttpSettings", "splithttpSettings"}) {
            JSONObject o = stream.optJSONObject(box);
            JSONObject headers = o == null ? null : o.optJSONObject("headers");
            if (o != null && !secure && o.optString("host").isEmpty() && (headers == null || headers.optString("Host").isEmpty())) o.put("host", h);
        }
    }

    /**
     * Готовые настройки движка.
     * @param found найденные адреса для имён из {@link #hosts()}
     * @param tun   включаем VPN (true) или только проверяем сервер (false)
     */
    public String config(Map<String, List<String>> found, boolean tun) throws Bad {
        if (wireguard) {
            StringBuilder sb = new StringBuilder(deviceLines);
            String[] parts = peerLines.split("\u0001");
            sb.append(parts[0]);
            for (int i = 1; i < parts.length; i += 2) {
                String ip = parts[i];
                if (!isAddress(ip)) {
                    List<String> a = found.get(ip);
                    if (a == null || a.isEmpty()) throw new Bad("Не получилось найти адрес сервера " + ip);
                    ip = a.get(0);
                }
                sb.append(ip.indexOf(':') >= 0 ? "[" + ip + "]" : ip).append(':').append(i + 1 < parts.length ? parts[i + 1] : "");
            }
            return sb.toString();
        }
        try {
            JSONArray out = new JSONArray(outbounds.toString());
            for (int i = 0; i < out.length(); i++) {
                JSONObject stream = out.getJSONObject(i).optJSONObject("streamSettings");
                if (stream == null) out.getJSONObject(i).put("streamSettings", stream = new JSONObject());
                JSONObject sockopt = stream.optJSONObject("sockopt");
                if (sockopt != null) for (String s : new String[]{"mark", "interface", "tproxy", "domainStrategy"}) sockopt.remove(s);
                if (i > 0) continue;
                pin(place(out.getJSONObject(0)), stream, found);
                for (JSONObject down : back(stream)) pin(down, down, found);
            }
            out.put(new JSONObject().put("tag", "dns").put("protocol", "dns").put("settings", new JSONObject().put("nonIPQuery", "reject")));
            out.put(new JSONObject().put("tag", "block").put("protocol", "blackhole"));

            JSONObject j = new JSONObject();
            j.put("log", new JSONObject().put("loglevel", "none"));
            j.put("stats", new JSONObject());
            j.put("policy", new JSONObject().put("system", new JSONObject().put("statsOutboundUplink", true).put("statsOutboundDownlink", true)));
            j.put("dns", new JSONObject().put("queryStrategy", "UseIPv4").put("servers", new JSONArray().put("https://1.1.1.1/dns-query").put("https://8.8.8.8/dns-query")));
            j.put("outbounds", out);
            JSONArray rules = new JSONArray();
            if (tun) {
                j.put("inbounds", new JSONArray().put(new JSONObject().put("tag", "tun").put("port", 0).put("protocol", "tun")
                        .put("settings", new JSONObject().put("name", "sladkiy").put("MTU", 1500))));
                rules.put(new JSONObject().put("type", "field").put("inboundTag", new JSONArray().put("tun")).put("port", "53").put("outboundTag", "dns"));
                rules.put(new JSONObject().put("type", "field").put("inboundTag", new JSONArray().put("tun")).put("ip", new JSONArray().put(TUN_DNS)).put("outboundTag", "block"));
            }
            j.put("routing", new JSONObject().put("domainStrategy", "AsIs").put("rules", rules));
            return j.toString();
        } catch (JSONException e) {
            throw new Bad("В ключе ошибка");
        }
    }

    // ---------- мелочи ----------

    private static SladkiyVpnKey of(Url u, String kind) {
        SladkiyVpnKey k = new SladkiyVpnKey();
        k.name = u.name;
        k.kind = kind;
        k.host = u.host;
        k.port = u.port;
        return k;
    }

    private static String need(String value, String what) throws Bad {
        if (value == null || value.trim().isEmpty()) throw new Bad("В ключе нет " + what);
        return value.trim();
    }

    private static boolean flag(String v) {
        return "1".equals(v) || "true".equalsIgnoreCase(v);
    }

    private static long number(String s) {
        long n = 0;
        s = s == null ? "" : s.trim();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9' || n > Integer.MAX_VALUE / 10) return 0;
            n = n * 10 + c - '0';
        }
        return n;
    }

    private static JSONArray list(String s) {
        JSONArray a = new JSONArray();
        for (String p : s.split(",")) if (!p.trim().isEmpty()) a.put(p.trim());
        return a;
    }

    private static String clean(String list) {
        if (list == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String p : list.split(",")) {
            p = p.trim();
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(p);
        }
        return sb.toString();
    }

    private static String cut(String s, char at) {
        int i = s.indexOf(at);
        return i < 0 ? s : s.substring(0, i);
    }

    private static String bare(String host) {
        return host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
    }

    /** Уже адрес, а не имя. */
    static boolean isAddress(String host) {
        if (host.indexOf(':') >= 0) return true;
        String[] p = host.split("\\.", -1);
        if (p.length != 4) return false;
        for (String n : p) {
            if (n.isEmpty() || n.length() > 3 || !"0".equals(n) && number(n) == 0 || number(n) > 255) return false;
        }
        return true;
    }

    private static String hexKey(String base64, String what) throws Bad {
        byte[] b = base64 == null ? null : bytes(base64);
        if (b == null || b.length != 32) throw new Bad("В файле нет " + what + " или он повреждён");
        StringBuilder sb = new StringBuilder(64);
        for (byte x : b) sb.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
        return sb.toString();
    }

    private static String decode(String base64) {
        byte[] b = bytes(base64);
        return b == null || b.length == 0 ? null : new String(b, StandardCharsets.UTF_8);
    }

    /** Base64 обоих видов, с пробелами и без хвоста из «=»: в ключах встречается любой. */
    static byte[] bytes(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length() * 3 / 4 + 3);
        int bits = 0, n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int v;
            if (c >= 'A' && c <= 'Z') v = c - 'A';
            else if (c >= 'a' && c <= 'z') v = c - 'a' + 26;
            else if (c >= '0' && c <= '9') v = c - '0' + 52;
            else if (c == '+' || c == '-') v = 62;
            else if (c == '/' || c == '_') v = 63;
            else if (c == '=' || Character.isWhitespace(c)) continue;
            else return null;
            bits = bits << 6 | v;
            if (++n == 4) {
                out.write(bits >> 16);
                out.write(bits >> 8);
                out.write(bits);
                bits = n = 0;
            }
        }
        if (n == 1) return null;
        if (n >= 2) out.write(bits >> (n == 2 ? 4 : 10));
        if (n == 3) out.write(bits >> 2);
        return out.toByteArray();
    }

    private static String unpack(byte[] data, int from) {
        try (InputStream in = new InflaterInputStream(new ByteArrayInputStream(data, from, data.length - from))) {
            return drain(in);
        } catch (Exception e) {
            return null;
        }
    }

    /** Ответ подписки: бывает сжатым, хотя мы об этом не просили. */
    public static String text(byte[] data) {
        if (data.length > 2 && data[0] == 0x1f && data[1] == (byte) 0x8b) {
            try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(data))) {
                return drain(in);
            } catch (Exception ignore) {
            }
        }
        return new String(data, StandardCharsets.UTF_8);
    }

    private static String drain(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) {
            out.write(b, 0, n);
            if (out.size() > 4 * MAX) throw new java.io.IOException();
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    static String decodeUrl(String s, boolean plusIsSpace) {
        if (s.indexOf('%') < 0 && !(plusIsSpace && s.indexOf('+') >= 0)) return s;
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length() + 0 && Character.digit(s.charAt(i + 1), 16) >= 0 && Character.digit(s.charAt(i + 2), 16) >= 0) {
                out.write(Character.digit(s.charAt(i + 1), 16) << 4 | Character.digit(s.charAt(i + 2), 16));
                i += 2;
            } else if (c == '+' && plusIsSpace) {
                out.write(' ');
            } else {
                int end = i + (Character.isHighSurrogate(c) && i + 1 < s.length() ? 2 : 1);
                byte[] b = s.substring(i, end).getBytes(StandardCharsets.UTF_8);
                out.write(b, 0, b.length);
                i = end - 1;
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String encodeUrl(String s) {
        StringBuilder sb = new StringBuilder();
        for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (b & 255);
            if (c < 128 && (Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == '.')) sb.append(c);
            else sb.append('%').append(Character.forDigit(c >> 4, 16)).append(Character.forDigit(c & 15, 16));
        }
        return sb.toString();
    }

    /** Свой разбор ссылки: в ключах встречаются знаки, на которых java.net.URI сдаётся. */
    private static final class Url {
        String rawUser = "", user = "", host = "", name = "", ports = "";
        int port;
        Map<String, String> query = new LinkedHashMap<>();

        Url(String host, long port, String name, Map<String, String> query) {
            this.host = bare(host.trim());
            this.port = (int) port;
            this.name = name;
            this.query = query;
        }

        Url(String s) throws Bad {
            String body = s.substring(s.indexOf("://") + 3);
            int hash = body.indexOf('#');
            if (hash >= 0) {
                name = decodeUrl(body.substring(hash + 1), false);
                body = body.substring(0, hash);
            }
            int ask = body.indexOf('?');
            if (ask >= 0) {
                for (String p : body.substring(ask + 1).split("&")) {
                    int eq = p.indexOf('=');
                    if (eq > 0) query.put(p.substring(0, eq), decodeUrl(p.substring(eq + 1), false));
                }
                body = body.substring(0, ask);
            }
            int at = body.lastIndexOf('@');
            if (at >= 0) {
                rawUser = body.substring(0, at);
                user = decodeUrl(rawUser, false);
                body = body.substring(at + 1);
            }
            int slash = body.indexOf('/');
            if (slash >= 0) body = body.substring(0, slash);
            int colon = body.lastIndexOf(':');
            if (colon > body.lastIndexOf(']')) {
                String p = body.substring(colon + 1);
                body = body.substring(0, colon);
                if (p.indexOf('-') > 0 || p.indexOf(',') > 0) { // Hysteria: сразу много портов
                    ports = p;
                    p = cut(cut(p, ','), '-');
                }
                port = (int) number(p);
            }
            host = bare(decodeUrl(body, false).trim());
            if (host.isEmpty()) throw new Bad("В ключе нет адреса сервера");
        }

        String get(String key, String byDefault) {
            String v = query.get(key);
            return v == null || v.isEmpty() ? byDefault : v;
        }
    }
}

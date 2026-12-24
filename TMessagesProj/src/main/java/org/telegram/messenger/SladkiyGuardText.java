package org.telegram.messenger;

import java.net.IDN;
import java.net.URLDecoder;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SladkiyGram: проверки «Антимошенника». Чистая Java, в вебе то же самое в guardText.ts: меняешь одно — меняй другое.
 * Ответ — причина простыми словами или {@code null}, если подозревать не в чем.
 */
public final class SladkiyGuardText {

    private SladkiyGuardText() {
    }

    // ===================== похожие буквы =====================

    private static final char[] SAME = new char[0x600];

    static {
        // только буквы, которые правда рисуются одинаково
        String pairs = "аaвbеeкkмmнhоoрpсcтtуyхxіiјjѕsԁdԛqԝwһhӏlοoαaβbιiκkνvρpτtυuχx";
        for (int i = 0; i < pairs.length(); i += 2) SAME[pairs.charAt(i)] = pairs.charAt(i + 1);
    }

    /** Как слово выглядит, а не из каких букв собрано: «Аnnа», «Anna» и «ANNA» станут одинаковыми. */
    static String shape(String s) {
        if (s == null) return "";
        s = Normalizer.normalize(s, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < SAME.length && SAME[c] != 0) c = SAME[c];
            if (c == '0') c = 'o';
            else if (c == '1' || c == '|') c = 'l';
            if (Character.isLetterOrDigit(c)) out.append(c);
        }
        return out.toString().replace("rn", "m").replace("vv", "w");
    }

    private static boolean latin(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= 0xC0 && c < 0x250;
    }

    /** Буквы двух алфавитов в одном слове: так подделывают и адреса, и имена. */
    static boolean mixed(String word) {
        boolean l = false, other = false;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (!Character.isLetter(c)) continue;
            if (latin(c)) l = true;
            else if (c >= 0x370 && c < 0x530) other = true;
        }
        return l && other;
    }

    // ===================== ссылки =====================

    /** Кого подделывают чаще всего: имя сайта и все его настоящие адреса без окончания страны. */
    private static final String[][] BRANDS = {
            {"telegram", "Telegram"}, {"paypal", "PayPal"}, {"google", "Google"}, {"amazon", "Amazon"}, {"facebook", "Facebook"}, {"instagram", "Instagram"},
            {"whatsapp", "WhatsApp"}, {"microsoft", "Microsoft"}, {"icloud", "iCloud"}, {"apple", "Apple"}, {"netflix", "Netflix"}, {"youtube", "YouTube"},
            {"tiktok", "TikTok"}, {"discord", "Discord"}, {"roblox", "Roblox"}, {"steamcommunity", "Steam"}, {"steampowered", "Steam"}, {"binance", "Binance"},
            {"sparkasse", "Sparkasse"}, {"commerzbank", "Commerzbank"}, {"postbank", "Postbank"}, {"volksbank", "Volksbank"}, {"deutschebank", "Deutsche Bank"}, {"klarna", "Klarna"},
            {"deutschepost", "Deutsche Post"}, {"kleinanzeigen", "Kleinanzeigen"}, {"zalando", "Zalando"}, {"sberbank", "Сбербанк"}, {"tinkoff", "Т-Банк"}, {"gosuslugi", "Госуслуги"},
            {"wildberries", "Wildberries"}, {"aliexpress", "AliExpress"}, {"privatbank", "ПриватБанк"}, {"monobank", "monobank"}, {"vkontakte", "ВКонтакте"}, {"spotify", "Spotify"},
    };
    /** Настоящие сайты, которые похожи на чужие имена или содержат их. */
    private static final Set<String> KNOWN = new HashSet<>(Arrays.asList("telegram.org", "telegram.me", "telegram.dog", "telegram.space", "telegramstore.com", "discordapp.com", "discord.gg", "discord.gift", "googleapis.com", "steam-community.com",
            "facebook.com", "fb.com", "applemusic.com", "amazonaws.com", "microsoftonline.com", "youtube-nocookie.com", "sparkasse-finanzportal.de", "tiktokcdn.com", "instagr.am", "google-analytics.com", "apple-pay.com",
            "spotify.link", "netflix.shop", "paypal-community.com", "amazon-adsystem.com", "fandom.com", "stackexchange.com", "uptodown.com"));
    /** У каждого города свой настоящий сайт: sparkasse-hannover.de, berliner-volksbank.de. */
    private static final Set<String> LOCAL = new HashSet<>(Arrays.asList("sparkasse", "volksbank"));
    private static final Pattern LURE = Pattern.compile("log-?in|sicher|\\btan\\b|push|kund|service|update|verif|konto|online|aktiv|support|bestaet|freischalt");
    private static final Set<String> CHEAP = new HashSet<>(Arrays.asList("xyz", "top", "shop", "click", "online", "site", "icu", "live", "info", "vip", "fun", "gift", "gifts", "club", "space", "website", "store", "buzz", "cfd", "sbs",
            "lol", "rest", "pw", "tk", "ml", "ga", "cf", "gq", "link", "bond", "monster", "quest", "cyou", "best", "life", "world", "today", "support", "help", "center", "win", "bet", "ink", "beauty", "hair", "skin", "mom"));
    private static final Set<String> TWO = new HashSet<>(Arrays.asList("co", "com", "org", "net", "gov", "edu", "ac"));
    private static final Set<String> PROGRAMS = new HashSet<>(Arrays.asList("apk", "apks", "apkm", "xapk", "exe", "scr", "bat", "cmd", "com", "msi", "pif", "vbs", "vbe", "js", "jse", "wsf", "hta", "ps1", "jar", "lnk", "reg", "dmg", "pkg", "app", "deb", "iso", "img", "vhd"));
    private static final Set<String> STORES = new HashSet<>(Arrays.asList("github.com", "github.io", "githubusercontent.com", "f-droid.org", "google.com", "apkmirror.com", "telegram.org", "microsoft.com", "gitlab.com", "mozilla.org"));
    private static final Pattern NUMBERS = Pattern.compile("^(?:\\d{1,3}(?:\\.\\d{1,3}){3}|0x[0-9a-f]+|\\d{8,10}|\\[.*:.*])$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOME = Pattern.compile("^(?:127\\.|10\\.|192\\.168\\.|172\\.(?:1[6-9]|2\\d|3[01])\\.|0\\.0\\.0\\.0)");
    private static final Pattern SITE = Pattern.compile("(?i)(?:https?://)?((?:[\\p{L}\\d-]+\\.)+[\\p{L}]{2,})(?:[/?#:]\\S*)?");
    private static final Pattern VOTE = Pattern.compile("(?iu)проголосу|голосовани|за мо(?:ю|его|ю) (?:племянни|дочь|дочку|сына|сестр|брат|подруг|крестни)|vote for|stimm(?:e|t)? (?:bitte )?(?:für|ab)|abstimm");
    private static final Pattern PRIZE = Pattern.compile("(?iu)(?:бесплатн|дарю|подар|получи|забери|выигра|free|gratis|geschenk).{0,40}(?:premium|премиум|stars|звёзд|звезд|usdt|ton\\b|крипт)|(?:premium|премиум|stars|звёзд|звезд).{0,40}(?:бесплатн|в подарок|free|gratis|geschenk)");

    /** Адрес сайта маленькими буквами, как его видит человек; {@code null}, если это не сайт. */
    static String host(String url) {
        if (url == null) return null;
        url = url.trim();
        int scheme = url.indexOf("://");
        if (scheme >= 0) {
            String s = url.substring(0, scheme).toLowerCase(Locale.ROOT);
            if (!s.equals("http") && !s.equals("https")) return null;
            url = url.substring(scheme + 3);
        } else if (url.matches("(?i)[a-z][a-z0-9+.-]*:(?!\\d).*")) {
            return null;
        }
        int end = url.length();
        for (int i = 0; i < url.length(); i++) {
            char c = url.charAt(i);
            if (c == '/' || c == '?' || c == '#' || c == '\\') {
                end = i;
                break;
            }
        }
        String host = url.substring(0, end);
        host = host.substring(host.lastIndexOf('@') + 1);
        if (!host.startsWith("[") && host.indexOf(':') >= 0) host = host.substring(0, host.indexOf(':'));
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        try {
            host = IDN.toUnicode(host, IDN.ALLOW_UNASSIGNED); // иначе «аррӏе.com» русскими буквами проходит незамеченным
        } catch (Exception ignore) {
        }
        return host.isEmpty() ? null : host.toLowerCase(Locale.ROOT);
    }

    /** То, что покупают: из «a.b.shop.co.uk» — «shop.co.uk». */
    static String site(String host) {
        String[] p = host.split("\\.");
        if (p.length < 2) return host;
        int n = p.length > 2 && p[p.length - 1].length() == 2 && TWO.contains(p[p.length - 2]) ? 3 : 2;
        StringBuilder out = new StringBuilder();
        for (int i = p.length - n; i < p.length; i++) out.append(out.length() > 0 ? "." : "").append(p[i]);
        return out.toString();
    }

    /**
     * @param shown   слово, за которым спрятана ссылка, если она спрятана
     * @param message текст всего сообщения
     */
    public static String url(String url, String shown, String message) {
        String host = host(url);
        if (host == null) return null;
        String site = site(host);
        if (shown != null) {
            Matcher m = SITE.matcher(shown.trim());
            if (m.matches()) {
                String said = site(m.group(1).toLowerCase(Locale.ROOT));
                if (!said.equals(site)) return "В сообщении написано «" + said + "», а ссылка ведёт на другой сайт: " + site + ".";
            }
        }
        int at = userEnd(url);
        if (at > 0) return "Начало адреса — обманка. На самом деле откроется " + site + ".";
        if (NUMBERS.matcher(host).matches()) return HOME.matcher(host).find() ? null : "У сайта нет имени, только цифры: " + host + ". Настоящие сайты так не открывают.";
        for (String part : host.split("\\.")) if (mixed(part)) return "В адресе «" + host + "» перемешаны похожие буквы разных алфавитов. Так подделывают настоящие сайты.";
        String brand = brand(host, site);
        if (brand != null) return "Похоже на " + brand + ", но это другой сайт: " + site + ". Не вводи там пароль, код и данные карты.";
        if (message != null && !trusted(site)) {
            if (VOTE.matcher(message).find()) return "Просьбой проголосовать часто крадут аккаунты, даже от имени знакомых. Не вводи на сайте " + site + " номер телефона и код из Telegram.";
            if (PRIZE.matcher(message).find()) return "Premium и звёзды бесплатно не раздают на чужих сайтах. Не входи через " + site + " в свой Telegram.";
        }
        String program = program(path(url));
        if (program != null && !STORES.contains(site)) return "Ссылка скачает программу (." + program + ") с сайта " + site + ". Не устанавливай её, если не уверен, кто её сделал.";
        return null;
    }

    private static boolean trusted(String site) {
        return site.equals("t.me") || site.equals("telegram.org") || site.equals("telegram.me") || site.equals("fragment.com") || site.equals("youtube.com") || site.equals("google.com");
    }

    private static int userEnd(String url) {
        int from = url.indexOf("://");
        String rest = from < 0 ? url : url.substring(from + 3);
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '/' || c == '?' || c == '#' || c == '\\') return -1;
            if (c == '@') return from < 0 ? -1 : i; // без «https://» это просто почта
        }
        return -1;
    }

    /** Что после имени сайта: из «site.com/a.apk?x=1» — «/a.apk». */
    static String path(String url) {
        int scheme = url.indexOf("://"), from = -1;
        for (int i = scheme < 0 ? 0 : scheme + 3; i < url.length(); i++) {
            char c = url.charAt(i);
            if (c == '?' || c == '#') {
                url = url.substring(0, i);
                break;
            }
            if (from < 0 && (c == '/' || c == '\\')) from = i;
        }
        if (from < 0) return "";
        try {
            return URLDecoder.decode(url.substring(from).replace("+", "%2B"), "UTF-8");
        } catch (Exception e) {
            return url.substring(from);
        }
    }

    private static String brand(String host, String site) {
        if (KNOWN.contains(site)) return null;
        int dot = site.indexOf('.');
        String name = site.substring(0, dot < 0 ? site.length() : dot), end = site.substring(site.lastIndexOf('.') + 1);
        String look = shape(name);
        for (String[] b : BRANDS) {
            if (name.equals(b[0])) {
                if (CHEAP.contains(end)) return b[1];
                return null; // google.de, amazon.co.uk
            }
        }
        for (String[] b : BRANDS) {
            if (look.equals(shape(b[0]))) return b[1];
            if (b[0].length() >= 6 && near(look, shape(b[0]))) return b[1];
            if (LOCAL.contains(b[0]) && end.equals("de") && !LURE.matcher(site).find()) continue;
            for (String word : host.split("[.-]")) { // telegram-premium.ru, paypal.com.login.ru
                if (shape(word).equals(shape(b[0]))) return b[1];
            }
        }
        return null;
    }

    /** Отличаются одной буквой: лишней, пропущенной, другой или переставленной. */
    static boolean near(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0, j = a.length(), k = b.length();
        while (i < j && i < k && a.charAt(i) == b.charAt(i)) i++;
        while (j > i && k > i && a.charAt(j - 1) == b.charAt(k - 1)) {
            j--;
            k--;
        }
        if (j - i <= 1 && k - i <= 1) return true;
        return j - i == 2 && k - i == 2 && a.charAt(i) == b.charAt(i + 1) && a.charAt(i + 1) == b.charAt(i);
    }

    // ===================== файлы =====================

    /** Окончание программы или {@code null}. */
    static String program(String name) {
        if (name == null) return null;
        int slash = name.lastIndexOf('/'), dot = name.lastIndexOf('.');
        if (dot <= slash) return null;
        String end = name.substring(dot + 1).trim().toLowerCase(Locale.ROOT);
        return PROGRAMS.contains(end) ? end : null;
    }

    private static final Pattern DOUBLE = Pattern.compile("(?i)\\.(jpe?g|png|gif|webp|heic|pdf|docx?|xlsx?|pptx?|txt|mp[34]|mov|avi|zip|rar)[\\s._-]*\\.[a-z0-9]{2,4}\\s*$");

    /** @param stranger файл прислал человек не из контактов */
    public static String file(String name, boolean stranger) {
        String program = program(name);
        if (program == null) return null;
        // знак, который пишет имя задом наперёд: «annagpj.apk» выглядит как «annakpa.jpg»
        boolean turned = name.indexOf('\u202E') >= 0 || name.indexOf('\u202D') >= 0 || name.indexOf('\u2067') >= 0;
        if (turned || DOUBLE.matcher(name).find()) return "Это не фото и не документ, а программа (." + program + "), которую так назвали специально. Не открывай её.";
        if (!stranger) return null;
        return program.startsWith("apk") || program.equals("xapk")
                ? "Это приложение, и прислал его человек не из твоих контактов. Так крадут деньги и аккаунты: поставишь — и оно прочитает SMS. Не устанавливай."
                : "Это программа (." + program + "), и прислал её человек не из твоих контактов. Не запускай её на компьютере.";
    }

    // ===================== люди =====================

    private static final Pattern HELP = Pattern.compile("(?iu)(?:telegram|телеграм+|teiegram|telegrаm).{0,12}(?:support|поддержк|помощ|безопасн|security|admin|админ|sicherheit|hilfe|premium|премиум|служба|official|официальн|notif)|(?:support|поддержк|безопасн|security|служба|официальн\\w*|official|admin|админ\\w*).{0,12}(?:telegram|телеграм)|^(?:telegram|телеграм+)$");

    /** Выдаёт себя за Telegram. */
    public static boolean pretendsTelegram(String name, String username) {
        String plain = name == null ? "" : name.trim();
        if (HELP.matcher(plain).find()) return true;
        String look = shape(plain);
        return look.equals("telegram") || look.startsWith("telegramsupport") || look.startsWith("telegramsecur") || username != null && shape(username).matches("telegram(?:support|security|admin|official|premium).*");
    }

    /** Имя из двух слов и больше совпадает с именем знакомого. Одно имя «Аня» ничего не значит. */
    public static boolean sameName(String a, String b) {
        String x = shape(a), y = shape(b);
        return x.length() >= 6 && x.equals(y) && a.trim().indexOf(' ') > 0;
    }

    /** Имя пользователя отличается одной буквой: anna_schmidt и anna_schmldt. */
    public static boolean sameUsername(String a, String b) {
        if (a == null || b == null || a.length() < 6 || b.length() < 6 || a.equalsIgnoreCase(b)) return false;
        String x = shape(a), y = shape(b);
        if (x.equals(y)) return true;
        if (!near(x, y)) return false;
        // anna1995 и anna1996 — скорее всего, просто разные люди
        return x.replaceAll("\\d", "").length() != x.length() && x.replaceAll("\\d", "").equals(y.replaceAll("\\d", "")) ? false : x.length() >= 7;
    }

    // ===================== код входа =====================

    private static final Pattern LOGIN = Pattern.compile("(?<!\\d)(\\d{5,6})(?!\\d)");

    /** Код из служебного сообщения Telegram. */
    public static String loginCode(String service) {
        if (service == null) return null;
        Matcher m = LOGIN.matcher(service);
        return m.find() ? m.group(1) : null;
    }

    /** Есть ли код в тексте, даже если его записали через пробелы, точки или чёрточки: так просят «чтобы Telegram не заметил». */
    public static boolean hasCode(String text, String code) {
        if (text == null || code == null || code.length() < 5) return false;
        StringBuilder p = new StringBuilder("(?<!\\d)");
        for (int i = 0; i < code.length(); i++) p.append(i > 0 ? "[\\s.,_*/|-]{0,3}" : "").append(code.charAt(i));
        return Pattern.compile(p.append("(?!\\d)").toString()).matcher(text).find();
    }
}

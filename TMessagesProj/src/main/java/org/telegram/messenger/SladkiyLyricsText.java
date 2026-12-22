package org.telegram.messenger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SladkiyGram: разбор текста песни и её названия, чистая Java.
 * То же самое в вебе — src/sladkiy/lyricsText.ts: меняешь одно, меняй и другое.
 */
public class SladkiyLyricsText {

    public static class Line {
        /** Когда начинается, в миллисекундах. −1 — время неизвестно. */
        public final int at;
        public final String text;

        public Line(int at, String text) {
            this.at = at;
            this.text = text;
        }
    }

    private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern WORD_STAMP = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");
    private static final Pattern OFFSET = Pattern.compile("\\[offset:\\s*([+-]?\\d+)\\s*]", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAG = Pattern.compile("^\\[[a-zA-Z#]+:.*]$");

    /** Строки со временем [мм:сс.сс] по порядку. Пусто, если времени в тексте нет. */
    public static List<Line> synced(String lrc) {
        ArrayList<Line> out = new ArrayList<>();
        if (lrc == null) return out;
        Matcher offset = OFFSET.matcher(lrc);
        int shift = offset.find() ? Integer.parseInt(offset.group(1)) : 0;
        for (String row : lrc.split("\r?\n")) {
            Matcher m = STAMP.matcher(row);
            ArrayList<Integer> times = new ArrayList<>();
            int end = 0;
            while (m.find() && row.substring(end, m.start()).trim().isEmpty()) {
                String part = m.group(3) == null ? "0" : m.group(3);
                int ms = (int) Math.round(Integer.parseInt(part) * Math.pow(10, 3 - part.length()));
                times.add(Math.max(0, (Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2))) * 1000 + ms - shift));
                end = m.end();
            }
            if (times.isEmpty()) continue;
            String text = WORD_STAMP.matcher(row.substring(end)).replaceAll("").replaceAll("\\s+", " ").trim();
            for (int at : times) out.add(new Line(at, text));
        }
        Collections.sort(out, (a, b) -> Integer.compare(a.at, b.at));
        // подряд идущие пустые строки — одна пауза
        for (int i = out.size() - 1; i > 0; i--) {
            if (out.get(i).text.isEmpty() && out.get(i - 1).text.isEmpty()) out.remove(i);
        }
        while (!out.isEmpty() && out.get(out.size() - 1).text.isEmpty()) out.remove(out.size() - 1);
        return out;
    }

    /** Обычный текст: строки без времени. */
    public static List<Line> plain(String text) {
        ArrayList<Line> out = new ArrayList<>();
        if (text == null) return out;
        for (String row : text.split("\r?\n")) {
            String line = row.trim();
            if (TAG.matcher(line).matches() && !line.contains(" ")) continue;
            if (line.isEmpty() && (out.isEmpty() || out.get(out.size() - 1).text.isEmpty())) continue;
            out.add(new Line(-1, line));
        }
        while (!out.isEmpty() && out.get(out.size() - 1).text.isEmpty()) out.remove(out.size() - 1);
        return out;
    }

    /** Какая строка звучит сейчас. −1 — песня ещё не началась. */
    public static int current(List<Line> lines, int ms) {
        int low = 0, high = lines.size() - 1, found = -1;
        while (low <= high) {
            int mid = (low + high) / 2;
            if (lines.get(mid).at <= ms) {
                found = mid;
                low = mid + 1;
            } else high = mid - 1;
        }
        return found;
    }

    /** Насколько спета строка, от 0 до 1. Долгую паузу после неё не считаем: поётся слогов пять в секунду. */
    public static float sung(List<Line> lines, int index, int ms) {
        Line line = lines.get(index);
        int next = index + 1 < lines.size() ? lines.get(index + 1).at : line.at + 6000;
        int length = Math.min(next - line.at, 900 + line.text.length() * 110);
        return length <= 0 ? 1 : Math.max(0, Math.min(1, (ms - line.at) / (length * 0.94f)));
    }

    private static final Pattern FILE = Pattern.compile("\\.(mp3|m4a|flac|ogg|opus|wav|aac)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern JUNK = Pattern.compile("[(\\[{][^)\\]}]*(official|video|audio|lyrics?|lyric|clip|клип|текст|hd|hq|4k|remaster(ed)?|prod|премьера|feat\\.?|ft\\.?|при уч|www\\.|https?:|\\.ru|\\.com|\\.net|t\\.me|@)[^)\\]}]*[)\\]}]", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern FEAT = Pattern.compile("\\s+(feat\\.?|ft\\.?|при уч\\.?)\\s+.*$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Название и исполнитель без мусора: «01. Queen - Yesterday (Official Video).mp3» → «Queen», «Yesterday». */
    public static String[] song(String title, String artist) {
        String t = title == null ? "" : title, a = artist == null ? "" : artist.trim();
        t = FILE.matcher(t.trim()).replaceAll("");
        boolean fromFile = a.isEmpty() || a.toLowerCase(Locale.ROOT).startsWith("unknown") || a.startsWith("<");
        if (fromFile) {
            a = "";
            if (!t.contains(" ")) t = t.replace('_', ' ').trim();
        }
        t = JUNK.matcher(t).replaceAll(" ");
        t = t.replaceAll("^\\d{1,3}\\s*[.)_-]\\s*(?=\\S)", "");
        if (fromFile) {
            String[] parts = t.split("\\s+[-–—]\\s+", 2);
            if (parts.length == 2) {
                a = parts[0].trim();
                t = parts[1];
            }
        } else if (t.toLowerCase(Locale.ROOT).startsWith(a.toLowerCase(Locale.ROOT) + " - ")) {
            t = t.substring(a.length() + 3);
        }
        t = FEAT.matcher(t).replaceAll("").replaceAll("\\s+", " ").trim();
        a = FEAT.matcher(" " + a).replaceAll("").replaceAll("\\s+", " ").trim();
        return new String[]{a, t};
    }

    /** Одинаковы ли названия, если забыть про регистр, скобки и знаки. */
    public static boolean same(String a, String b) {
        String x = bare(a), y = bare(b);
        return !x.isEmpty() && !y.isEmpty() && (x.equals(y) || Math.min(x.length(), y.length()) > 3 && (x.contains(y) || y.contains(x)));
    }

    private static String bare(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[(\\[].*?[)\\]]", "").replaceAll("[^\\p{L}\\p{N}]+", "");
    }
}

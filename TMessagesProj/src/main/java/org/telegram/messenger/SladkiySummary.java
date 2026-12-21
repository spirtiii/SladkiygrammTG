package org.telegram.messenger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Extractive summary. No network calls, persistence or model downloads. */
public final class SladkiySummary {
    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern BREAK = Pattern.compile("(?<=[.!?…])\\s+|\\n+");
    private static final Pattern IMPORTANT = Pattern.compile(".*(\\d|\\?|нужно|срок|важно|встреч|завтра|сегодня|решил|договорил|отмен|deadline|tomorrow|please).*");
    private static final String STOP = " есть было будет если чтобы этой этого тогда просто очень меня тебе тебя который когда потому that have this with your they from what ";

    private static class Sentence {
        String text;
        HashSet<String> words = new HashSet<>();
        double weight;
        int index;
    }

    public static String summarize(List<String> input) {
        ArrayList<Sentence> lines = new ArrayList<>();
        HashMap<String, Integer> counts = new HashMap<>();
        HashSet<String> seen = new HashSet<>();
        for (String message : input) {
            if (message == null) continue;
            for (String line : BREAK.split(message)) {
                line = line.trim();
                // Unpunctuated speech still needs bounded, word-aligned excerpts.
                while (!line.isEmpty() && lines.size() < 600) {
                    int end = Math.min(line.length(), 220);
                    if (end < line.length()) {
                        int space = line.lastIndexOf(' ', end);
                        if (space > 100) end = space;
                        if (Character.isHighSurrogate(line.charAt(end - 1))) end--;
                    }
                    Sentence s = new Sentence();
                    s.text = line.substring(0, end).trim() + (end < line.length() ? "…" : "");
                    line = line.substring(end).trim();
                    String lower = s.text.toLowerCase(Locale.ROOT);
                    if (!seen.add(lower)) continue;
                    for (String word : WORDS.split(lower)) {
                        if (word.length() > 3 && !STOP.contains(" " + word + " ")) s.words.add(word);
                    }
                    for (String w : s.words) counts.put(w, counts.getOrDefault(w, 0) + 1);
                    s.index = lines.size();
                    s.weight = (IMPORTANT.matcher(lower).matches() ? 2 : 0) + Math.min(1, s.text.length() / 32.0);
                    lines.add(s);
                }
            }
        }
        for (Sentence s : lines) {
            double score = 0;
            for (String w : s.words) score += Math.log(counts.get(w));
            s.weight += score / Math.sqrt(1 + s.words.size()) + .4 * (s.index + 1) / lines.size();
        }
        ArrayList<Sentence> selected = new ArrayList<>();
        int count = Math.min(5, lines.size() <= 3 ? lines.size() : 2 + lines.size() / 10);
        while (selected.size() < count && !lines.isEmpty()) {
            Sentence best = Collections.max(lines, (a, b) -> Double.compare(a.weight, b.weight));
            selected.add(best);
            lines.remove(best);
            for (Sentence s : lines) {
                int shared = 0;
                for (String w : s.words) if (best.words.contains(w)) shared++;
                s.weight /= 1 + 3.0 * shared / (1 + s.words.size());
            }
        }
        Collections.sort(selected, (a, b) -> Integer.compare(a.index, b.index));
        StringBuilder text = new StringBuilder();
        for (Sentence s : selected) {
            if (text.length() > 0) text.append("\n\n");
            text.append("• ").append(s.text);
        }
        return text.toString();
    }
}

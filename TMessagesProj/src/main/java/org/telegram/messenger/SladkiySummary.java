package org.telegram.messenger;

import android.content.Context;
import android.text.TextUtils;

import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SladkiyGram 6.3: пересказ одной кнопкой.
 * Работает на телефоне, без сети и без Premium: из текста выбираются самые важные предложения
 * (по частоте значимых слов), порядок сохраняется. Для голосовых и кружков берётся расшифровка;
 * если её ещё нет, сначала запускается расшифровка.
 */
public class SladkiySummary {

    public static final String KEY = "summary";
    public static final int OPTION_SUMMARY = 0x5a2002;
    /** С какой длины текста в меню сообщения появляется «Кратко». */
    private static final int MIN_TEXT = 280;

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true);
    }

    private static final HashSet<String> STOP = new HashSet<>(Arrays.asList(
            // русский
            "это", "как", "так", "что", "чтобы", "там", "тут", "был", "была", "было", "были", "быть", "есть", "его", "её", "она",
            "они", "оно", "мне", "меня", "мой", "моя", "мое", "моё", "мои", "тебе", "тебя", "твой", "вам", "вас", "нас", "нам",
            "ещё", "еще", "уже", "или", "если", "когда", "потом", "тоже", "также", "только", "очень", "просто", "вот", "даже",
            "все", "всё", "всех", "весь", "вся", "этот", "эта", "эти", "того", "тот", "той", "где", "кто", "чем", "при", "для",
            "без", "под", "над", "про", "после", "перед", "через", "между", "нет", "так", "ну", "ага", "да", "ладно", "короче",
            "типа", "можно", "надо", "нужно", "будет", "буду", "будем", "может", "могу", "хочу", "сейчас", "сегодня", "ничего",
            "себя", "свой", "своё", "свою", "такой", "такая", "такое", "какой", "какая", "какое", "них", "ним", "ней", "нему",
            // английский
            "the", "and", "for", "that", "this", "with", "you", "are", "was", "were", "but", "not", "have", "has", "had", "from",
            "they", "she", "his", "her", "its", "our", "your", "what", "when", "where", "who", "will", "would", "can", "could",
            "just", "also", "very", "there", "here", "then", "than", "them", "been", "about", "into", "out", "all", "any"));

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]{3,}");
    private static final Pattern SPLIT = Pattern.compile("(?<=[.!?…])\\s+|\\n+");

    /** Грубая основа слова: первые 5 букв, чтобы «встреча/встречу/встречи» считались одним словом. */
    private static String stem(String w) {
        w = w.toLowerCase();
        return w.length() > 5 ? w.substring(0, 5) : w;
    }

    /** Слова, из-за которых фраза скорее всего важная: договорённости, сроки, числа. */
    private static final Pattern IMPORTANT = Pattern.compile("\\d|нужно|надо|срок|важно|срочно|встреч|завтра|сегодня|решил|договорил|отмен|перенес|deadline|tomorrow|urgent|meeting");
    /** Речь без точек режется на куски такой длины по границе слова. */
    private static final int MAX_PIECE = 220;

    private static class Sentence {
        String author;
        String text;
        int order;
        double score;
        boolean question;
    }

    private static ArrayList<String> words(String s) {
        ArrayList<String> out = new ArrayList<>();
        Matcher m = WORD.matcher(s);
        while (m.find()) {
            String w = m.group().toLowerCase();
            if (STOP.contains(w)) continue;
            out.add(stem(w));
        }
        return out;
    }

    private static void score(ArrayList<Sentence> list) {
        HashMap<String, Integer> freq = new HashMap<>();
        for (Sentence s : list) {
            for (String w : new HashSet<>(words(s.text))) {
                Integer f = freq.get(w);
                freq.put(w, f == null ? 1 : f + 1);
            }
        }
        for (Sentence s : list) {
            ArrayList<String> ws = words(s.text);
            if (ws.isEmpty()) {
                s.score = 0;
                continue;
            }
            double sum = 0;
            for (String w : new HashSet<>(ws)) sum += freq.get(w);
            s.score = sum / (1 + Math.log(1 + ws.size()));
            if (ws.size() < 3) s.score *= 0.5;
            if (s.order == 0) s.score *= 1.2;
            if (IMPORTANT.matcher(s.text.toLowerCase()).find()) s.score *= 1.4;
        }
    }

    private static ArrayList<Sentence> split(String author, String text, int[] order, HashSet<String> seen) {
        ArrayList<Sentence> out = new ArrayList<>();
        if (TextUtils.isEmpty(text)) return out;
        for (String part : SPLIT.split(text)) {
            String rest = part.trim();
            while (rest.length() >= 2) {
                int end = rest.length();
                if (end > MAX_PIECE + 40) {
                    end = rest.lastIndexOf(' ', MAX_PIECE);
                    if (end < 80) end = MAX_PIECE;
                    if (Character.isHighSurrogate(rest.charAt(end - 1))) end--;
                }
                String t = rest.substring(0, end).trim();
                rest = rest.substring(end).trim();
                if (!seen.add(t.toLowerCase())) continue; // повторы не нужны
                Sentence s = new Sentence();
                s.author = author;
                s.text = rest.isEmpty() ? t : t + "…";
                s.order = order[0]++;
                s.question = t.endsWith("?");
                out.add(s);
            }
        }
        return out;
    }

    /** k лучших фраз; похожие на уже выбранные теряют вес, чтобы пересказ не повторялся. */
    private static ArrayList<Sentence> top(ArrayList<Sentence> list, int k) {
        ArrayList<Sentence> left = new ArrayList<>(list), out = new ArrayList<>();
        if (left.size() > 600) {
            Collections.sort(left, (a, b) -> Double.compare(b.score, a.score));
            left = new ArrayList<>(left.subList(0, 600));
        }
        while (out.size() < k && !left.isEmpty()) {
            Sentence best = Collections.max(left, (a, b) -> Double.compare(a.score, b.score));
            left.remove(best);
            out.add(best);
            HashSet<String> taken = new HashSet<>(words(best.text));
            for (Sentence s : left) {
                HashSet<String> ws = new HashSet<>(words(s.text));
                int all = ws.size();
                ws.retainAll(taken);
                if (all > 0) s.score /= 1 + 2.0 * ws.size() / (1 + all);
            }
        }
        Collections.sort(out, (a, b) -> Integer.compare(a.order, b.order));
        return out;
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1).trim() + "…";
    }

    /** Краткое содержание одного текста. */
    public static String summarize(String text) {
        int[] order = {0};
        ArrayList<Sentence> list = split(null, text, order, new HashSet<>());
        if (list.size() <= 3) return text.trim();
        score(list);
        int k = Math.max(2, Math.min(7, (int) Math.round(list.size() / 3.0)));
        StringBuilder sb = new StringBuilder();
        for (Sentence s : top(list, k)) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("• ").append(cut(s.text, 300));
        }
        return sb.toString();
    }

    // ---------- сообщение ----------

    private static boolean isVoiceLike(MessageObject m) {
        return m != null && (m.isVoice() || m.isRoundVideo());
    }

    public static void addMenuItem(MessageObject m, ArrayList<CharSequence> items, ArrayList<Integer> options, ArrayList<Integer> icons) {
        try {
            if (!enabled() || m == null || m.messageOwner == null) return;
            boolean ok = isVoiceLike(m) && m.isSent();
            if (!ok) {
                String t = m.messageOwner.message;
                ok = t != null && t.length() >= MIN_TEXT;
            }
            if (!ok) return;
            items.add("Кратко");
            options.add(OPTION_SUMMARY);
            icons.add(R.drawable.msg_list);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    /** @return true — пересказ (или ошибка) уже показан, false — ждём расшифровку, потом вызвать ещё раз. */
    public static boolean showForMessage(BaseFragment fragment, MessageObject m) {
        if (fragment == null || m == null || m.messageOwner == null) return true;
        if (!isVoiceLike(m)) {
            String text = m.messageOwner.message;
            if (!TextUtils.isEmpty(text)) show(fragment, "Кратко", summarize(text), text);
            return true;
        }
        TLRPC.Message o = m.messageOwner;
        if (o.voiceTranscriptionFinal) {
            if (TextUtils.isEmpty(o.voiceTranscription)) {
                SladkiyFeatures.toast("В записи не удалось разобрать слова");
            } else {
                show(fragment, m.isRoundVideo() ? "Кружок кратко" : "Голосовое кратко", summarize(o.voiceTranscription), o.voiceTranscription);
            }
            return true;
        }
        if (!org.telegram.ui.Components.TranscribeButton.requestForSummary(m)) {
            SladkiyFeatures.toast("Расшифровка недоступна. Включи «Голосовые в текст» в настройках SladkiyGram → Без Premium.");
            return true;
        }
        SladkiyFeatures.toast("Расшифровываю, пересказ откроется сам");
        return false;
    }

    // ---------- чат ----------

    private static String authorName(int account, MessageObject m) {
        if (m.isOutOwner()) return "Я";
        long id = m.getFromChatId();
        MessagesController mc = MessagesController.getInstance(account);
        if (id > 0) {
            TLRPC.User u = mc.getUser(id);
            if (u != null) return UserObject.getFirstName(u);
        } else if (id < 0) {
            TLRPC.Chat c = mc.getChat(-id);
            if (c != null) return c.title;
        }
        return "?";
    }

    /**
     * Пересказ чата: сообщения, которые были непрочитанными при открытии (readThrough < id <= topMessage),
     * а если их не было — последние 60. messages — список ChatActivity.messages (новые в начале).
     */
    public static void showForChat(BaseFragment fragment, ArrayList<MessageObject> messages, int unread, int readThrough, int topMessage) {
        if (fragment == null || messages == null) return;
        int account = fragment.getCurrentAccount();
        ArrayList<MessageObject> picked = new ArrayList<>();
        if (unread > 0) {
            for (int i = 0; i < messages.size() && picked.size() < 500; i++) {
                MessageObject m = messages.get(i);
                if (usable(m) && !m.isOutOwner() && m.getId() > readThrough && (topMessage <= 0 || m.getId() <= topMessage)) picked.add(m);
            }
        }
        boolean fresh = !picked.isEmpty();
        for (int i = 0; !fresh && i < messages.size() && picked.size() < 60; i++) {
            if (usable(messages.get(i))) picked.add(messages.get(i));
        }
        if (picked.isEmpty()) {
            SladkiyFeatures.toast("Нечего пересказывать");
            return;
        }
        Collections.reverse(picked);

        int[] order = {0};
        HashSet<String> seen = new HashSet<>();
        ArrayList<Sentence> all = new ArrayList<>();
        LinkedHashMap<String, Integer> authors = new LinkedHashMap<>();
        int voices = 0, voicesText = 0, media = 0, links = 0;
        for (MessageObject m : picked) {
            String a = authorName(account, m);
            Integer c = authors.get(a);
            authors.put(a, c == null ? 1 : c + 1);
            String text = m.messageOwner.message;
            if (isVoiceLike(m)) {
                voices++;
                if (!TextUtils.isEmpty(m.messageOwner.voiceTranscription)) {
                    voicesText++;
                    text = m.messageOwner.voiceTranscription;
                }
            } else if (m.messageOwner.media != null && !(m.messageOwner.media instanceof TLRPC.TL_messageMediaEmpty)
                    && !(m.messageOwner.media instanceof TLRPC.TL_messageMediaWebPage)) {
                media++;
            }
            if (text != null && (text.contains("http://") || text.contains("https://"))) links++;
            all.addAll(split(a, text, order, seen));
        }
        score(all);

        StringBuilder sb = new StringBuilder();
        sb.append(picked.size()).append(' ').append(plural(picked.size(), "сообщение", "сообщения", "сообщений"));
        if (authors.size() > 1) sb.append(" от ").append(authors.size()).append(' ').append(plural(authors.size(), "человека", "человек", "человек"));
        sb.append(fresh ? ", непрочитанные" : ", последние").append('\n');
        if (fresh && picked.size() < unread) {
            sb.append("Загружена только часть из ").append(unread).append(". Пролистай чат вверх, чтобы пересказать всё.\n");
        }
        if (authors.size() > 1) {
            ArrayList<Map.Entry<String, Integer>> top = new ArrayList<>(authors.entrySet());
            Collections.sort(top, (x, y) -> y.getValue() - x.getValue());
            sb.append("Больше всех писали: ");
            for (int i = 0; i < Math.min(3, top.size()); i++) {
                if (i > 0) sb.append(", ");
                sb.append(top.get(i).getKey()).append(" (").append(top.get(i).getValue()).append(')');
            }
            sb.append('\n');
        }
        if (voices > 0) {
            sb.append("Голосовых и кружков: ").append(voices);
            if (voicesText < voices) sb.append(", без расшифровки: ").append(voices - voicesText);
            sb.append('\n');
        }
        if (media > 0) sb.append("Медиа и файлов: ").append(media).append('\n');
        if (links > 0) sb.append("Ссылок: ").append(links).append('\n');

        ArrayList<Sentence> statements = new ArrayList<>(), questions = new ArrayList<>();
        for (Sentence s : all) (s.question ? questions : statements).add(s);
        int k = Math.max(2, Math.min(10, (int) Math.round(statements.size() / 5.0)));
        ArrayList<Sentence> main = top(statements, k);
        if (!main.isEmpty()) {
            sb.append("\nГлавное:\n");
            for (Sentence s : main) {
                sb.append("• ");
                if (authors.size() > 1) sb.append(s.author).append(": ");
                sb.append(cut(s.text, 220)).append('\n');
            }
        }
        ArrayList<Sentence> q = top(questions, 3);
        if (!q.isEmpty()) {
            sb.append("\nВопросы:\n");
            for (Sentence s : q) {
                sb.append("• ");
                if (authors.size() > 1) sb.append(s.author).append(": ");
                sb.append(cut(s.text, 200)).append('\n');
            }
        }
        if (voices > voicesText) {
            sb.append("\nЧтобы голосовые попали в пересказ, расшифруй их кнопкой «→A».");
        }
        show(fragment, "Пересказ", sb.toString().trim(), null);
    }

    private static boolean usable(MessageObject m) {
        return m != null && m.messageOwner != null && m.getId() > 0 && !(m.messageOwner instanceof TLRPC.TL_messageService);
    }

    private static String plural(int n, String one, String few, String many) {
        int m10 = n % 10, m100 = n % 100;
        if (m10 == 1 && m100 != 11) return one;
        if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return few;
        return many;
    }

    private static void show(BaseFragment fragment, String title, String summary, String full) {
        Context ctx = fragment.getParentActivity();
        if (ctx == null) return;
        AlertDialog.Builder b = new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setMessage(summary)
                .setPositiveButton("Закрыть", null)
                .setNegativeButton("Копировать", (d, w) -> {
                    AndroidUtilities.addToClipboard(summary);
                    SladkiyFeatures.toast("Скопировано");
                });
        if (full != null && !full.equals(summary)) {
            b.setNeutralButton("Полностью", (d, w) -> fragment.showDialog(new AlertDialog.Builder(ctx)
                    .setTitle("Полный текст")
                    .setMessage(full)
                    .setPositiveButton("Закрыть", null)
                    .create()));
        }
        fragment.showDialog(b.create());
    }
}

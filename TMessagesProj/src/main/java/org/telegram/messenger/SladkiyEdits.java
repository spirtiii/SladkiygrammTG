package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;

import org.telegram.tgnet.TLRPC;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SladkiyGram: история правок. Запоминаем текст сообщений, пока они проходят через приложение,
 * а когда приходит правка — сохраняем старый текст и показываем его маленьким шрифтом под сообщением.
 */
public class SladkiyEdits {

    private static final String PREFS = "sladkiy_edits";
    private static final int MAX_SEEN = 8000;
    private static final int MAX_SAVED = 3000;

    /** Метка, чтобы не добавить старый текст дважды. */
    public static class Mark extends RelativeSizeSpan {
        public Mark() {
            super(0.78f);
        }
    }

    private static final LinkedHashMap<String, String> seen = new LinkedHashMap<String, String>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > MAX_SEEN;
        }
    };

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String key(int account, TLRPC.Message m) {
        long d = m.peer_id != null && m.peer_id.channel_id != 0 ? -m.peer_id.channel_id : 0;
        return account + "_" + d + "_" + m.id;
    }

    /** Новое сообщение пришло — запомнить его текст. */
    public static void seen(int account, TLRPC.Message m) {
        if (m == null || m.id <= 0 || TextUtils.isEmpty(m.message)) return;
        try {
            String k = key(account, m);
            synchronized (seen) {
                if (!seen.containsKey(k)) seen.put(k, m.message);
            }
        } catch (Exception ignore) {
        }
    }

    /** Пришла правка: если старый текст известен и отличается — сохранить его. */
    public static void onEdit(int account, TLRPC.Message m) {
        if (m == null || m.id <= 0) return;
        SladkiyConfig.load();
        if (!SladkiyConfig.keepEdits) return;
        try {
            String k = key(account, m);
            String old;
            synchronized (seen) {
                old = seen.get(k);
            }
            if (old == null) {
                java.util.ArrayList<MessageObject> lasts = MessagesController.getInstance(account).dialogMessage.get(MessageObject.getDialogId(m));
                if (lasts != null) {
                    for (MessageObject last : lasts) {
                        if (last != null && last.getId() == m.id && last.messageOwner != null) {
                            old = last.messageOwner.message;
                        }
                    }
                }
            }
            String now = m.message == null ? "" : m.message;
            if (old == null || old.equals(now)) return;
            SharedPreferences p = prefs();
            if (!p.contains(k)) {
                SharedPreferences.Editor e = p.edit();
                if (p.getAll().size() > MAX_SAVED) e.clear();
                e.putString(k, old).apply();
            }
            synchronized (seen) {
                seen.put(k, now);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public static String original(MessageObject msg) {
        if (msg == null || msg.messageOwner == null || msg.getId() <= 0) return null;
        SladkiyConfig.load();
        if (!SladkiyConfig.keepEdits) return null;
        String old = prefs().getString(key(msg.currentAccount, msg.messageOwner), null);
        if (old == null || old.equals(msg.messageOwner.message)) return null;
        return old;
    }

    /** Что было до правки, даже если показ правок выключен. */
    public static String saved(int account, TLRPC.Message m) {
        return prefs().getString(key(account, m), null);
    }

    public static Map<String, String> all() {
        java.util.HashMap<String, String> out = new java.util.HashMap<>();
        for (Map.Entry<String, ?> e : prefs().getAll().entrySet()) {
            if (e.getValue() instanceof String) out.put(e.getKey(), (String) e.getValue());
        }
        return out;
    }

    /** Убрать надпись «изменено», если под сообщением показан старый текст. */
    public static boolean hideEditedLabel(MessageObject msg) {
        return original(msg) != null;
    }

    /** Добавить старый текст маленьким шрифтом под сообщением. */
    public static CharSequence decorate(MessageObject msg, CharSequence text) {
        if (text == null || msg == null || msg.messageOwner == null) return text;
        seen(msg.currentAccount, msg.messageOwner);
        String old = original(msg);
        if (old == null) return text;
        if (text instanceof Spanned && ((Spanned) text).getSpans(0, text.length(), Mark.class).length > 0) return text;
        SpannableStringBuilder sb = new SpannableStringBuilder(text);
        int start = sb.length();
        String shortOld = old.length() > 500 ? old.substring(0, 500) + "…" : old;
        sb.append("\n✏️ было: ").append(shortOld);
        sb.setSpan(new Mark(), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.ITALIC), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    public static void clear() {
        synchronized (seen) {
            seen.clear();
        }
        prefs().edit().clear().apply();
    }

    public static int count() {
        return prefs().getAll().size();
    }
}

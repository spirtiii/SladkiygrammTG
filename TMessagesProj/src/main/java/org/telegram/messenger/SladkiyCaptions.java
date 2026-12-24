package org.telegram.messenger;

import org.telegram.ui.Components.TranslateAlert2;
import org.telegram.ui.Dictation.DictationAsr;
import org.telegram.ui.Dictation.LiveCaptions;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Locale;

/**
 * SladkiyGram: субтитры в личном звонке и перевод субтитров.
 * Слушает звук собеседника на пути в динамик и отдаёт его движку распознавания, который уже есть в Telegram
 * ({@link LiveCaptions}, на этом телефоне). Перевод тоже на телефоне, в сеть чужие слова не уходят никогда:
 * если языка нет в ML Kit, остаётся текст без перевода. Ничего не сохраняется.
 */
public final class SladkiyCaptions {

    public static final String KEY = "callCaptions", TRANSLATE = "captionsTranslate";

    /** Под этим номером движок видит собеседника (0 занят своим микрофоном). */
    public static final int FRIEND = 1;

    private static final int RATE = 16000;
    private static final int MAX = RATE * 8; // читатель завис — держим только последние 8 секунд

    private SladkiyCaptions() {
    }

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, false);
    }

    public static boolean translates() {
        return SladkiyFeatures.bool(TRANSLATE, true);
    }

    /** Язык, на который переводим: тот же, что выбран для перевода сообщений. */
    public static String language() {
        return norm(TranslateAlert2.getToLanguage());
    }

    /** Есть ли чем распознавать: модели речи раздаёт сервер Telegram. */
    public static boolean available() {
        return DictationAsr.isUsable();
    }

    // ===================== звук =====================

    private static volatile boolean listening;
    private static final short[] ring = new short[MAX];
    private static int size;

    /** Поток звука звонка: блок в 10 мс, который сейчас прозвучит в динамике. Буфер не меняем. */
    public static void onPlayout(ByteBuffer buffer, int bytes, int rate, int channels) {
        if (!listening || rate <= 0 || channels <= 0 || bytes <= 0) return;
        ByteBuffer b = buffer.duplicate().order(ByteOrder.nativeOrder());
        b.position(0);
        push(b, bytes / 2 / channels, rate, channels);
    }

    static void push(ByteBuffer b, int frames, int rate, int channels) {
        double step = rate / (double) RATE;
        int out = (int) (frames / step);
        synchronized (ring) {
            if (size + out > MAX) {
                int drop = Math.min(size, size + out - MAX);
                System.arraycopy(ring, drop, ring, 0, size - drop);
                size -= drop;
            }
            for (int i = 0; i < out && size < MAX; i++) {
                int from = (int) (i * step), to = Math.min(frames, Math.max(from + 1, (int) ((i + 1) * step)));
                int sum = 0;
                for (int j = from * channels; j < to * channels; j++) sum += b.getShort(j * 2);
                ring[size++] = (short) (sum / Math.max(1, (to - from) * channels));
            }
        }
    }

    /** Звук собеседника в том же виде, в каком его отдаёт групповой звонок: номер, длина, PCM16. */
    static byte[] read() {
        synchronized (ring) {
            if (size == 0) return null;
            ByteBuffer b = ByteBuffer.allocate(8 + size * 2).order(ByteOrder.LITTLE_ENDIAN);
            b.putInt(FRIEND).putInt(size);
            for (int i = 0; i < size; i++) b.putShort(ring[i]);
            size = 0;
            return b.array();
        }
    }

    public static final LiveCaptions.Source SOURCE = new LiveCaptions.Source() {
        @Override
        public void enable(boolean on) {
            synchronized (ring) {
                size = 0;
            }
            listening = on;
        }

        @Override
        public byte[] read() {
            return SladkiyCaptions.read();
        }
    };

    // ===================== перевод =====================

    public interface Translated {
        /** Главный поток. null — переводить нечего: тот же язык или такого перевода на телефоне нет. */
        void done(String text);
    }

    /** Перевод растущей фразы: не чаще раза в {@link #PAUSE}, старый ответ новый не перебивает. */
    public static final class Translator {
        private static final long PAUSE = 600;

        private static final class Phrase {
            String wanted, sent;
            long at;
            int asked, got;
            boolean waiting;
        }

        private final HashMap<Long, Phrase> phrases = new HashMap<>();
        private boolean stopped;

        /** {@code lang} — язык, который услышал движок, или null: тогда узнаём по самому тексту. */
        public void translate(long id, String text, String lang, boolean ended, Translated done) {
            if (stopped || !translates() || text == null || text.trim().length() < 2) return;
            Phrase p = phrases.get(id);
            if (p == null) phrases.put(id, p = new Phrase());
            p.wanted = text;
            long wait = ended ? 0 : p.at + PAUSE - android.os.SystemClock.elapsedRealtime();
            if (wait <= 0) {
                send(id, p, lang, done);
            } else if (!p.waiting) {
                p.waiting = true;
                Phrase phrase = p;
                AndroidUtilities.runOnUIThread(() -> {
                    phrase.waiting = false;
                    send(id, phrase, lang, done);
                }, wait);
            }
            if (ended) phrases.remove(id);
        }

        private void send(long id, Phrase p, String lang, Translated done) {
            if (stopped || p.wanted == null || p.wanted.equals(p.sent)) return;
            p.sent = p.wanted;
            p.at = android.os.SystemClock.elapsedRealtime();
            int number = ++p.asked;
            onDevice(p.wanted, lang, language(), result -> {
                if (stopped || number < p.got) return;
                p.got = number;
                done.done(result);
            });
        }

        public void stop() {
            stopped = true;
            phrases.clear();
        }
    }

    private static void onDevice(String text, String from, String to, Translated done) {
        if (from != null) {
            SladkiyTranslate.onDevice(text, norm(from), to, done::done);
            return;
        }
        LanguageDetector.detectLanguage(text, lng -> SladkiyTranslate.onDevice(text, norm(lng), to, done::done), e -> done.done(null));
    }

    static String norm(String lng) {
        if (lng == null) return null;
        int i = lng.indexOf('-');
        if (i < 0) i = lng.indexOf('_');
        return (i > 0 ? lng.substring(0, i) : lng).toLowerCase(Locale.US);
    }
}

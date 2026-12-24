package org.telegram.messenger;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import org.telegram.ui.Components.TranslateAlert2;

import java.util.HashMap;

/**
 * SladkiyGram: перевод без Premium. Сначала на телефоне (ML Kit, модель языка скачивается один раз),
 * если язык не поддерживается или модель не скачалась — через бесплатный онлайн-переводчик.
 */
public class SladkiyTranslate {

    private static final HashMap<String, Translator> translators = new HashMap<>();

    public static void translate(String text, String toLang, Utilities.Callback<String> done) {
        if (text == null || text.isEmpty()) {
            done.run(text);
            return;
        }
        LanguageDetector.detectLanguage(text, from -> translate(text, from, toLang, done), e -> translate(text, "und", toLang, done));
    }

    private static String norm(String lng) {
        if (lng == null) return null;
        int i = lng.indexOf('-');
        if (i > 0) lng = lng.substring(0, i);
        i = lng.indexOf('_');
        if (i > 0) lng = lng.substring(0, i);
        return lng.toLowerCase();
    }

    private static void translate(String text, String fromLang, String toLang, Utilities.Callback<String> done) {
        final String from = norm(fromLang), to = norm(toLang);
        if (from != null && from.equals(to)) {
            done.run(text);
            return;
        }
        final String src = from == null ? null : TranslateLanguage.fromLanguageTag(from);
        final String dst = to == null ? null : TranslateLanguage.fromLanguageTag(to);
        if (src == null || dst == null) {
            online(text, from, to, done);
            return;
        }
        final Translator translator = get(src, dst);
        try {
            translator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                    .addOnSuccessListener(v -> translator.translate(text)
                            .addOnSuccessListener(done::run)
                            .addOnFailureListener(e -> online(text, from, to, done)))
                    .addOnFailureListener(e -> online(text, from, to, done));
        } catch (Throwable e) {
            online(text, from, to, done);
        }
    }

    /**
     * Только на телефоне, в сеть текст не уходит (субтитры звонка, текст с фото). Модель языка скачивается один раз.
     * null — тот же язык или такого перевода на телефоне нет.
     */
    public static void onDevice(String text, String from, String to, Utilities.Callback<String> done) {
        final String src = from == null ? null : TranslateLanguage.fromLanguageTag(from), dst = to == null ? null : TranslateLanguage.fromLanguageTag(to);
        if (src == null || dst == null || src.equals(dst)) {
            done.run(null);
            return;
        }
        try {
            final Translator t = get(src, dst);
            t.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                    .addOnSuccessListener(v -> t.translate(text).addOnSuccessListener(done::run).addOnFailureListener(e -> done.run(null)))
                    .addOnFailureListener(e -> done.run(null));
        } catch (Throwable e) {
            FileLog.e(e);
            done.run(null);
        }
    }

    private static Translator get(String src, String dst) {
        final String key = src + ">" + dst;
        synchronized (translators) {
            Translator t = translators.get(key);
            if (t == null) {
                t = Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(dst).build());
                translators.put(key, t);
            }
            return t;
        }
    }

    private static void online(String text, String from, String to, Utilities.Callback<String> done) {
        TranslateAlert2.alternativeTranslate(text, from == null || "und".equals(from) ? null : from, to, (result, rateLimit) -> done.run(result));
    }
}

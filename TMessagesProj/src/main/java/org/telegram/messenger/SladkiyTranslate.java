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
        final String key = src + ">" + dst;
        Translator t;
        synchronized (translators) {
            t = translators.get(key);
            if (t == null) {
                t = Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(dst).build());
                translators.put(key, t);
            }
        }
        final Translator translator = t;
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

    private static void online(String text, String from, String to, Utilities.Callback<String> done) {
        TranslateAlert2.alternativeTranslate(text, from == null || "und".equals(from) ? null : from, to, (result, rateLimit) -> done.run(result));
    }
}

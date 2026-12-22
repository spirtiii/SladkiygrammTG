package org.telegram.messenger;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Build;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * SladkiyGram: войсченджер. Меняет голос прямо в потоке с микрофона (16 бит PCM):
 * в звонках (WebRtcAudioRecord), голосовых (MediaController, AudioCapture) и кружках
 * (RoundVideoCodecRecorder, CameraView). Чистая Java, задержка — около 40 мс.
 */
public class SladkiyVoice {

    public static final String EFFECT = "voiceFx";        // индекс NAMES
    public static final String IN_CALLS = "voiceCalls";
    public static final String IN_VOICE = "voiceMsgs";
    public static final String IN_ROUND = "voiceRound";

    public static final String[] NAMES = {"Выключен", "Бурундук", "Повыше", "Пониже", "Монстр", "Робот", "Эхо", "Рация", "Пришелец"};
    private static final int FX_OFF = 0, FX_CHIPMUNK = 1, FX_HIGH = 2, FX_LOW = 3, FX_MONSTER = 4, FX_ROBOT = 5,
            FX_ECHO = 6, FX_RADIO = 7, FX_ALIEN = 8;

    public static final int SRC_CALL = 0, SRC_VOICE = 1, SRC_ROUND = 2, SRC_PREVIEW = 3;
    private static final Chain[] chains = new Chain[4];

    public static int effect() {
        return Math.max(0, Math.min(NAMES.length - 1, SladkiyFeatures.integer(EFFECT, 0)));
    }

    /** Голос, выбранный прямо в звонке: действует до его конца. -1 — как в настройках. */
    public static volatile int callEffect = -1;

    public static boolean forCalls() {
        return callEffect() != FX_OFF;
    }

    public static int callEffect() {
        int own = callEffect;
        return own >= 0 ? own : SladkiyFeatures.bool(IN_CALLS, true) ? effect() : FX_OFF;
    }

    public static boolean forVoice() {
        return effect() != FX_OFF && SladkiyFeatures.bool(IN_VOICE, true);
    }

    public static boolean forRound() {
        return effect() != FX_OFF && SladkiyFeatures.bool(IN_ROUND, true);
    }

    private static boolean enabledFor(int src) {
        switch (src) {
            case SRC_CALL: return forCalls();
            case SRC_VOICE: return forVoice();
            case SRC_ROUND: return forRound();
            default: return effect() != FX_OFF;
        }
    }

    /** Звонки: вызывается из потока записи WebRTC. */
    public static void processCall(ByteBuffer buf, int bytes, int sampleRate, int channels) {
        process(buf, 0, bytes, sampleRate, channels, SRC_CALL);
        SladkiyCall.mix(buf, bytes, sampleRate, channels);
    }

    /** Обработать байты [offset, offset+bytes) буфера на месте. */
    public static void process(ByteBuffer buf, int offset, int bytes, int sampleRate, int channels, int src) {
        if (buf == null || bytes < 2 || sampleRate <= 0 || !enabledFor(src)) return;
        try {
            Chain c = chains[src];
            int fx = src == SRC_CALL ? callEffect() : effect();
            long now = System.currentTimeMillis();
            channels = Math.max(1, Math.min(2, channels));
            if (c == null || c.fx != fx || c.sampleRate != sampleRate || c.channels != channels || now - c.lastUse > 400) {
                c = new Chain(fx, sampleRate, channels);
                chains[src] = c;
            }
            c.lastUse = now;
            ByteBuffer b = buf.duplicate().order(ByteOrder.nativeOrder());
            int frames = bytes / 2 / channels;
            for (int i = 0; i < frames; i++) {
                for (int ch = 0; ch < channels; ch++) {
                    int pos = offset + (i * channels + ch) * 2;
                    float x = b.getShort(pos) / 32768f;
                    float y = c.fxs[ch].run(x);
                    if (y > 1f) y = 1f;
                    else if (y < -1f) y = -1f;
                    b.putShort(pos, (short) (y * 32767f));
                }
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    // ===================== эффекты =====================

    private static class Chain {
        final int fx, sampleRate, channels;
        final Effect[] fxs;
        long lastUse;

        Chain(int fx, int sr, int channels) {
            this.fx = fx;
            this.sampleRate = sr;
            this.channels = channels;
            fxs = new Effect[channels];
            for (int i = 0; i < channels; i++) fxs[i] = make(fx, sr);
        }
    }

    private interface Effect {
        float run(float x);
    }

    private static Effect make(int fx, int sr) {
        switch (fx) {
            case FX_CHIPMUNK: return new Pitch(sr, 1.6f);
            case FX_HIGH: return new Pitch(sr, 1.25f);
            case FX_LOW: return new Pitch(sr, 0.8f);
            case FX_MONSTER: {
                Pitch p = new Pitch(sr, 0.62f);
                return x -> (float) Math.tanh(p.run(x) * 1.8f) * 0.9f;
            }
            case FX_ROBOT: return new Ring(sr, 55f, 1f);
            case FX_ECHO: return new Echo(sr);
            case FX_RADIO: return new Radio(sr);
            case FX_ALIEN: {
                Pitch p = new Pitch(sr, 1.15f);
                Ring r = new Ring(sr, 420f, 0.55f);
                return x -> r.run(p.run(x));
            }
        }
        return x -> x;
    }

    /** Сдвиг высоты: две читающие головки по линии задержки с плавной сменой (как в студийных «harmonizer»). */
    private static class Pitch implements Effect {
        private final float[] line;
        private final int size, window;
        private final float step;
        private int w;
        private float phase;

        Pitch(int sr, float ratio) {
            window = Math.max(256, sr / 24); // ~42 мс
            size = window * 2 + 4;
            line = new float[size];
            step = (1f - ratio) / window;
        }

        private float read(float delay) {
            float pos = w - delay;
            while (pos < 0) pos += size;
            int i0 = (int) pos;
            float f = pos - i0;
            int i1 = i0 + 1 >= size ? 0 : i0 + 1;
            return line[i0] * (1 - f) + line[i1] * f;
        }

        @Override
        public float run(float x) {
            line[w] = x;
            phase += step;
            if (phase >= 1f) phase -= 1f;
            else if (phase < 0f) phase += 1f;
            float p2 = phase + 0.5f;
            if (p2 >= 1f) p2 -= 1f;
            float g1 = (float) Math.sin(Math.PI * phase);
            float g2 = (float) Math.sin(Math.PI * p2);
            float y = g1 * g1 * read(phase * window) + g2 * g2 * read(p2 * window);
            if (++w >= size) w = 0;
            return y;
        }
    }

    /** Кольцевая модуляция: металлический «робот». */
    private static class Ring implements Effect {
        private final double inc;
        private final float mix;
        private double t;

        Ring(int sr, float freq, float mix) {
            inc = 2 * Math.PI * freq / sr;
            this.mix = mix;
        }

        @Override
        public float run(float x) {
            t += inc;
            if (t > 2 * Math.PI) t -= 2 * Math.PI;
            float m = (float) Math.sin(t) * x * 1.4f;
            return m * mix + x * (1 - mix);
        }
    }

    private static class Echo implements Effect {
        private final float[] line;
        private int w;

        Echo(int sr) {
            line = new float[sr * 22 / 100]; // 220 мс
        }

        @Override
        public float run(float x) {
            float d = line[w];
            float y = x + d * 0.5f;
            line[w] = x + d * 0.35f;
            if (++w >= line.length) w = 0;
            return y * 0.8f;
        }
    }

    /** Полоса 400–2800 Гц и перегруз, как у рации. */
    private static class Radio implements Effect {
        private final float hp, lp;
        private float hpPrevX, hpPrevY, lp1, lp2;
        private int n;

        Radio(int sr) {
            hp = (float) Math.exp(-2 * Math.PI * 400 / sr);
            lp = 1 - (float) Math.exp(-2 * Math.PI * 2800 / sr);
        }

        @Override
        public float run(float x) {
            float h = hp * (hpPrevY + x - hpPrevX);
            hpPrevX = x;
            hpPrevY = h;
            lp1 += lp * (h - lp1);
            lp2 += lp * (lp1 - lp2);
            float y = (float) Math.tanh(lp2 * 4f) * 0.7f;
            n = n * 1103515245 + 12345;
            return y + ((n >> 16) & 0x7fff) / 32768f * 0.015f;
        }
    }

    // ===================== послушать себя =====================

    private static volatile boolean previewing;

    /** Записать 3 секунды и проиграть с эффектом. @return текст ошибки или null. */
    public static String preview(Activity activity, Runnable onDone) {
        if (previewing) return "Уже слушаем";
        if (effect() == FX_OFF) return "Сначала выбери эффект";
        if (Build.VERSION.SDK_INT >= 23 && activity != null
                && activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 3);
            return "Разреши микрофон и нажми ещё раз";
        }
        previewing = true;
        new Thread(() -> {
            final int sr = 48000;
            AudioRecord rec = null;
            AudioTrack track = null;
            try {
                int min = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                rec = new AudioRecord(MediaRecorder.AudioSource.MIC, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192));
                ByteBuffer all = ByteBuffer.allocateDirect(sr * 2 * 3).order(ByteOrder.nativeOrder());
                byte[] chunk = new byte[4096];
                rec.startRecording();
                while (all.remaining() > 0) {
                    int n = rec.read(chunk, 0, Math.min(chunk.length, all.remaining()));
                    if (n <= 0) break;
                    all.put(chunk, 0, n);
                }
                rec.stop();
                int len = all.position();
                chains[SRC_PREVIEW] = null;
                process(all, 0, len, sr, 1, SRC_PREVIEW);
                byte[] out = new byte[len];
                all.position(0);
                all.get(out, 0, len);
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(Math.max(len, 4096))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();
                track.write(out, 0, len);
                track.play();
                Thread.sleep(len * 1000L / (sr * 2) + 300);
            } catch (Throwable e) {
                FileLog.e(e);
                SladkiyFeatures.toast("Не получилось записать звук");
            } finally {
                try {
                    if (rec != null) rec.release();
                } catch (Throwable ignore) {
                }
                try {
                    if (track != null) {
                        track.stop();
                        track.release();
                    }
                } catch (Throwable ignore) {
                }
                previewing = false;
                if (onDone != null) AndroidUtilities.runOnUIThread(onDone);
            }
        }, "SladkiyVoicePreview").start();
        return null;
    }
}

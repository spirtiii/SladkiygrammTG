package org.telegram.messenger;

import android.content.SharedPreferences;
import android.os.SystemClock;

import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.exoplayer.audio.TeeAudioProcessor;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/**
 * SladkiyGram: эквалайзер музыки. Семь полос и отдельный бас, на выходе ограничитель, чтобы громкое не хрипело.
 * Заодно даёт обложке громкость «сейчас» ({@link #level}) и плавно глушит звук по таймеру сна ({@link #fade}).
 * Стоит в цепочке ExoPlayer, работает на потоке плеера, только для музыки.
 */
public final class SladkiyEqualizer extends BaseAudioProcessor {

    public static final float[] FREQS = {60, 150, 400, 1000, 2400, 6000, 15000};
    public static final String[] FREQ_NAMES = {"60", "150", "400", "1к", "2,4к", "6к", "15к"};
    /** Полосы от −12 до +12 дБ, бас от 0 до 12. */
    public static final int RANGE = 12;
    private static final float SHELF = 110;

    public static final String[] PRESETS = {"Ровно", "Бас", "Мощный бас", "Вокал", "Рок", "Электро", "Мягко", "Ярко"};
    private static final float[][] PRESET = { // семь полос и бас
            {0, 0, 0, 0, 0, 0, 0, 0},
            {2, 2, 0, 0, 0, 0, 1, 5},
            {4, 3, 0, -1, 0, 1, 2, 9},
            {-3, -2, 1, 4, 4, 2, 0, 0},
            {4, 2, -1, -1, 1, 3, 4, 2},
            {4, 2, 0, -2, 1, 3, 4, 4},
            {1, 1, 0, 0, -2, -4, -5, 2},
            {-1, 0, 0, 1, 3, 5, 6, 0}};

    private static final String KEY_ON = "eq_on", KEY_BANDS = "eq_bands";

    private static volatile float[] target;

    /** Семь полос и бас последним. */
    public static float[] bands() {
        float[] out = new float[FREQS.length + 1];
        String[] saved = SladkiyMusic.prefs().getString(KEY_BANDS, "").split(",");
        for (int i = 0; i < out.length && i < saved.length; i++) {
            try {
                out[i] = Math.max(i == FREQS.length ? 0 : -RANGE, Math.min(RANGE, Float.parseFloat(saved[i])));
            } catch (Exception ignore) {
            }
        }
        return out;
    }

    public static boolean on() {
        return SladkiyMusic.prefs().getBoolean(KEY_ON, false);
    }

    public static void set(boolean on, float[] bands) {
        StringBuilder s = new StringBuilder();
        for (float b : bands) s.append(s.length() == 0 ? "" : ",").append(Math.round(b * 2) / 2f);
        SharedPreferences.Editor e = SladkiyMusic.prefs().edit();
        e.putBoolean(KEY_ON, on).putString(KEY_BANDS, s.toString()).apply();
        target = on ? bands.clone() : new float[FREQS.length + 1];
    }

    public static float[] preset(int index) {
        return PRESET[index].clone();
    }

    /** Какой набор сейчас стоит, -1 — свой. */
    public static int presetOf(float[] bands) {
        for (int i = 0; i < PRESET.length; i++) {
            boolean same = true;
            for (int b = 0; b < bands.length; b++) same &= Math.abs(PRESET[i][b] - bands[b]) < 0.3f;
            if (same) return i;
        }
        return -1;
    }

    /** Громкость от таймера сна: 1 — обычная, 0 — тишина. */
    static volatile float fade = 1;

    private static float[] target() {
        float[] t = target;
        if (t == null) target = t = on() ? bands() : new float[FREQS.length + 1];
        return t;
    }

    // ---------- фильтры ----------

    /** b0 b1 b2 a1 a2 фильтра полосы, последняя полоса — подъём всех низов. */
    private static void design(double[] c, int band, double db, double rate) {
        boolean shelf = band == FREQS.length;
        double f = Math.min(shelf ? SHELF : FREQS[band], rate * 0.45), a = Math.pow(10, db / 40), w = 2 * Math.PI * f / rate, cos = Math.cos(w), sin = Math.sin(w), a0;
        if (shelf) {
            double s = 2 * Math.sqrt(a) * sin / 2 * Math.sqrt(2);
            a0 = a + 1 + (a - 1) * cos + s;
            c[0] = a * (a + 1 - (a - 1) * cos + s) / a0;
            c[1] = 2 * a * (a - 1 - (a + 1) * cos) / a0;
            c[2] = a * (a + 1 - (a - 1) * cos - s) / a0;
            c[3] = -2 * (a - 1 + (a + 1) * cos) / a0;
            c[4] = (a + 1 + (a - 1) * cos - s) / a0;
        } else {
            double alpha = sin / (2 * 1.05);
            a0 = 1 + alpha / a;
            c[0] = (1 + alpha * a) / a0;
            c[1] = -2 * cos / a0;
            c[2] = (1 - alpha * a) / a0;
            c[3] = c[1];
            c[4] = (1 - alpha / a) / a0;
        }
    }

    /** Насколько громче станет частота, дБ. По этой же формуле рисуется кривая на экране. */
    public static double response(float[] bands, double freq) {
        double[] c = new double[5];
        double w = 2 * Math.PI * freq / 48000, sum = 0;
        for (int b = 0; b < bands.length; b++) {
            if (bands[b] == 0) continue;
            design(c, b, bands[b], 48000);
            double cos = Math.cos(w), cos2 = Math.cos(2 * w), sin = Math.sin(w), sin2 = Math.sin(2 * w);
            double nr = c[0] + c[1] * cos + c[2] * cos2, ni = c[1] * sin + c[2] * sin2, dr = 1 + c[3] * cos + c[4] * cos2, di = c[3] * sin + c[4] * sin2;
            sum += 10 * Math.log10((nr * nr + ni * ni) / (dr * dr + di * di));
        }
        return sum;
    }

    /** Запас, чтобы поднятые полосы не упирались в потолок: половину берёт он, остальное ограничитель. */
    private static double headroom(float[] bands) {
        double max = 0;
        for (double f = 30; f < 18000; f *= 1.3) max = Math.max(max, response(bands, f));
        return max * 0.5;
    }

    // ---------- обработка ----------

    private static final int BLOCK_MS = 20;

    private int channels, rate, block;
    private boolean floats;
    private final float[] now = new float[FREQS.length + 1];
    private float[] seen;
    private double room, preamp = 1;
    private final double[][] coefs = new double[FREQS.length + 1][5];
    private double[][] state;
    private float[] samples = new float[0];
    private float gain = 1, limiter;

    @Override
    protected AudioFormat onConfigure(AudioFormat in) {
        boolean known = in.encoding == C.ENCODING_PCM_16BIT || in.encoding == C.ENCODING_PCM_FLOAT;
        return known && in.channelCount > 0 && in.channelCount <= 8 ? in : AudioFormat.NOT_SET;
    }

    @Override
    protected void onFlush(AudioProcessor.StreamMetadata metadata) {
        channels = inputAudioFormat.channelCount;
        rate = inputAudioFormat.sampleRate;
        floats = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT;
        if (channels <= 0) return;
        block = Math.max(1, rate * BLOCK_MS / 1000);
        state = new double[(FREQS.length + 1) * channels][2];
        seen = target();
        System.arraycopy(seen, 0, now, 0, now.length);
        room = headroom(now);
        preamp = Math.pow(10, -room / 20);
        for (int b = 0; b < now.length; b++) design(coefs[b], b, now[b], rate);
        limiter = 0;
        lastStamp = 0;
    }

    @Override
    public void queueInput(ByteBuffer input) {
        int bytes = input.remaining(), size = floats ? 4 : 2, count = bytes / size;
        if (bytes == 0) return;
        ByteBuffer out = replaceOutputBuffer(bytes);
        if (samples.length < count) samples = new float[count];
        ByteBuffer src = input.duplicate().order(ByteOrder.nativeOrder());
        if (floats) {
            FloatBuffer f = src.asFloatBuffer();
            f.get(samples, 0, count);
        } else {
            ShortBuffer s = src.asShortBuffer();
            for (int i = 0; i < count; i++) samples[i] = s.get(i) / 32768f;
        }
        for (int at = 0; at < count; at += block * channels) work(at, Math.min(count, at + block * channels));
        if (floats) out.asFloatBuffer().put(samples, 0, count);
        else for (int i = 0; i < count; i++) out.putShort(i * 2, (short) Math.max(-32768, Math.min(32767, Math.round(samples[i] * 32768f))));
        input.position(input.limit());
        out.position(0).limit(bytes);
    }

    private void work(int from, int to) {
        double loud = preamp;
        follow();
        boolean flat = room == 0 && preamp == 1 && loud == 1;
        for (float b : now) flat &= b == 0;
        float want = fade;
        int frames = (to - from) / channels;
        if (!flat) {
            for (int b = 0; b < now.length; b++) {
                if (now[b] == 0) continue;
                double[] c = coefs[b];
                for (int ch = 0; ch < channels; ch++) {
                    double[] z = state[b * channels + ch];
                    double z0 = z[0], z1 = z[1];
                    for (int i = from + ch; i < to; i += channels) {
                        double x = samples[i], y = c[0] * x + z0;
                        z0 = c[1] * x - c[3] * y + z1;
                        z1 = c[2] * x - c[4] * y;
                        samples[i] = (float) y;
                    }
                    z[0] = Math.abs(z0) < 1e-12 ? 0 : z0;
                    z[1] = Math.abs(z1) < 1e-12 ? 0 : z1;
                }
            }
        }
        double louder = (preamp - loud) / Math.max(1, frames);
        float step = (want - gain) / Math.max(1, frames), release = (float) Math.exp(-1f / (rate * 0.18f)), low = 0, all = 0;
        for (int i = from; i < to; i += channels) {
            gain += step;
            loud += louder;
            float peak = 0, mono = 0;
            for (int ch = 0; ch < channels && i + ch < to; ch++) {
                if (!flat) samples[i + ch] *= (float) loud;
                peak = Math.max(peak, Math.abs(samples[i + ch]));
                mono += samples[i + ch];
            }
            limiter = Math.max(peak, limiter * release);
            float g = gain * (!flat && limiter > 0.97f ? 0.97f / limiter : 1);
            if (g != 1) for (int ch = 0; ch < channels && i + ch < to; ch++) samples[i + ch] *= g;
            mono /= channels;
            lowPass += (mono - lowPass) * Math.min(1, 2 * (float) Math.PI * 160 / rate);
            low += lowPass * lowPass;
            all += mono * mono;
        }
        gain = want;
        remember((float) Math.sqrt(low / Math.max(1, frames)), (float) Math.sqrt(all / Math.max(1, frames)), frames * 1000L / rate);
    }

    /** Полосы едут к новым значениям понемногу, иначе в звуке щёлкает. */
    private void follow() {
        float[] t = target();
        boolean moving = false;
        for (int b = 0; b < now.length; b++) {
            if (now[b] == t[b]) continue;
            float d = t[b] - now[b];
            now[b] = Math.abs(d) < 0.8f ? t[b] : now[b] + Math.signum(d) * 0.8f;
            design(coefs[b], b, now[b], rate);
            if (now[b] == 0) for (int ch = 0; ch < channels; ch++) state[b * channels + ch][0] = state[b * channels + ch][1] = 0;
            moving = true;
        }
        if (moving || seen != t) {
            seen = t;
            room = headroom(now);
        }
        double want = Math.pow(10, -room / 20);
        preamp = Math.abs(want - preamp) < 0.02 ? want : preamp + Math.signum(want - preamp) * 0.02;
    }

    // ---------- громкость для обложки ----------

    private static final int RING = 128;
    private static final long[] stamps = new long[RING];
    private static final float[] lows = new float[RING], alls = new float[RING];
    private static volatile int head;
    private float lowPass;
    private long lastStamp;

    /** Плеер обрабатывает звук заранее, поэтому запоминаем, когда этот кусочек дойдёт до уха. */
    private void remember(float low, float all, long ms) {
        lastStamp = Math.max(SystemClock.elapsedRealtime(), lastStamp + ms);
        int i = (head + 1) % RING;
        stamps[i] = lastStamp;
        lows[i] = low;
        alls[i] = all;
        head = i;
    }

    /** Громкость прямо сейчас, 0…1. */
    public static float level(boolean bass) {
        long time = SystemClock.elapsedRealtime();
        for (int n = 0, i = head; n < RING; n++, i = (i + RING - 1) % RING) {
            if (stamps[i] == 0 || time - stamps[i] > 250) return 0;
            if (stamps[i] <= time) return Math.min(1, bass ? lows[i] * 3.2f : alls[i] * 2.6f);
        }
        return 0;
    }

    /** Место в цепочке плеера: у голосовых и видео всё остаётся как было. */
    public static AudioProcessor[] chain(boolean music, TeeAudioProcessor tee) {
        return music ? new AudioProcessor[]{new SladkiyEqualizer(), tee} : new AudioProcessor[]{tee};
    }
}

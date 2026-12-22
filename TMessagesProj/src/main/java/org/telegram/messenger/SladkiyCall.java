package org.telegram.messenger;

import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;

import org.telegram.messenger.voip.VoIPService;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.Arrays;

/**
 * SladkiyGram: звуки в звонке. Готовая запись подмешивается к голосу прямо в потоке с микрофона (после войсченджера),
 * поэтому собеседник слышит её как из комнаты, а себе она тихо играет в динамик звонка.
 * Все записи с Freesound, лицензия CC0. Панель — {@link org.telegram.ui.Components.voip.SladkiyCallPanel}.
 */
public class SladkiyCall {

    public static final String KEY = "callPanel";

    /** Кнопка с панелью на экране звонка. Она же просит модуль звука, в который можно подмешать. */
    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true);
    }

    public static final String[] NAMES = {"Смех", "Аплодисменты", "Дробь", "Та-дам", "Провал", "Ого!", "Сверчки", "Петух", "Гонг", "Стук в дверь", "Злодей", "Пук"};
    public static final String[] EMOJI = {"\uD83D\uDE02", "\uD83D\uDC4F", "\uD83E\uDD41", "\uD83C\uDF89", "\uD83C\uDFBA", "\uD83D\uDE31",
            "\uD83E\uDD97", "\uD83D\uDC13", "\uD83D\uDD14", "\uD83D\uDEAA", "\uD83D\uDE08", "\uD83D\uDCA8"};
    private static final int[] FILES = {R.raw.sg_call_laugh, R.raw.sg_call_applause, R.raw.sg_call_drum, R.raw.sg_call_tada, R.raw.sg_call_trombone, R.raw.sg_call_gasp,
            R.raw.sg_call_crickets, R.raw.sg_call_rooster, R.raw.sg_call_gong, R.raw.sg_call_knock, R.raw.sg_call_evil, R.raw.sg_call_fart};
    private static final int RATE = 48000; // все записи моно, 48 кГц

    private static final short[][] cache = new short[FILES.length][];

    private static class Playing {
        final int index;
        final short[] data;
        final long started = SystemClock.elapsedRealtime();
        double at;

        Playing(int index, short[] data) {
            this.index = index;
            this.data = data;
        }
    }

    private static volatile Playing playing;
    private static AudioTrack self;
    private static int wanted = -1;

    /** Включить звук, а если он уже играет — выключить. */
    public static void toggle(int index) {
        if (current() == index || wanted == index) {
            stop();
            return;
        }
        wanted = index;
        Utilities.globalQueue.postRunnable(() -> {
            if (cache[index] == null) cache[index] = decode(FILES[index]);
            short[] data = cache[index];
            AndroidUtilities.runOnUIThread(() -> {
                if (wanted != index || data == null || VoIPService.getSharedInstance() == null) return;
                stop();
                playing = new Playing(index, data);
                playSelf(data);
            });
        });
    }

    public static void stop() {
        wanted = -1;
        playing = null;
        AudioTrack t = self;
        self = null;
        if (t != null) {
            try {
                t.pause();
                t.release();
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
    }

    /** Какой звук играет, -1 — никакой. */
    public static int current() {
        Playing p = playing;
        return p == null || progress(p) >= 1 ? -1 : p.index;
    }

    public static float progress() {
        Playing p = playing;
        return p == null ? 0 : Math.min(1, progress(p));
    }

    private static float progress(Playing p) {
        return (SystemClock.elapsedRealtime() - p.started) * RATE / 1000f / p.data.length;
    }

    /** Звонок закончился: ничего не играет, голос и камера снова как в настройках. */
    public static void reset() {
        AndroidUtilities.runOnUIThread(() -> {
            stop();
            Arrays.fill(cache, null);
            SladkiyVoice.callEffect = -1;
            SladkiyCallCamera.reset();
        });
    }

    /** Из потока записи WebRTC: добавить звук к голосу. */
    static void mix(ByteBuffer buf, int bytes, int sampleRate, int channels) {
        Playing p = playing;
        if (p == null || sampleRate <= 0) return;
        ShortBuffer b = buf.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer();
        channels = Math.max(1, channels);
        int frames = Math.min(bytes / 2, b.capacity()) / channels, last = p.data.length - 1;
        double step = RATE / (double) sampleRate, at = p.at;
        for (int i = 0; i < frames && at < last; i++, at += step) {
            int n = (int) at;
            float f = (float) (at - n), sound = (p.data[n] * (1 - f) + p.data[n + 1] * f) / 32768f * 0.85f;
            for (int c = 0; c < channels; c++) {
                int k = i * channels + c;
                b.put(k, (short) (limit(b.get(k) / 32768f + sound) * 32767));
            }
        }
        p.at = at;
        if (at >= last && playing == p) playing = null;
    }

    /** До 0,7 без изменений, дальше мягко прижимает, чтобы голос со звуком не хрипел. */
    private static float limit(float x) {
        float a = Math.abs(x);
        if (a <= 0.7f) return x;
        return Math.signum(x) * (0.7f + 0.3f * (float) Math.tanh((a - 0.7f) / 0.3f));
    }

    private static void playSelf(short[] data) {
        try {
            AudioTrack t = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                    data.length * 2, AudioTrack.MODE_STATIC, 0);
            t.write(data, 0, data.length);
            t.setVolume(0.35f);
            t.play();
            self = t;
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    /** OGG из ресурсов → звук целиком в памяти, это не больше семи секунд. */
    private static short[] decode(int res) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try (AssetFileDescriptor fd = ApplicationLoader.applicationContext.getResources().openRawResourceFd(res)) {
            ex.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            MediaFormat format = ex.getTrackFormat(0);
            ex.selectTrack(0);
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();
            short[] out = new short[RATE * 8];
            int size = 0;
            boolean fed = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            for (long until = SystemClock.elapsedRealtime() + 3000; SystemClock.elapsedRealtime() < until; ) {
                int in = fed ? -1 : codec.dequeueInputBuffer(5000);
                if (in >= 0) {
                    int n = ex.readSampleData(codec.getInputBuffer(in), 0);
                    fed = n < 0;
                    codec.queueInputBuffer(in, 0, Math.max(0, n), fed ? 0 : ex.getSampleTime(), fed ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    ex.advance();
                }
                int o = codec.dequeueOutputBuffer(info, 5000);
                if (o < 0) continue;
                ByteBuffer b = codec.getOutputBuffer(o);
                b.position(info.offset);
                ShortBuffer s = b.order(ByteOrder.nativeOrder()).asShortBuffer();
                int n = Math.min(info.size / 2, out.length - size);
                s.get(out, size, n);
                size += n;
                codec.releaseOutputBuffer(o, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
            return size > 0 ? Arrays.copyOf(out, size) : null;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        } finally {
            ex.release();
            if (codec != null) codec.release();
        }
    }
}

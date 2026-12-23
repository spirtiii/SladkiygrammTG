package org.telegram.messenger;

import android.content.res.AssetFileDescriptor;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.Arrays;

/** SladkiyGram: короткая запись целиком в памяти: звуки звонка и петли темы. Файлы моно. */
final class SladkiyPcm {

    final short[] data;
    final int rate;

    private SladkiyPcm(short[] data, int rate) {
        this.data = data;
        this.rate = rate;
    }

    /** @param longest сколько секунд брать, не больше. @return null, если не прочиталось */
    static SladkiyPcm decode(AssetFileDescriptor fd, int longest) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            MediaFormat format = ex.getTrackFormat(0);
            int rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            ex.selectTrack(0);
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();
            short[] out = new short[rate * Math.min(8, longest)];
            int size = 0;
            boolean fed = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            for (long until = SystemClock.elapsedRealtime() + 5000; SystemClock.elapsedRealtime() < until; ) {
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
                int n = Math.min(info.size / 2, rate * longest - size);
                if (size + n > out.length) out = Arrays.copyOf(out, Math.min(rate * longest, Math.max(size + n, out.length * 2)));
                s.get(out, size, n);
                size += n;
                codec.releaseOutputBuffer(o, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
            return size > 0 ? new SladkiyPcm(Arrays.copyOf(out, size), rate) : null;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        } finally {
            ex.release();
            if (codec != null) codec.release();
        }
    }
}

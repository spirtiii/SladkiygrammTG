package org.telegram.messenger;

import android.app.ApplicationExitInfo;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * SladkiyGram 12.0: отчёт системы о падении нативного кода (Android 12+), формат tombstone.proto.
 * Читаем только сигнал, поток и места вызова. Память, регистры и чужой журнал из него не берём.
 */
final class SladkiyTombstone {

    private static final int MAX = 8 * 1024 * 1024;

    int tid;
    long uptime = Long.MAX_VALUE;
    String signal = "", message = "", thread = "";
    final ArrayList<String> files = new ArrayList<>(), names = new ArrayList<>();
    final ArrayList<Long> places = new ArrayList<>();

    static SladkiyTombstone of(ApplicationExitInfo info) {
        if (Build.VERSION.SDK_INT < 31) return null;
        try (InputStream in = info.getTraceInputStream()) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int r; (r = in.read(b)) > 0 && out.size() < MAX; ) out.write(b, 0, r);
            return parse(out.toByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    static SladkiyTombstone parse(byte[] data) {
        SladkiyTombstone t = new SladkiyTombstone();
        ArrayList<int[]> threads = new ArrayList<>(); // где лежит каждый поток: сам номер аварийного может идти позже
        Reader r = new Reader(data, 0, data.length);
        while (r.next()) {
            if (r.field == 6) t.tid = (int) r.value;
            else if (r.field == 10) t.readSignal(r.inside());
            else if (r.field == 14) t.message = r.string();
            else if (r.field == 16) threads.add(new int[]{r.from, r.to});
            else if (r.field == 20) t.uptime = r.value;
        }
        for (int[] range : threads) {
            Reader entry = new Reader(data, range[0], range[1]);
            int id = 0;
            Reader body = null;
            while (entry.next()) {
                if (entry.field == 1) id = (int) entry.value;
                else if (entry.field == 2) body = entry.inside();
            }
            if (id == t.tid && body != null) t.readThread(body);
        }
        return t;
    }

    private void readSignal(Reader r) {
        while (r.next()) {
            if (r.field == 2) signal = r.string();
            else if (r.field == 4) signal += " " + r.string();
        }
    }

    private void readThread(Reader r) {
        while (r.next()) {
            if (r.field == 2) thread = r.string();
            else if (r.field == 4 && files.size() < 48) {
                Reader f = r.inside();
                String file = "", name = "";
                long place = 0;
                while (f.next()) {
                    if (f.field == 1) place = f.value;
                    else if (f.field == 4) name = f.string();
                    else if (f.field == 6) file = f.string();
                }
                files.add(file.substring(file.lastIndexOf('/') + 1));
                names.add(name);
                places.add(place);
            }
        }
    }

    boolean has(String... libs) {
        for (String f : files) {
            for (String l : libs) if (f.contains(l)) return true;
        }
        return false;
    }

    /** Библиотека среди верхних мест вызова (libc с её abort не считаем). */
    boolean top(int count, String lib) {
        for (int i = 0, n = 0; i < files.size() && n < count; i++) {
            if ("libc.so".equals(files.get(i))) continue;
            if (lib.equals(files.get(i))) return true;
            n++;
        }
        return false;
    }

    String text() {
        StringBuilder sb = new StringBuilder("Сигнал: ").append(signal).append("\nПоток: ").append(thread).append('\n');
        if (!message.isEmpty()) sb.append(message, 0, Math.min(message.length(), 400)).append('\n');
        for (int i = 0; i < files.size(); i++) {
            sb.append("  #").append(i).append(' ').append(files.get(i)).append(" +").append(Long.toHexString(places.get(i)));
            if (!names.get(i).isEmpty()) sb.append(' ').append(names.get(i), 0, Math.min(names.get(i).length(), 160));
            sb.append('\n');
        }
        return sb.toString();
    }

    /** Самое нужное из protobuf: номер поля и его значение. */
    private static final class Reader {
        private final byte[] data;
        private final int end;
        private int at;
        int field, from, to;
        long value;

        Reader(byte[] data, int from, int to) {
            this.data = data;
            at = from;
            end = Math.min(to, data.length);
        }

        boolean next() {
            if (at >= end) return false;
            long key = varint();
            field = (int) (key >>> 3);
            int left = end - at;
            switch ((int) (key & 7)) {
                case 0:
                    value = varint();
                    return true;
                case 1:
                    at += 8;
                    return at <= end;
                case 5:
                    at += 4;
                    return at <= end;
                case 2:
                    long size = varint();
                    if (size < 0 || size > left) return false;
                    from = at;
                    to = at += (int) size;
                    return at <= end;
                default:
                    return false;
            }
        }

        private long varint() {
            long v = 0;
            for (int shift = 0; shift < 64 && at < end; shift += 7) {
                byte b = data[at++];
                v |= (long) (b & 0x7F) << shift;
                if (b >= 0) break;
            }
            return v;
        }

        Reader inside() {
            return new Reader(data, from, to);
        }

        String string() {
            return new String(data, from, to - from, StandardCharsets.UTF_8);
        }
    }
}

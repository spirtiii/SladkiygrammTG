package org.telegram.messenger;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * SladkiyGram 7.0, «Найди мне»: что видно на фото. Смотрит только те фото, которые уже скачаны, пока открыт экран поиска,
 * и запоминает слова вроде «Dog, Beach» в своей базе. Распознаёт ML Kit прямо на телефоне, фото никуда не уходят.
 */
public class SladkiyFindPhotos {

    public interface Progress {
        /** state: 0 — смотрю, 1 — готово, 2 — качается модель, 3 — распознавание недоступно. */
        void on(int state, int done, int total);
    }

    private static final class Db extends SQLiteOpenHelper {
        Db(Context context) {
            super(context, "sladkiy_find.db", null, 1);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE photos(user INTEGER, uid INTEGER, mid INTEGER, labels TEXT, PRIMARY KEY(user, uid, mid))");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int from, int to) {
        }
    }

    private static final class Photo {
        long uid;
        int mid;
        File file;
    }

    private static Db db;
    private static final DispatchQueue queue = new DispatchQueue("sladkiyFindPhotos");

    private static synchronized SQLiteDatabase db() {
        if (db == null) db = new Db(ApplicationLoader.applicationContext);
        return db.getWritableDatabase();
    }

    /** Чат и номер сообщения → что на фото: «Dog:0.91,Grass:0.7». */
    static HashMap<Long, HashMap<Integer, String>> labels(int account) {
        HashMap<Long, HashMap<Integer, String>> out = new HashMap<>();
        try (Cursor c = db().rawQuery("SELECT uid, mid, labels FROM photos WHERE user = " + UserConfig.getInstance(account).getClientUserId(), null)) {
            while (c.moveToNext()) {
                HashMap<Integer, String> chat = out.get(c.getLong(0));
                if (chat == null) out.put(c.getLong(0), chat = new HashMap<>());
                chat.put(c.getInt(1), c.getString(2));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return out;
    }

    /** Забыть всё, что увидели. */
    public static void clear() {
        queue.postRunnable(() -> {
            try {
                db().delete("photos", null, null);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    private final int account;
    private final Progress progress;
    private final ArrayList<Photo> todo = new ArrayList<>();
    private ImageLabeler labeler;
    private volatile boolean stopped;
    private int at, waits;

    private SladkiyFindPhotos(int account, Progress progress) {
        this.account = account;
        this.progress = progress;
    }

    public static SladkiyFindPhotos start(int account, Progress progress) {
        SladkiyFindPhotos f = new SladkiyFindPhotos(account, progress);
        MessagesStorage.getInstance(account).getStorageQueue().postRunnable(f::collect);
        return f;
    }

    public void stop() {
        stopped = true;
    }

    private void say(int state) {
        int done = at, total = todo.size();
        AndroidUtilities.runOnUIThread(() -> {
            if (!stopped) progress.on(state, done, total);
        });
    }

    private void collect() {
        ArrayList<TLRPC.Message> photos = new ArrayList<>();
        SQLiteCursor cursor = null;
        try {
            cursor = MessagesStorage.getInstance(account).getDatabase().queryFinalized("SELECT uid, mid, data FROM media_v4 WHERE type = " + MediaDataController.MEDIA_PHOTOVIDEO + " AND mid > 0 ORDER BY date DESC LIMIT 6000");
            while (cursor.next() && !stopped) {
                long uid = cursor.longValue(0);
                if (SladkiyFind.closed(account, uid)) continue;
                NativeByteBuffer data = cursor.byteBufferValue(2);
                if (data == null) continue;
                TLRPC.Message m = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                data.reuse();
                if (m == null || !(m.media instanceof TLRPC.TL_messageMediaPhoto) || m.media.photo == null || SladkiyFind.vanishing(m)) continue;
                m.id = cursor.intValue(1);
                m.dialog_id = uid;
                photos.add(m);
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) cursor.dispose();
        }
        queue.postRunnable(() -> {
            HashMap<Long, HashMap<Integer, String>> known = labels(account);
            for (TLRPC.Message m : photos) {
                if (stopped) return;
                HashMap<Integer, String> chat = known.get(m.dialog_id);
                if (chat != null && chat.containsKey(m.id)) continue;
                Photo p = new Photo();
                p.uid = m.dialog_id;
                p.mid = m.id;
                // берём уже скачанное, лучше покрупнее, но не оригинал в 20 мегапикселей
                for (int side : new int[]{800, 1280, 320}) {
                    TLRPC.PhotoSize size = FileLoader.getClosestPhotoSizeWithSize(m.media.photo.sizes, side);
                    File f = size == null ? null : FileLoader.getInstance(account).getPathToAttach(size, true);
                    if (f == null || !f.exists()) f = size == null ? null : FileLoader.getInstance(account).getPathToAttach(size, false);
                    if (f != null && f.exists() && f.length() > 0) {
                        p.file = f;
                        break;
                    }
                }
                if (p.file != null) todo.add(p);
            }
            next();
        });
    }

    private void next() {
        if (stopped || at >= todo.size()) {
            close();
            if (!stopped) say(1);
            return;
        }
        if (at % 5 == 0) say(0);
        Photo p = todo.get(at);
        Bitmap bitmap = null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(p.file.getAbsolutePath(), o);
            o.inJustDecodeBounds = false;
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 480) o.inSampleSize *= 2;
            bitmap = BitmapFactory.decodeFile(p.file.getAbsolutePath(), o);
        } catch (Throwable e) {
            FileLog.e(e);
        }
        if (bitmap == null) {
            at++;
            queue.postRunnable(this::next);
            return;
        }
        final Bitmap picture = bitmap;
        try {
            if (labeler == null) labeler = ImageLabeling.getClient(new ImageLabelerOptions.Builder().setConfidenceThreshold(.55f).build());
            labeler.process(InputImage.fromBitmap(picture, 0)).addOnSuccessListener(found -> queue.postRunnable(() -> {
                picture.recycle();
                StringBuilder s = new StringBuilder();
                for (ImageLabel l : found) s.append(s.length() == 0 ? "" : ",").append(l.getText()).append(':').append(Math.round(l.getConfidence() * 100) / 100f);
                ContentValues v = new ContentValues();
                v.put("user", UserConfig.getInstance(account).getClientUserId());
                v.put("uid", p.uid);
                v.put("mid", p.mid);
                v.put("labels", s.toString());
                try {
                    db().insertWithOnConflict("photos", null, v, SQLiteDatabase.CONFLICT_REPLACE);
                } catch (Exception e) {
                    FileLog.e(e);
                }
                at++;
                next();
            })).addOnFailureListener(e -> queue.postRunnable(() -> {
                picture.recycle();
                failed(e);
            }));
        } catch (Throwable e) {
            picture.recycle();
            failed(e);
        }
    }

    /** Модель приходит из сервисов Google при первом запуске: ждём её недолго и пробуем ещё. */
    private void failed(Throwable e) {
        FileLog.e(e);
        if (stopped) {
            close();
            return;
        }
        boolean loading = e instanceof com.google.mlkit.common.MlKitException && ((com.google.mlkit.common.MlKitException) e).getErrorCode() == com.google.mlkit.common.MlKitException.UNAVAILABLE;
        if (loading && waits++ < 12) {
            say(2);
            queue.postRunnable(this::next, 5000);
        } else {
            close();
            say(3);
        }
    }

    private void close() {
        if (labeler != null) labeler.close();
        labeler = null;
    }
}

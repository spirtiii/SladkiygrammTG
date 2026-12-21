package org.telegram.messenger;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import org.telegram.tgnet.ConnectionsManager;

/** Optional visible service keeps the native push socket available without polling. */
public class SladkiyDelivery extends Service {
    private static final String CHANNEL = "sg_connection";
    private static final String KEY = "sgForeground";
    private static long lastSync, lastTokenRetry;
    private static boolean running;

    public static boolean enabled() {
        return MessagesController.getGlobalNotificationsSettings().getBoolean(KEY, false);
    }

    public static void setEnabled(boolean enabled) {
        SharedPreferences.Editor ed = MessagesController.getGlobalNotificationsSettings().edit();
        ed.putBoolean(KEY, enabled);
        if (enabled) ed.putBoolean("pushConnection", true);
        ed.apply();
        if (enabled) {
            for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
                if (UserConfig.getInstance(i).isClientActivated()) ConnectionsManager.getInstance(i).setPushConnectionEnabled(true);
            }
            lastSync = 0;
            resume();
        } else {
            Context c = ApplicationLoader.applicationContext;
            c.stopService(new Intent(c, SladkiyDelivery.class));
        }
    }

    public static void resume() {
        Context c = ApplicationLoader.applicationContext;
        if (enabled() && !running) {
            Intent intent = new Intent(c, SladkiyDelivery.class);
            try {
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(intent);
                else c.startService(intent);
            } catch (RuntimeException e) { FileLog.e(e); }
        }
        long now = SystemClock.elapsedRealtime();
        if (lastSync != 0 && now - lastSync < 60000) return;
        lastSync = now;
        Utilities.stageQueue.postRunnable(() -> {
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (!UserConfig.getInstance(account).isClientActivated()) continue;
                ConnectionsManager.getInstance(account).resumeNetworkMaybe();
                MessagesController.getInstance(account).getDifference();
            }
        }, 900);
        if (android.text.TextUtils.isEmpty(SharedConfig.pushString) && (lastTokenRetry == 0 || now - lastTokenRetry > 900000)) {
            lastTokenRetry = now;
            AndroidUtilities.runOnUIThread(() -> {
                if (android.text.TextUtils.isEmpty(SharedConfig.pushString) && ApplicationLoader.getPushProvider().hasServices())
                    ApplicationLoader.getPushProvider().onRequestPushToken();
            }, 12000);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!enabled()) { stopSelf(); return START_NOT_STICKY; }
        Notification.Builder n;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Фоновая доставка", NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            channel.setSound(null, null);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
            n = new Notification.Builder(this, CHANNEL);
        } else n = new Notification.Builder(this).setPriority(Notification.PRIORITY_LOW);
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (open != null) n.setContentIntent(PendingIntent.getActivity(this, 15261, open, PendingIntent.FLAG_IMMUTABLE));
        try {
            startForeground(15261, n.setSmallIcon(R.drawable.notification).setOngoing(true)
                    .setContentTitle("SladkiyGram").setContentText("Фоновая доставка сообщений").build());
            running = true;
            ApplicationLoader.postInitApplication();
            return START_STICKY;
        } catch (RuntimeException e) {
            FileLog.e(e);
            stopSelf();
            return START_NOT_STICKY;
        }
    }
    @Override public void onDestroy() { running = false; super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}

package org.telegram.messenger;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.RequiresApi;

/** SladkiyGram 12.0: плитка VPN в шторке. */
@RequiresApi(24)
public class SladkiyVpnTile extends TileService {

    static void refresh() {
        if (Build.VERSION.SDK_INT < 24) return;
        try {
            Context context = ApplicationLoader.applicationContext;
            requestListeningState(context, new ComponentName(context, SladkiyVpnTile.class));
        } catch (Exception ignore) { // плитку ещё не добавили в шторку
        }
    }

    @Override
    public void onStartListening() {
        show();
    }

    @Override
    public void onClick() {
        if (SladkiyVpn.active()) SladkiyVpn.disconnect();
        else if (SladkiyVpn.has() && SladkiyVpn.permission() == null) SladkiyVpn.connect(false);
        else open();
        show();
    }

    /** Ключа или разрешения ещё нет: дальше в приложении. */
    private void open() {
        Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (i == null) return;
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE));
        else startActivityAndCollapse(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void show() {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(SladkiyVpn.active() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("VPN SladkiyGram");
        if (Build.VERSION.SDK_INT >= 29) tile.setSubtitle(SladkiyVpn.has() ? SladkiyVpn.active() ? SladkiyVpn.serverName() : "Выключен" : "Нужен ключ");
        tile.updateTile();
    }
}

package org.telegram.messenger;

import android.content.ComponentName;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.RequiresApi;

/** SladkiyGram 7.0: плитка в шторке включает последний режим («За рулём») и выключает его. */
@RequiresApi(24)
public class SladkiyModeTile extends TileService {

    static void refresh() {
        if (Build.VERSION.SDK_INT < 24) return;
        try {
            requestListeningState(ApplicationLoader.applicationContext, new ComponentName(ApplicationLoader.applicationContext, SladkiyModeTile.class));
        } catch (Exception e) {
            FileLog.e(e); // плитку ещё не добавили в шторку
        }
    }

    @Override
    public void onStartListening() {
        show();
    }

    @Override
    public void onClick() {
        SladkiyRules.setMode(SladkiyRules.mode() == 0 ? SladkiyRules.lastMode() : 0);
        show();
    }

    private void show() {
        Tile tile = getQsTile();
        if (tile == null) return;
        int mode = SladkiyRules.mode();
        tile.setState(mode == 0 ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
        tile.setLabel(SladkiyRules.MODES[mode == 0 ? SladkiyRules.lastMode() : mode]);
        if (Build.VERSION.SDK_INT >= 29) tile.setSubtitle(mode == 0 ? "Выключен" : "Включён");
        tile.updateTile();
    }
}

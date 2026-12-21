package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;
import org.telegram.tgnet.TLRPC;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/** Device-only pins live below synced pins. Do not change TLRPC.Dialog or the history cursor. */
public final class SladkiyPins {
    public static final int MENU = 58701;
    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sg_local_pins", Context.MODE_PRIVATE);
    }
    private static String key(int account) {
        return "pins_" + UserConfig.getInstance(account).getClientUserId();
    }

    private static String[] ids(int account) {
        String list = prefs().getString(key(account), "");
        return list.isEmpty() ? new String[0] : list.split(",");
    }

    public static void toggle(int account, List<Long> selection, boolean onlyAdd) {
        MessagesController controller = MessagesController.getInstance(account);
        ArrayList<String> pins = new ArrayList<>();
        Collections.addAll(pins, ids(account));
        ArrayList<String> change = new ArrayList<>();
        for (Long id : selection) {
            TLRPC.Dialog d = controller.dialogs_dict.get(id);
            if (d != null && !d.pinned && !(d instanceof TLRPC.TL_dialogFolder)) change.add(id.toString());
        }
        if (change.isEmpty()) {
            Toast.makeText(ApplicationLoader.applicationContext, "Чат уже закреплён в Telegram", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean add = onlyAdd || !pins.containsAll(change);
        pins.removeAll(change);
        if (add) pins.addAll(0, change);
        prefs().edit().putString(key(account), android.text.TextUtils.join(",", pins)).apply();
        controller.sortDialogs(null);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
        Toast.makeText(ApplicationLoader.applicationContext,
                add ? "Закреплено на этом устройстве" : "Закрепление снято", Toast.LENGTH_SHORT).show();
    }

    public static boolean order(int account, ArrayList<TLRPC.Dialog> list) {
        if (list == null || list.isEmpty()) return false;
        String stored = prefs().getString(key(account), "");
        if (stored.isEmpty()) return false;
        String[] ids = stored.split(",");
        HashMap<Long, Integer> ranks = new HashMap<>();
        for (int i = 0; i < ids.length; ++i) {
            try { ranks.put(Long.parseLong(ids[i]), i); } catch (NumberFormatException ignored) {}
        }
        int start = 0;
        while (start < list.size() && (list.get(start).pinned || list.get(start) instanceof TLRPC.TL_dialogFolder)) start++;
        // Stable sort preserves native chronological order for all other chats.
        Collections.sort(list.subList(start, list.size()), (a, b) ->
                Integer.compare(ranks.getOrDefault(a.id, ids.length), ranks.getOrDefault(b.id, ids.length)));
        return true;
    }
}

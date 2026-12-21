package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;

/**
 * SladkiyGram 6.3: закреп чатов без лимита.
 * Пока сервер разрешает, чат закрепляется как обычно. Сверх лимита — только на этом телефоне:
 * список хранится по пользователю, а чаты показываются сразу после серверных закрепов.
 * TLRPC.Dialog не меняем, чтобы не сбить базу, синхронизацию и подгрузку списка чатов.
 */
public final class SladkiyPins {

    private static final HashMap<Long, ArrayList<Long>> cache = new HashMap<>();

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("sg_local_pins", Context.MODE_PRIVATE);
    }

    private static ArrayList<Long> list(int account) {
        long user = UserConfig.getInstance(account).getClientUserId();
        ArrayList<Long> l = cache.get(user);
        if (l == null) {
            l = new ArrayList<>();
            for (String s : prefs().getString("pins_" + user, "").split(",")) {
                try {
                    if (!s.isEmpty()) l.add(Long.parseLong(s));
                } catch (NumberFormatException ignore) {
                }
            }
            cache.put(user, l);
        }
        return l;
    }

    private static void save(int account) {
        prefs().edit().putString("pins_" + UserConfig.getInstance(account).getClientUserId(), TextUtils.join(",", list(account))).apply();
    }

    /** Чат закреплён только на телефоне. */
    public static synchronized boolean isLocal(int account, TLRPC.Dialog dialog) {
        return dialog != null && !dialog.pinned && dialog.folder_id == 0 && !(dialog instanceof TLRPC.TL_dialogFolder)
                && list(account).contains(dialog.id);
    }

    /** Из MessagesController.pinDialog. true — закреп обработан на телефоне, сервер не нужен. */
    public static boolean onPin(MessagesController mc, TLRPC.Dialog dialog, boolean pin) {
        if (dialog == null || dialog.pinned || dialog instanceof TLRPC.TL_dialogFolder) return false;
        int account = mc.currentAccount;
        if (!pin) {
            if (!isLocal(account, dialog)) return false;
            synchronized (SladkiyPins.class) {
                list(account).remove(dialog.id);
                save(account);
            }
        } else {
            if (dialog.folder_id != 0 || DialogObject.isEncryptedDialog(dialog.id)) return false;
            if (isLocal(account, dialog)) return true;
            int server = 0;
            for (TLRPC.Dialog d : mc.getDialogs(0)) {
                if (d.pinned && !(d instanceof TLRPC.TL_dialogFolder) && !DialogObject.isEncryptedDialog(d.id)) server++;
            }
            int limit = mc.getUserConfig().isPremium() ? mc.config.maxPinnedDialogsCountPremium.get() : mc.config.maxPinnedDialogsCountDefault.get();
            if (server < limit) return false;
            synchronized (SladkiyPins.class) {
                list(account).remove(dialog.id);
                list(account).add(0, dialog.id);
                save(account);
            }
        }
        mc.sortDialogs(null);
        mc.getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
        return true;
    }

    /** Перетаскивание: поменять местами два закрепа телефона. */
    public static synchronized void swap(int account, long a, long b) {
        ArrayList<Long> l = list(account);
        int i = l.indexOf(a), j = l.indexOf(b);
        if (i < 0 || j < 0) return;
        Collections.swap(l, i, j);
        save(account);
    }

    /** Поднять закрепы телефона под серверные. Порядок остальных чатов не меняется. true — порядок отличается от серверного. */
    public static synchronized boolean order(int account, ArrayList<TLRPC.Dialog> dialogs) {
        if (dialogs == null || dialogs.isEmpty()) return false;
        ArrayList<Long> l = list(account);
        if (l.isEmpty()) return false;
        int start = 0;
        MessagesController mc = MessagesController.getInstance(account);
        while (start < dialogs.size() && (dialogs.get(start).pinned || dialogs.get(start) instanceof TLRPC.TL_dialogFolder
                || mc.isPromoDialog(dialogs.get(start).id, false))) start++;
        TLRPC.Dialog[] up = new TLRPC.Dialog[l.size()];
        ArrayList<TLRPC.Dialog> rest = new ArrayList<>(dialogs.size() - start);
        boolean any = false;
        for (int i = start; i < dialogs.size(); i++) {
            TLRPC.Dialog d = dialogs.get(i);
            int rank = l.indexOf(d.id);
            if (rank >= 0 && !(d instanceof TLRPC.TL_dialogFolder)) {
                up[rank] = d;
                any = true;
            } else {
                rest.add(d);
            }
        }
        if (!any) return false;
        int at = start;
        for (TLRPC.Dialog d : up) if (d != null) dialogs.set(at++, d);
        for (TLRPC.Dialog d : rest) dialogs.set(at++, d);
        return true;
    }
}

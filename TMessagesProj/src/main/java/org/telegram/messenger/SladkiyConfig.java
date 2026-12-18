package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * SladkiyGram: настройки мода и перехват запросов.
 * Режим призрака, сохранение удалённых сообщений, отключение рекламы.
 */
public class SladkiyConfig {

    private static final String PREFS = "sladkiygram";
    private static final int MAX_DELETED = 20000;

    public static boolean ghostOnline;   // не показывать «в сети»
    public static boolean ghostTyping;   // не отправлять «печатает…»
    public static boolean ghostRead;     // не ставить «прочитано»
    public static boolean ghostStories;  // смотреть истории незаметно
    public static boolean keepDeleted;   // сохранять удалённые сообщения
    public static boolean noAds;         // без рекламы
    public static boolean candyRain;     // конфетный дождь на 🍬
    public static boolean snow;          // снегопад в чатах и шапке
    public static final String CREATOR = "tapokCLD";
    public static final String YEAR = "2026";

    private static final HashSet<String> deleted = new HashSet<>();
    private static boolean loaded;

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        SharedPreferences p = prefs();
        ghostOnline = p.getBoolean("ghostOnline", false);
        ghostTyping = p.getBoolean("ghostTyping", false);
        ghostRead = p.getBoolean("ghostRead", false);
        ghostStories = p.getBoolean("ghostStories", false);
        keepDeleted = p.getBoolean("keepDeleted", true);
        noAds = p.getBoolean("noAds", true);
        candyRain = p.getBoolean("candyRain", true);
        snow = p.getBoolean("snow", true);
        Set<String> set = p.getStringSet("deleted", null);
        if (set != null) deleted.addAll(set);
    }

    public static void save() {
        prefs().edit()
                .putBoolean("ghostOnline", ghostOnline)
                .putBoolean("ghostTyping", ghostTyping)
                .putBoolean("ghostRead", ghostRead)
                .putBoolean("ghostStories", ghostStories)
                .putBoolean("keepDeleted", keepDeleted)
                .putBoolean("noAds", noAds)
                .putBoolean("candyRain", candyRain)
                .putBoolean("snow", snow)
                .apply();
    }

    public static boolean isGhostFull() {
        load();
        return ghostOnline && ghostTyping && ghostRead && ghostStories;
    }

    public static void setGhostFull(boolean on) {
        load();
        ghostOnline = ghostTyping = ghostRead = ghostStories = on;
        save();
    }

    // ===================== перехват запросов =====================

    /**
     * Вызывается перед отправкой любого запроса на сервер.
     * @return true — запрос не отправлять.
     */
    public static boolean interceptRequest(TLObject object) {
        if (object == null) return false;
        load();
        if (ghostOnline && object instanceof TL_account.updateStatus) {
            ((TL_account.updateStatus) object).offline = true;
            return false;
        }
        if (ghostTyping && (object instanceof TLRPC.TL_messages_setTyping
                || object instanceof TLRPC.TL_messages_setEncryptedTyping)) {
            return true;
        }
        if (ghostRead && (object instanceof TLRPC.TL_messages_readHistory
                || object instanceof TLRPC.TL_channels_readHistory
                || object instanceof TLRPC.TL_messages_readMessageContents
                || object instanceof TLRPC.TL_channels_readMessageContents
                || object instanceof TLRPC.TL_messages_readDiscussion
                || object instanceof TLRPC.TL_messages_readEncryptedHistory)) {
            return true;
        }
        if (ghostStories && (object instanceof TL_stories.TL_stories_readStories
                || object instanceof TL_stories.TL_stories_incrementStoryViews)) {
            return true;
        }
        if (ghostRead && object instanceof TLRPC.TL_messages_getMessagesViews) {
            ((TLRPC.TL_messages_getMessagesViews) object).increment = false;
        }
        return false;
    }

    // ===================== удалённые сообщения =====================

    private static String key(int account, long dialogId, int id) {
        return account + "_" + dialogId + "_" + id;
    }

    /**
     * Пришло обновление «сообщения удалены».
     * @return true — не удалять их у себя, а пометить.
     */
    public static boolean onDeleted(int account, long dialogId, ArrayList<Integer> ids) {
        load();
        if (!keepDeleted || ids == null || ids.isEmpty()) return false;
        synchronized (deleted) {
            for (Integer id : ids) {
                if (id != null) deleted.add(key(account, dialogId, id));
            }
            if (deleted.size() > MAX_DELETED) deleted.clear();
            prefs().edit().putStringSet("deleted", new HashSet<>(deleted)).apply();
        }
        AndroidUtilities.runOnUIThread(() ->
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, 0));
        return true;
    }

    public static boolean isDeleted(int account, MessageObject msg) {
        if (msg == null || msg.messageOwner == null || msg.getId() <= 0) return false;
        load();
        if (deleted.isEmpty()) return false;
        long did = msg.getDialogId();
        long keyDialog = 0;
        if (did < 0) {
            TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-did);
            if (ChatObject.isChannel(chat)) keyDialog = did;
        }
        synchronized (deleted) {
            return deleted.contains(key(account, keyDialog, msg.getId()));
        }
    }

    public static void clearDeleted() {
        synchronized (deleted) {
            deleted.clear();
        }
        prefs().edit().remove("deleted").apply();
    }

    public static int deletedCount() {
        load();
        return deleted.size();
    }

    // ===================== реклама =====================

    public static boolean hideAds() {
        load();
        return noAds;
    }

    public static boolean snowEnabled() {
        if (ApplicationLoader.applicationContext == null) return false;
        load();
        return snow;
    }

    // ===================== конфетный дождь =====================

    private static long lastRain;

    /** Если в новом сообщении есть 🍬 или 🍭 — сыпем конфетти на весь экран. */
    public static void maybeCandyRain(ArrayList<MessageObject> arr) {
        load();
        if (!candyRain || arr == null) return;
        for (MessageObject m : arr) {
            if (m == null || m.messageOwner == null || m.messageOwner.message == null) continue;
            String t = m.messageOwner.message;
            if (t.contains("\uD83C\uDF6C") || t.contains("\uD83C\uDF6D")) {
                long now = System.currentTimeMillis();
                if (now - lastRain < 4000) return;
                lastRain = now;
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        if (org.telegram.ui.LaunchActivity.instance != null && org.telegram.ui.LaunchActivity.instance.getFireworksOverlay() != null) {
                            org.telegram.ui.LaunchActivity.instance.getFireworksOverlay().start();
                        }
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                });
                return;
            }
        }
    }

    // ===================== фиолетовая тема =====================

    /** Акцент по умолчанию для встроенных тем: фиолетовый. */
    public static int defaultAccent(Theme.ThemeInfo info, int original) {
        if (info == null || info.assetName == null) return original;
        switch (info.assetName) {
            case "bluebubbles.attheme":
                return 5;   // 0xFF8366CC
            case "darkblue.attheme":
                return 11;  // 0xFF927BD4
            case "night.attheme":
                return 5;   // 0xFF936CDA
        }
        return original;
    }
}

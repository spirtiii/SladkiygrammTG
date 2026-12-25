package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.CharacterStyle;
import android.text.style.URLSpan;

import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * SladkiyGram: «Антимошенник». Предупреждает о поддельных ссылках, программах от незнакомых, двойниках контактов
 * и не даёт случайно отправить код входа. Только предупреждает: решает человек. Всё считается на телефоне, сами проверки — {@link SladkiyGuardText}.
 */
public final class SladkiyGuard {

    public static final String KEY = "guard"; // флаг SladkiyFeatures
    private static final long TELEGRAM = 777000;

    private SladkiyGuard() {
    }

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true);
    }

    // ===================== ссылки =====================

    private static String pressed, shown, around; // ссылка, на которую только что нажали, её надпись и текст сообщения
    private static long pressedAt;
    private static String allowed;

    /** Нажали на ссылку в сообщении: запоминаем, что на ней было написано. */
    public static void onLinkPressed(CharacterStyle span, MessageObject message) {
        pressed = null;
        if (!(span instanceof URLSpan) || message == null) return;
        CharSequence text = TextUtils.isEmpty(message.caption) ? message.messageText : message.caption;
        pressed = ((URLSpan) span).getURL();
        pressedAt = System.currentTimeMillis();
        around = text == null || message.isOutOwner() ? null : text.toString();
        shown = null;
        if (text instanceof Spanned) {
            int from = ((Spanned) text).getSpanStart(span), to = ((Spanned) text).getSpanEnd(span);
            if (from >= 0 && to > from) shown = text.subSequence(from, to).toString();
        }
    }

    /** Ссылка подозрительная: показываем окно вместо сайта. {@code open} откроет её, если человек настоит. */
    public static boolean stopUrl(Context context, Uri uri, Runnable open) {
        if (uri == null || !enabled()) return false;
        String url = uri.toString();
        if (url.equals(allowed)) {
            allowed = null;
            return false;
        }
        Activity activity = AndroidUtilities.findActivity(context);
        if (activity == null || activity.isFinishing() || Browser.isInternalUri(uri, null)) return false;
        boolean fresh = pressed != null && System.currentTimeMillis() - pressedAt < 60_000 && same(pressed, url);
        String why;
        try {
            why = SladkiyGuardText.url(url, fresh ? shown : null, fresh ? around : null);
        } catch (Throwable e) {
            FileLog.e(e);
            return false;
        }
        if (why == null) return false;
        warn(activity, null, "Осторожно, ссылка", why, "Не открывать", "Всё равно открыть", () -> {
            allowed = url;
            open.run();
            allowed = null;
        });
        return true;
    }

    private static boolean same(String a, String b) {
        String x = SladkiyGuardText.host(a), y = SladkiyGuardText.host(b);
        return x != null && x.equals(y);
    }

    // ===================== файлы =====================

    private static MessageObject opened;

    public static boolean stopFile(MessageObject message, Activity activity, Theme.ResourcesProvider colors, Runnable open) {
        if (message == null || activity == null || message == opened || !enabled()) return false;
        String why = SladkiyGuardText.file(message.getFileName(), isStranger(message));
        if (why == null) return false;
        warn(activity, colors, "Осторожно, файл", why, "Не открывать", "Всё равно открыть", () -> {
            opened = message;
            open.run();
            opened = null;
        });
        return true;
    }

    /** Прислал человек, которого нет в контактах. Каналы, боты и ты сам не считаются. */
    private static boolean isStranger(MessageObject message) {
        if (message.isOutOwner()) return false;
        long from = message.getFromChatId();
        if (from <= 0 || from == UserConfig.getInstance(message.currentAccount).getClientUserId()) return false;
        TLRPC.User user = MessagesController.getInstance(message.currentAccount).getUser(from);
        return user != null && !user.bot && !user.contact && !user.mutual_contact && !user.verified;
    }

    // ===================== двойники =====================

    private static final HashMap<String, String> checked = new HashMap<>();

    /** Почему этот человек может оказаться не тем, за кого себя выдаёт. */
    public static String impostor(int account, TLRPC.User user) {
        if (user == null || user.self || user.contact || user.mutual_contact || user.verified || user.support || user.deleted || user.id == TELEGRAM || user.id == 333000 || UserObject.isReplyUser(user)) return null;
        String name = ContactsController.formatName(user.first_name, user.last_name), username = UserObject.getPublicUsername(user);
        ArrayList<TLRPC.TL_contact> contacts = ContactsController.getInstance(account).contacts;
        String key = account + "_" + user.id + "_" + name + "_" + username + "_" + contacts.size() + "_" + SladkiyDouble.second() + "_" + SladkiyExtras.unlocked;
        if (checked.containsKey(key)) return checked.get(key);
        String why = null;
        if (SladkiyGuardText.pretendsTelegram(name, username)) {
            why = "Это не Telegram. У настоящей поддержки синяя галочка, и она никогда не просит код, пароль или деньги.";
        } else if (!user.bot) {
            for (int i = 0; i < contacts.size() && why == null; i++) {
                long id = contacts.get(i).user_id;
                if (id == user.id || SladkiyExtras.isHidden(account, id) || SladkiyFeatures.isChatLocked(account, id)) continue; // спрятанных не выдаём даже намёком
                TLRPC.User friend = MessagesController.getInstance(account).getUser(id);
                if (friend == null || friend.self || friend.deleted) continue;
                String friendName = ContactsController.formatName(friend.first_name, friend.last_name);
                if (SladkiyGuardText.sameName(name, friendName) || SladkiyGuardText.sameUsername(username, UserObject.getPublicUsername(friend))) {
                    why = "Похоже на твой контакт «" + friendName + "», но это другой аккаунт. Прежде чем отвечать или переводить деньги, позвони и спроси.";
                }
            }
        }
        checked.put(key, why);
        return why;
    }

    /** Чат открыли: про двойника один раз говорим окном, потом короткой плашкой. */
    public static void onChat(ChatActivity chat) {
        if (!enabled() || chat.getChatMode() != ChatActivity.MODE_DEFAULT || chat.isInPreviewMode() || chat.getParentActivity() == null) return;
        TLRPC.User user = chat.getCurrentUser();
        String why = impostor(chat.getCurrentAccount(), user);
        if (why == null) return;
        warnTwin(chat, "guard_seen_" + user.id, why, 12);
    }

    /** Пока экран открывается, окно показать нельзя: ждём конца перехода, иначе предупреждение потерялось бы. */
    private static void warnTwin(ChatActivity chat, String key, String why, int tries) {
        AndroidUtilities.runOnUIThread(() -> {
            if (chat.getParentActivity() == null || chat.getParentLayout() == null || chat.getParentLayout().getLastFragment() != chat) return;
            if (SladkiyFeatures.bool(key, false)) {
                BulletinFactory.of(chat).createSimpleBulletin(R.raw.error, "Возможно, это не тот человек", why).show();
            } else if (chat.showDialog(new AlertDialog.Builder(chat.getParentActivity(), chat.getResourceProvider()).setTitle("Возможно, это не тот человек").setMessage(why).setPositiveButton("Понятно", null).create()) != null) {
                SladkiyFeatures.put(key, true);
            } else if (tries > 0) {
                warnTwin(chat, key, why, tries - 1);
            }
        }, 450);
    }

    // ===================== код входа =====================

    /** В тексте лежит свежий код для входа в Telegram. */
    static String codeReason(int account, long dialogId, CharSequence text) {
        if (!enabled() || TextUtils.isEmpty(text) || dialogId == TELEGRAM || dialogId == UserConfig.getInstance(account).getClientUserId()) return null;
        ArrayList<MessageObject> last = MessagesController.getInstance(account).dialogMessage.get(TELEGRAM);
        if (last == null) return null;
        int now = ConnectionsManager.getInstance(account).getCurrentTime();
        for (MessageObject m : last) {
            if (m == null || m.messageOwner == null || now - m.messageOwner.date > 24 * 3600) continue;
            if (SladkiyGuardText.hasCode(text.toString(), SladkiyGuardText.loginCode(m.messageOwner.message))) {
                return "Это код для входа в твой Telegram. Кто его получит, тот заберёт аккаунт. Настоящая поддержка и друзья его не спрашивают.";
            }
        }
        return null;
    }

    static boolean stopCode(BaseFragment fragment, long dialogId, CharSequence text, Runnable send) {
        String why = codeReason(fragment.getCurrentAccount(), dialogId, text);
        if (why == null) return false;
        warn(fragment.getParentActivity(), fragment.getResourceProvider(), "Не отправляй этот код", why, "Не отправлять", "Всё равно отправить", send);
        return true;
    }

    /** Безопасный ответ — главный, рискованный — красный и второй. */
    private static void warn(Activity activity, Theme.ResourcesProvider colors, String title, String text, String safe, String risk, Runnable run) {
        AlertDialog dialog = new AlertDialog.Builder(activity, colors)
                .setTitle(title)
                .setMessage(text)
                .setPositiveButton(safe, null)
                .setNegativeButton(risk, (d, w) -> run.run())
                .create();
        dialog.show();
        android.widget.TextView button = (android.widget.TextView) dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE);
        if (button != null) button.setTextColor(Theme.getColor(Theme.key_text_RedBold, colors));
    }
}

package org.telegram.ui;

import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyExtras;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** SladkiyGram: скрытые чаты под PIN-кодом. */
public class SladkiyHiddenActivity extends UniversalFragment {

    private static final int ID_UNLOCK = 1;
    private static final int ID_LOCK = 2;
    private static final int ID_CHANGE_PIN = 3;
    private static final int ID_CHAT = 1000;

    private final ArrayList<Long> chats = new ArrayList<>();

    @Override
    protected CharSequence getTitle() {
        return "Скрытые чаты";
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
    }

    private void reloadList() {
        chats.clear();
        for (String s : SladkiyExtras.hiddenSet(currentAccount)) {
            try {
                chats.add(Long.parseLong(s));
            } catch (Exception ignore) {
            }
        }
    }

    private String nameOf(long did) {
        if (did > 0) {
            TLRPC.User u = getMessagesController().getUser(did);
            return u == null ? "Пользователь " + did : UserObject.getUserName(u);
        }
        TLRPC.Chat c = getMessagesController().getChat(-did);
        return c == null ? "Чат " + did : c.title;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        reloadList();
        if (!SladkiyExtras.unlocked) {
            items.add(UItem.asShadow("Скрытые чаты не видны в списке. Чтобы скрыть чат, напиши в нём команду .hide — сообщение не отправится."));
            items.add(UItem.asButton(ID_UNLOCK, R.drawable.msg_secret, SladkiyExtras.hasPin() ? "Открыть тайник (PIN)" : "Придумать PIN-код"));
            items.add(UItem.asShadow("Сейчас скрыто чатов: " + chats.size()));
            return;
        }
        items.add(UItem.asHeader("Скрытые чаты 🙈"));
        for (int i = 0; i < chats.size(); i++) {
            items.add(UItem.asButton(ID_CHAT + i, nameOf(chats.get(i)), "открыть"));
        }
        if (chats.isEmpty()) {
            items.add(UItem.asShadow("Пока нет скрытых чатов. Напиши .hide в любом чате."));
        } else {
            items.add(UItem.asShadow("Нажми, чтобы открыть. Удерживай, чтобы вернуть чат в общий список. Пока тайник открыт, скрытые чаты видны и в общем списке."));
        }
        items.add(UItem.asButton(ID_LOCK, R.drawable.msg_secret, "Закрыть тайник"));
        items.add(UItem.asButton(ID_CHANGE_PIN, R.drawable.msg_permissions, "Сменить PIN"));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_CHAT && item.id - ID_CHAT < chats.size()) {
            long did = chats.get(item.id - ID_CHAT);
            Bundle args = new Bundle();
            if (did > 0) {
                args.putLong("user_id", did);
            } else {
                args.putLong("chat_id", -did);
            }
            presentFragment(new ChatActivity(args));
            return;
        }
        switch (item.id) {
            case ID_UNLOCK:
                askPin(!SladkiyExtras.hasPin());
                break;
            case ID_LOCK:
                SladkiyExtras.unlocked = false;
                getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogsNeedReload);
                listView.adapter.update(true);
                break;
            case ID_CHANGE_PIN:
                askPin(true);
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_CHAT && item.id - ID_CHAT < chats.size()) {
            long did = chats.get(item.id - ID_CHAT);
            SladkiyExtras.unhide(currentAccount, did);
            listView.adapter.update(true);
            BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Чат снова в общем списке").show();
            return true;
        }
        return false;
    }

    private void askPin(boolean create) {
        Context ctx = getParentActivity();
        if (ctx == null) return;
        EditText input = new EditText(ctx);
        input.setHint(create ? "Новый PIN (4+ цифры)" : "PIN-код");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        input.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        input.setHintTextColor(Theme.getColor(Theme.key_dialogTextBlack) & 0x60FFFFFF);
        FrameLayout box = new FrameLayout(ctx);
        box.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 8, 24, 0));
        showDialog(new AlertDialog.Builder(ctx)
                .setTitle(create ? "Придумай PIN" : "Тайник 🔒")
                .setView(box)
                .setPositiveButton("ОК", (d, w) -> {
                    String pin = input.getText().toString().trim();
                    if (create) {
                        if (pin.length() < 4) {
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Нужно минимум 4 цифры").show();
                            return;
                        }
                        SladkiyExtras.setPin(pin);
                        SladkiyExtras.unlocked = true;
                    } else if (SladkiyExtras.checkPin(pin)) {
                        SladkiyExtras.unlocked = true;
                    } else {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Неверный PIN").show();
                        return;
                    }
                    getNotificationCenter().postNotificationName(org.telegram.messenger.NotificationCenter.dialogsNeedReload);
                    listView.adapter.update(true);
                })
                .setNegativeButton("Отмена", null)
                .create());
        AndroidUtilities.runOnUIThread(() -> {
            input.requestFocus();
            AndroidUtilities.showKeyboard(input);
        }, 200);
    }
}

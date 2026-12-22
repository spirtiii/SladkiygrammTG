package org.telegram.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import org.json.JSONObject;
import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiyLook;
import org.telegram.messenger.SladkiyThemes;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.SladkiyInput;
import org.telegram.ui.Components.SladkiyLookBoard;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.io.File;
import java.util.ArrayList;

/** SladkiyGram 7.0: «Собери свой Telegram». */
public class SladkiyLookActivity extends UniversalFragment {

    private static final int ID_SAVE = 1, ID_SEND = 2, ID_RESET = 10, ID_SAVED = 100;
    private static final String BEFORE = "Мой прежний вид";

    private final SladkiyLookBoard[] boards = new SladkiyLookBoard[SladkiyLook.SECTIONS.length];

    @Override
    protected CharSequence getTitle() {
        return "Собери свой Telegram";
    }

    @Override
    public View createView(Context context) {
        for (int i = 0; i < boards.length; i++) {
            SladkiyLook.Section s = SladkiyLook.SECTIONS[i];
            boards[i] = new SladkiyLookBoard(context, s, SladkiyLook.on(s), getResourceProvider(), keys -> {
                SladkiyLook.set(s, keys);
                refresh();
            }, why -> BulletinFactory.of(this).createSimpleBulletin(R.raw.error, why).show());
        }
        return super.createView(context);
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (listView != null) listView.adapter.update(true);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        for (int i = 0; i < boards.length; i++) {
            SladkiyLook.Section s = SladkiyLook.SECTIONS[i];
            items.add(UItem.asHeader(s.title));
            items.add(UItem.asCustom(-1 - i, boards[i]));
            if (SladkiyLook.changed(s)) items.add(UItem.asButton(ID_RESET + i, R.drawable.msg_reset, "Вернуть как было"));
            items.add(UItem.asShadow(i == 0 ? "Нажми, чтобы убрать или добавить. Подержи, чтобы перетащить. " + s.hint : s.hint));
        }
        items.add(UItem.asHeader("Готовые виды"));
        items.add(UItem.asButton(ID_SAVE, R.drawable.msg_add, "Сохранить этот вид").accent());
        items.add(UItem.asButton(ID_SEND, R.drawable.msg_forward, "Отправить другу"));
        ArrayList<JSONObject> saved = SladkiyLook.saved();
        for (int i = 0; i < saved.size(); i++) items.add(UItem.asButton(ID_SAVED + i, R.drawable.msg_customize, saved.get(i).optString("name")));
        items.add(UItem.asShadow("Вид — это кнопки с этого экрана, тема, аватарки, шрифт, пузыри и анимации. Чатов и личных данных в файле нет. "
                + "Друг нажмёт на файл в чате, и у него станет так же, если у него стоит SladkiyGram 7.0."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (getParentActivity() == null) return;
        if (item.id == ID_SAVE) {
            SladkiyInput.ask(this, "Название вида", "", "Мой вид", 40, false, name -> {
                SladkiyLook.save(SladkiyLook.current(name.isEmpty() ? "Мой вид" : name));
                refresh();
            });
        } else if (item.id == ID_SEND) {
            send(SladkiyLook.current("Мой вид"));
        } else if (item.id >= ID_RESET && item.id < ID_RESET + boards.length) {
            SladkiyLook.Section s = SladkiyLook.SECTIONS[item.id - ID_RESET];
            SladkiyLook.reset(s);
            boards[item.id - ID_RESET].set(SladkiyLook.on(s));
            refresh();
        } else if (item.id >= ID_SAVED) {
            ArrayList<JSONObject> saved = SladkiyLook.saved();
            int index = item.id - ID_SAVED;
            if (index < saved.size()) menu(saved, index);
        }
    }

    private void menu(ArrayList<JSONObject> saved, int index) {
        JSONObject look = saved.get(index);
        showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(look.optString("name"))
                .setItems(new CharSequence[]{"Поставить", "Отправить другу", "Удалить"}, (d, which) -> {
                    if (which == 0) {
                        AndroidUtilities.runOnUIThread(() -> preview(this, look, this::reload), 200);
                    } else if (which == 1) {
                        send(look);
                    } else {
                        saved.remove(index);
                        SladkiyLook.setSaved(saved);
                        refresh();
                    }
                }).create());
    }

    private void reload() {
        for (int i = 0; i < boards.length; i++) boards[i].set(SladkiyLook.on(SladkiyLook.SECTIONS[i]));
        refresh();
    }

    /** Показать, что внутри вида, и поставить его. Прежний вид остаётся в сохранённых. */
    public static void preview(BaseFragment fragment, JSONObject look, Runnable done) {
        if (fragment.getParentActivity() == null) return;
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle("Вид «" + look.optString("name") + "»")
                .setMessage(SladkiyLook.describe(look) + "\n\nТвой вид сейчас сохранится как «" + BEFORE + "».")
                .setPositiveButton("Поставить", (d, w) -> {
                    boolean back = BEFORE.equals(look.optString("name"));
                    if (!back) SladkiyLook.save(SladkiyLook.current(BEFORE));
                    SladkiyLook.apply(look);
                    int theme = look.optInt("theme");
                    if (theme != 0 && theme != SladkiyThemes.currentId()) SladkiyThemes.applyById(theme, fragment.getFragmentView());
                    if (done != null) done.run();
                    SladkiyFeatures.toast("Готово");
                })
                .setNegativeButton("Отмена", null)
                .create());
    }

    private void send(JSONObject look) {
        File file = SladkiyLook.file(look);
        if (file == null) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не получилось сохранить файл").show();
            return;
        }
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_FORWARD);
        DialogsActivity picker = new DialogsActivity(args);
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topics) -> {
            for (MessagesStorage.TopicKey to : dids) {
                SendMessagesHelper.prepareSendingDocument(AccountInstance.getInstance(currentAccount), file.getAbsolutePath(), file.getAbsolutePath(), null,
                        null, "application/json", to.dialogId, null, null, null, null, null, notify, scheduleDate, null, null, false);
            }
            fragment.finishFragment();
            SladkiyFeatures.toast("Вид отправлен");
            return true;
        });
        presentFragment(picker);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

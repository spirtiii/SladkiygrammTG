package org.telegram.ui;

import android.text.InputType;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SladkiyDouble;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.SladkiyInput;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Set;

/** SladkiyGram: настройка второго кода. Виден, только когда приложение открыто основным. */
public class SladkiyDoubleActivity extends UniversalFragment {

    private static final int ID_MAIN = 1, ID_CODE = 2, ID_REMOVE = 3, ID_FINGER = 4, ID_TRY = 5, ID_CHATS = 100;

    @Override
    public boolean onFragmentCreate() {
        return !SladkiyDouble.second() && super.onFragmentCreate();
    }

    @Override
    protected CharSequence getTitle() {
        return "Двойное дно";
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null) listView.adapter.update(true);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asShadow("Два кода на вход. По основному открывается всё, по второму только чаты, которые выберешь. Остальных будто нет: ни в списке, ни в поиске, ни в уведомлениях."));
        if (SharedConfig.passcodeHash.isEmpty()) {
            items.add(UItem.asButton(ID_MAIN, R.drawable.msg_permissions, "Включить основной код").accent());
            items.add(UItem.asShadow("Сначала нужен обычный код-пароль Telegram. Когда включишь, вернись сюда за вторым."));
            return;
        }
        boolean ready = SladkiyDouble.ready();
        int picked = 0;
        items.add(UItem.asHeader("Что видно по второму коду"));
        boolean many = UserConfig.getActivatedAccountsCount() > 1;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) continue;
            int n = SladkiyDouble.chats(a).size();
            picked += n;
            items.add(UItem.asButton(ID_CHATS + a, R.drawable.msg_msgbubble3, many ? UserObject.getUserName(UserConfig.getInstance(a).getCurrentUser()) : "Выбрать чаты", n == 0 ? (many ? "спрятан" : "нет") : String.valueOf(n)));
        }
        items.add(UItem.asShadow(many ? "Аккаунт, где ничего не выбрано, по второму коду не виден совсем." : "Пустой список выглядит подозрительно, лучше оставить несколько обычных чатов."));
        items.add(UItem.asHeader("Второй код"));
        items.add(UItem.asButton(ID_CODE, R.drawable.msg_permissions, SladkiyDouble.hasCode() ? "Сменить второй код" : "Придумать второй код", ready ? "включён" : ""));
        if (ready) {
            items.add(UItem.asCheck(ID_FINGER, "Отпечаток открывает только выбранные").setChecked(SladkiyDouble.fingerSecond()));
            items.add(UItem.asButton(ID_REMOVE, R.drawable.msg_delete, "Убрать второй код").red());
        }
        items.add(UItem.asShadow(SladkiyDouble.hasCode() && !ready ? "Основной код теперь другого вида, поэтому второй нужно придумать заново."
                : "Чтобы переключиться, заблокируй приложение замком над чатами и введи другой код. Отпечаток открывает всё, если не выбрать иначе."));
        if (ready && picked > 0) {
            items.add(UItem.asButton(ID_TRY, R.drawable.msg_openin, "Посмотреть, как это выглядит").accent());
        }
        items.add(UItem.asShadow("Пока открыто по второму коду:\n• звонки и уведомления остальных чатов молчат, даже когда приложение заблокировано. Пропущенное увидишь под основным;\n• этого экрана, папок, архива и настроек защиты не видно;\n• основной код нельзя ни сменить, ни выключить.\n\n"
                + "Спрятано только в этом приложении. На других устройствах и в чёрном списке Telegram всё остаётся на месте. Второй код не попадает в резервную копию."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_CHATS) {
            pick(item.id - ID_CHATS);
            return;
        }
        switch (item.id) {
            case ID_MAIN:
                presentFragment(PasscodeActivity.determineOpenFragment());
                break;
            case ID_CODE:
                ask();
                break;
            case ID_FINGER:
                SladkiyDouble.setFingerSecond(!SladkiyDouble.fingerSecond());
                listView.adapter.update(true);
                break;
            case ID_REMOVE:
                SladkiyDouble.removeCode();
                listView.adapter.update(true);
                break;
            case ID_TRY:
                showDialog(new AlertDialog.Builder(getContext(), getResourceProvider())
                        .setTitle("Открыть как по второму коду?")
                        .setMessage("Чтобы вернуться, заблокируй приложение замком над чатами и введи основной код.")
                        .setPositiveButton("Открыть", (d, w) -> SladkiyDouble.enter(true))
                        .setNegativeButton("Отмена", null)
                        .create());
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void pick(int account) {
        Set<Long> now = SladkiyDouble.chats(account);
        UsersSelectActivity picker = new UsersSelectActivity(true, new ArrayList<>(now), 0);
        picker.sgTitle = "Видно по второму коду";
        picker.setCurrentAccount(account);
        picker.setDelegate((ids, flags) -> {
            // секретные чаты в этом списке не показываются, поэтому выбранные раньше не теряем
            for (long id : now) if (org.telegram.messenger.DialogObject.isEncryptedDialog(id) && !ids.contains(id)) ids.add(id);
            SladkiyDouble.setChats(account, ids);
        });
        presentFragment(picker);
    }

    private void ask() {
        boolean pin = SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PIN;
        SladkiyInput.ask(this, "Второй код", "", pin ? "Четыре цифры" : "Пароль", pin ? 4 : 64, pin ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, code -> {
            String wrong = pin && code.length() != 4 ? "Нужны ровно четыре цифры" : code.isEmpty() ? "Код не может быть пустым" : SharedConfig.checkPasscode(code) ? "Это основной код, придумай другой" : null;
            if (wrong != null) {
                BulletinFactory.of(this).createErrorBulletin(wrong).show();
                return;
            }
            SladkiyDouble.setCode(code);
            listView.adapter.update(true);
            BulletinFactory.of(this).createSimpleBulletin(R.raw.done, SladkiyDouble.chats(currentAccount).isEmpty() ? "Второй код готов. Теперь выбери чаты" : "Второй код готов").show();
        });
    }
}

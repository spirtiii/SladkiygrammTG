package org.telegram.ui;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyJs;
import org.telegram.messenger.SladkiyPluginGuard;
import org.telegram.messenger.SladkiyPlugins;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** SladkiyGram: список плагинов. */
public class SladkiyPluginsActivity extends UniversalFragment {

    private static final int ID_ADD = 1;
    private static final int ID_HOWTO = 2;
    private static final int ID_RELOAD = 3;
    private static final int ID_STORE = 4;
    private static final int ID_NEW = 5; // SladkiyGram 6.2: редактор кода
    private static final int ID_SAFE_OFF = 6, ID_SAFE_WITHOUT = 7, ID_SAFE_ON = 8, ID_GUARD = 9; // SladkiyGram 12.0: безопасный режим
    private static final int ID_PLUGIN = 1000;

    private final ArrayList<SladkiyJs.Plugin> plugins = new ArrayList<>();

    private static final String HOWTO =
            "Плагин — это файл .py (Python). Пример:\n\n" +
            "meta = {\n" +
            "    \"name\": \"Мой плагин\",\n" +
            "    \"description\": \"Что он делает\",\n" +
            "    \"author\": \"tapokCLD\",\n" +
            "    \"version\": \"1.0\",\n" +
            "}\n\n" +
            "# команда .hi в чате\n" +
            "def on_command(cmd, args, chat_id):\n" +
            "    if cmd == \"hi\":\n" +
            "        return f\"Привет, {args}! 🍬\"\n" +
            "    return None\n\n" +
            "# любое исходящее сообщение\n" +
            "def on_send(text, chat_id):\n" +
            "    return text.replace(\"лол\", \"😂\")\n" +
            "    # None — не менять, False — не отправлять\n\n" +
            "# входящее сообщение (автоответчик и т.п.)\n" +
            "def on_message(text, chat_id, sender_id):\n" +
            "    return None  # или текст ответа\n\n" +
            "Ещё есть: sg.toast(текст), sg.get(ключ), sg.set(ключ, значение).\n" +
            "Старые плагины на JavaScript (.js) тоже работают.\n\n" +
            "Плагины exteraGram (.plugin) поддерживаются полностью: хуки отправки, запросов и обновлений, " +
            "hook_method, меню, настройки, client_utils, android_utils, ui.\n\n" +
            "Залей файл на GitHub и добавь его по ссылке.";

    @Override
    public boolean onFragmentCreate() {
        plugins.addAll(SladkiyPlugins.list());
        return super.onFragmentCreate();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null && listView.adapter != null) {
            refresh();
        }
    }

    @Override
    protected CharSequence getTitle() {
        return "Плагины";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final boolean safe = SladkiyPluginGuard.active();
        final String suspect = SladkiyPluginGuard.suspect();
        if (safe) {
            String name = null;
            int others = 0;
            for (SladkiyJs.Plugin p : plugins) {
                if (!SladkiyPlugins.isEnabled(p.id)) continue;
                if (p.id.equals(suspect)) name = p.name; else others++;
            }
            items.add(UItem.asHeader("Безопасный режим"));
            if (name != null && others > 0) items.add(UItem.asButton(ID_SAFE_WITHOUT, R.drawable.msg_block, "Вернуть все, кроме «" + name + "»"));
            items.add(UItem.asButton(ID_SAFE_OFF, R.drawable.msg_retry, "Вернуть плагины"));
            items.add(UItem.asShadow(SladkiyPluginGuard.reason() + " Сейчас ни один плагин не работает. Ниже можно выбрать, какие вернутся."));
        }
        items.add(UItem.asHeader("Установленные"));
        for (int i = 0; i < plugins.size(); i++) {
            SladkiyJs.Plugin p = plugins.get(i);
            StringBuilder sub = new StringBuilder();
            String err = SladkiyPlugins.isEnabled(p.id) ? SladkiyPlugins.runtimeError(p) : p.error;
            if (safe && p.id.equals(suspect)) {
                sub.append("⚠ Из-за него включился безопасный режим");
            } else if (err != null) {
                sub.append("⚠ ").append(err);
            } else {
                sub.append(p.description);
                if (p.author != null && !p.author.isEmpty()) sub.append(" · ").append(p.author);
                if (p.extera) sub.append(" · .plugin");
            }
            items.add(UItem.asButtonCheck(ID_PLUGIN + i, p.name, sub.toString()).setChecked(SladkiyPlugins.isEnabled(p.id)));
        }
        if (plugins.isEmpty()) {
            items.add(UItem.asShadow("Плагинов пока нет."));
        } else {
            items.add(UItem.asShadow("Переключатель справа включает плагин. Нажми на название — откроются описание и настройки. Удерживай, чтобы править код или удалить."));
        }
        items.add(UItem.asButton(ID_STORE, R.drawable.msg_addbot, "Магазин плагинов"));
        items.add(UItem.asButton(ID_NEW, R.drawable.msg_edit, "Написать новый плагин"));
        items.add(UItem.asButton(ID_ADD, R.drawable.msg_add, "Добавить по ссылке"));
        items.add(UItem.asButton(ID_HOWTO, R.drawable.msg_info, "Как написать свой плагин"));
        items.add(UItem.asButton(ID_RELOAD, R.drawable.msg_retry, "Перезагрузить плагины"));
        items.add(UItem.asShadow("Python-плагины получают полный доступ к приложению. Ставь только те, которым доверяешь."));
        items.add(UItem.asHeader("Если плагин сломается"));
        items.add(UItem.asCheck(ID_GUARD, "Безопасный режим после вылета").setChecked(SladkiyPluginGuard.auto()));
        if (!safe) items.add(UItem.asButton(ID_SAFE_ON, R.drawable.msg_block, "Выключить все плагины сейчас"));
        items.add(UItem.asShadow("Когда приложение вылетает или зависает из-за плагина, при следующем запуске все плагины будут выключены, и чаты откроются как обычно. Вернуть их можно здесь одной кнопкой."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_PLUGIN && item.id - ID_PLUGIN < plugins.size()) {
            SladkiyJs.Plugin p = plugins.get(item.id - ID_PLUGIN);
            boolean onSwitch = LocaleController.isRTL ? x < AndroidUtilities.dp(76) : x > view.getMeasuredWidth() - AndroidUtilities.dp(76);
            if (onSwitch) {
                SladkiyPlugins.setEnabled(p.id, !SladkiyPlugins.isEnabled(p.id));
                listView.adapter.update(true);
                AndroidUtilities.runOnUIThread(() -> listView.adapter.update(true), 500);
            } else {
                presentFragment(new SladkiyPluginSettingsActivity(p.id));
            }
            return;
        }
        switch (item.id) {
            case ID_GUARD:
                org.telegram.messenger.SladkiyFeatures.put(SladkiyPluginGuard.KEY, !SladkiyPluginGuard.auto());
                listView.adapter.update(true);
                break;
            case ID_SAFE_ON:
                SladkiyPluginGuard.pause(this::refresh);
                break;
            case ID_SAFE_OFF:
                SladkiyPluginGuard.resume(null, this::refresh);
                break;
            case ID_SAFE_WITHOUT:
                SladkiyPluginGuard.resume(SladkiyPluginGuard.suspect(), this::refresh);
                break;
            case ID_ADD:
                showAddDialog();
                break;
            case ID_NEW:
                SladkiyPluginEditorActivity.createNew(this);
                break;
            case ID_STORE:
                presentFragment(new SladkiyStoreActivity());
                break;
            case ID_HOWTO:
                showDialog(new AlertDialog.Builder(getParentActivity())
                        .setTitle("Свой плагин")
                        .setMessage(HOWTO)
                        .setPositiveButton("Понятно", null)
                        .create());
                break;
            case ID_RELOAD:
                SladkiyPlugins.reload();
                refresh();
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Плагины перезагружены").show();
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_PLUGIN && item.id - ID_PLUGIN < plugins.size()) {
            SladkiyJs.Plugin p = plugins.get(item.id - ID_PLUGIN);
            showDialog(new AlertDialog.Builder(getParentActivity())
                    .setTitle(p.name)
                    .setItems(new CharSequence[]{"Редактировать код", "Удалить"}, (d, w) -> {
                        if (w == 0) {
                            presentFragment(new SladkiyPluginEditorActivity(p.id));
                            return;
                        }
                        showDialog(new AlertDialog.Builder(getParentActivity())
                                .setTitle("Удалить плагин?")
                                .setMessage(p.name)
                                .setPositiveButton("Удалить", (d2, w2) -> {
                                    SladkiyPlugins.delete(p.id);
                                    refresh();
                                })
                                .setNegativeButton("Отмена", null)
                                .create());
                    })
                    .create());
            return true;
        }
        return false;
    }

    private void refresh() {
        plugins.clear();
        plugins.addAll(SladkiyPlugins.list());
        listView.adapter.update(true);
    }

    private void showAddDialog() {
        Context ctx = getParentActivity();
        if (ctx == null) return;
        EditText input = new EditText(ctx);
        input.setHint("https://github.com/.../plugin.py или .plugin");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        input.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        input.setHintTextColor(Theme.getColor(Theme.key_dialogTextBlack) & 0x60FFFFFF);
        FrameLayout box = new FrameLayout(ctx);
        box.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 8, 24, 0));
        showDialog(new AlertDialog.Builder(ctx)
                .setTitle("Плагин по ссылке")
                .setView(box)
                .setPositiveButton("Добавить", (d, w) -> {
                    String url = input.getText().toString().trim();
                    if (!url.startsWith("http")) {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Нужна ссылка на файл .py или .plugin").show();
                        return;
                    }
                    SladkiyPlugins.install(url, err -> {
                        if (err == null) {
                            refresh();
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Плагин установлен 🍬").show();
                        } else {
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, err).show();
                        }
                    });
                })
                .setNegativeButton("Отмена", null)
                .create());
        AndroidUtilities.runOnUIThread(() -> {
            input.requestFocus();
            AndroidUtilities.showKeyboard(input);
        }, 200);
    }
}

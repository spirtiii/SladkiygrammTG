package org.telegram.ui;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyJs;
import org.telegram.messenger.SladkiyPlugins;
import org.telegram.messenger.SladkiyPython;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/**
 * SladkiyGram: страница плагина — включение, описание, ошибки и настройки плагина exteraGram
 * (create_settings: Header, Switch, Selector, Input, EditText, Text, Divider, подстраницы).
 */
public class SladkiyPluginSettingsActivity extends UniversalFragment {

    private static final int ID_ENABLED = 1;
    private static final int ID_DELETE = 2;
    private static final int ID_SHARE = 3;
    private static final int ID_EDIT = 4; // SladkiyGram 6.2: редактор кода
    private static final int ID_ITEM = 1000;

    private final String pluginId;
    private final String path;
    private final String title;
    private JSONArray settings = new JSONArray();

    public SladkiyPluginSettingsActivity(String pluginId) {
        this(pluginId, "", null);
    }

    public SladkiyPluginSettingsActivity(String pluginId, String path, String title) {
        this.pluginId = pluginId;
        this.path = path == null ? "" : path;
        this.title = title;
    }

    private SladkiyJs.Plugin plugin() {
        for (SladkiyJs.Plugin p : SladkiyPlugins.list()) {
            if (p.id.equals(pluginId)) return p;
        }
        return null;
    }

    private boolean isRoot() {
        return path.isEmpty();
    }

    @Override
    public boolean onFragmentCreate() {
        load();
        return super.onFragmentCreate();
    }

    private void load() {
        settings = new JSONArray();
        SladkiyJs.Plugin p = plugin();
        if (p == null || !p.extera || !SladkiyPlugins.isEnabled(pluginId)) return;
        String json = SladkiyPython.callString("settings", pluginId, path);
        if (json == null) return;
        try {
            settings = new JSONArray(json);
        } catch (Exception ignore) {
        }
    }

    @Override
    protected CharSequence getTitle() {
        if (title != null) return title;
        SladkiyJs.Plugin p = plugin();
        return p == null ? "Плагин" : p.name;
    }

    private static String valueText(JSONObject o) {
        Object v = o.opt("value");
        if (v == null || v == JSONObject.NULL) return "";
        return String.valueOf(v);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        SladkiyJs.Plugin p = plugin();
        if (p == null) {
            items.add(UItem.asShadow("Плагин удалён."));
            return;
        }
        if (isRoot()) {
            items.add(UItem.asCheck(ID_ENABLED, "Включён").setChecked(SladkiyPlugins.isEnabled(pluginId)));
            StringBuilder info = new StringBuilder();
            if (!TextUtils.isEmpty(p.description)) info.append(p.description);
            if (!TextUtils.isEmpty(p.author)) info.append(info.length() > 0 ? "\n\n" : "").append("Автор: ").append(p.author);
            if (!TextUtils.isEmpty(p.version)) info.append(info.length() > 0 ? "\n" : "").append("Версия: ").append(p.version);
            info.append(info.length() > 0 ? "\n" : "").append("Файл: ").append(p.id);
            String err = SladkiyPlugins.runtimeError(p);
            if (err != null) info.append("\n\n⚠ Ошибка: ").append(err);
            items.add(UItem.asShadow(info.toString()));
        }
        boolean any = false;
        for (int i = 0; i < settings.length(); i++) {
            JSONObject o = settings.optJSONObject(i);
            if (o == null) continue;
            String t = o.optString("t");
            String text = o.optString("text", "");
            int id = ID_ITEM + i;
            any = true;
            switch (t) {
                case "header":
                    items.add(UItem.asHeader(text));
                    break;
                case "divider":
                    items.add(UItem.asShadow(TextUtils.isEmpty(text) ? null : text));
                    break;
                case "switch": {
                    String sub = o.optString("subtext", "");
                    if (sub.isEmpty()) {
                        items.add(UItem.asCheck(id, text).setChecked(o.optBoolean("value")));
                    } else {
                        items.add(UItem.asButtonCheck(id, text, sub).setChecked(o.optBoolean("value")));
                    }
                    break;
                }
                case "selector": {
                    JSONArray arr = o.optJSONArray("items");
                    int v = o.optInt("value", 0);
                    String cur = arr != null && v >= 0 && v < arr.length() ? arr.optString(v) : "";
                    items.add(UItem.asButton(id, SladkiyPlugins.icon(o.optString("icon")), text, cur));
                    break;
                }
                case "input":
                    items.add(UItem.asButton(id, SladkiyPlugins.icon(o.optString("icon")), text, valueText(o)));
                    break;
                case "edit": {
                    String v = valueText(o);
                    items.add(UItem.asButton(id, R.drawable.msg_edit, v.isEmpty() ? o.optString("hint", "Текст") : v));
                    break;
                }
                case "text": {
                    String icon = o.optString("icon", "");
                    UItem it = icon.isEmpty() ? UItem.asButton(id, text) : UItem.asButton(id, SladkiyPlugins.icon(icon), text);
                    if (o.optBoolean("red")) it.red = true;
                    else if (o.optBoolean("accent")) it.accent = true;
                    items.add(it);
                    break;
                }
                case "error":
                    items.add(UItem.asShadow("⚠ " + text));
                    break;
                default:
                    break;
            }
        }
        if (isRoot()) {
            if (org.telegram.messenger.SladkiyPluginGuard.active()) { // SladkiyGram 12.0
                items.add(UItem.asShadow("Сейчас безопасный режим: плагины не работают, поэтому настроек не видно."));
            } else if (!any && p.extera && SladkiyPlugins.isEnabled(pluginId) && p.hasSettings) {
                items.add(UItem.asShadow("Настройки появятся после включения плагина."));
            }
            if (!SladkiyPlugins.isEnabled(pluginId) && p.hasSettings) {
                items.add(UItem.asShadow("Включи плагин, чтобы открыть его настройки."));
            }
            items.add(UItem.asShadow(null));
            items.add(UItem.asButton(ID_EDIT, R.drawable.msg_edit, "Редактировать код"));
            items.add(UItem.asButton(ID_SHARE, R.drawable.msg_share, "Отправить файл плагина"));
            UItem del = UItem.asButton(ID_DELETE, R.drawable.msg_delete, "Удалить плагин");
            del.red = true;
            items.add(del);
            items.add(UItem.asShadow(null));
        }
    }

    private void reloadUi() {
        load();
        if (listView != null && listView.adapter != null) listView.adapter.update(true);
    }

    private void set(int index, String value) {
        String err = SladkiyPython.callString("setting_set", pluginId, path, index, value);
        if (err != null && !err.isEmpty()) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, err).show();
        }
        reloadUi();
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_ENABLED) {
            boolean on = !SladkiyPlugins.isEnabled(pluginId);
            SladkiyPlugins.setEnabled(pluginId, on);
            // on_plugin_load идёт в фоне — обновим экран чуть позже
            listView.adapter.update(true);
            AndroidUtilities.runOnUIThread(this::reloadUi, 400);
            return;
        }
        if (item.id == ID_DELETE) {
            showDialog(new AlertDialog.Builder(getParentActivity())
                    .setTitle("Удалить плагин?")
                    .setMessage(String.valueOf(getTitle()))
                    .setPositiveButton("Удалить", (d, w) -> {
                        SladkiyPlugins.delete(pluginId);
                        finishFragment();
                    })
                    .setNegativeButton("Отмена", null)
                    .makeRed(AlertDialog.BUTTON_POSITIVE)
                    .create());
            return;
        }
        if (item.id == ID_SHARE) {
            shareFile();
            return;
        }
        if (item.id == ID_EDIT) {
            presentFragment(new SladkiyPluginEditorActivity(pluginId));
            return;
        }
        int index = item.id - ID_ITEM;
        if (index < 0 || index >= settings.length()) return;
        JSONObject o = settings.optJSONObject(index);
        if (o == null) return;
        String t = o.optString("t");
        switch (t) {
            case "switch":
                set(index, o.optBoolean("value") ? "false" : "true");
                break;
            case "selector": {
                JSONArray arr = o.optJSONArray("items");
                if (arr == null) return;
                String[] names = new String[arr.length()];
                for (int k = 0; k < names.length; k++) names[k] = arr.optString(k);
                showDialog(new AlertDialog.Builder(getParentActivity())
                        .setTitle(o.optString("text"))
                        .setItems(names, (d, which) -> set(index, String.valueOf(which)))
                        .create());
                break;
            }
            case "input":
            case "edit":
                askText(o.optString("text", o.optString("hint", "")), valueText(o), o.optString("hint", ""),
                        "edit".equals(t) && o.optBoolean("multiline"), v -> set(index, v));
                break;
            case "text":
                if (o.optBoolean("sub")) {
                    presentFragment(new SladkiyPluginSettingsActivity(pluginId,
                            path.isEmpty() ? String.valueOf(index) : path + "/" + index, o.optString("text")));
                } else if (o.optBoolean("click")) {
                    String err = SladkiyPython.callString("setting_click", pluginId, path, index, view);
                    if (err != null && !err.isEmpty()) {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.error, err).show();
                    }
                    AndroidUtilities.runOnUIThread(this::reloadUi, 300);
                }
                break;
        }
    }

    private void askText(String title, String current, String hint, boolean multiline, Utilities.Callback<String> cb) {
        Context ctx = getParentActivity();
        if (ctx == null) return;
        EditTextBoldCursor edit = new EditTextBoldCursor(ctx);
        edit.setText(current);
        edit.setHint(hint);
        if (multiline) {
            edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            edit.setMaxLines(6);
        } else {
            edit.setSingleLine(true);
        }
        edit.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setHintTextColor(Theme.getColor(Theme.key_dialogTextGray3));
        edit.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setBackground(null);
        edit.setLineColors(Theme.getColor(Theme.key_dialogInputField), Theme.getColor(Theme.key_dialogInputFieldActivated), Theme.getColor(Theme.key_text_RedBold));
        FrameLayout box = new FrameLayout(ctx);
        box.addView(edit, LayoutHelper.createFrame(-1, LayoutHelper.WRAP_CONTENT, 0, 24, 6, 24, 0));
        showDialog(new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("Готово", (d, w) -> cb.run(edit.getText().toString()))
                .setNegativeButton("Отмена", null)
                .create());
        AndroidUtilities.runOnUIThread(() -> {
            edit.requestFocus();
            AndroidUtilities.showKeyboard(edit);
        }, 200);
    }

    private void shareFile() {
        if (getParentActivity() == null) return;
        try {
            java.io.File f = new java.io.File(SladkiyPlugins.dir(), pluginId);
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_SEND);
            intent.setType("application/octet-stream");
            intent.putExtra(android.content.Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(getParentActivity(),
                    org.telegram.messenger.ApplicationLoader.getApplicationId() + ".provider", f));
            intent.setFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(android.content.Intent.createChooser(intent, pluginId), 500);
        } catch (Exception e) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не удалось поделиться файлом").show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        reloadUi();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

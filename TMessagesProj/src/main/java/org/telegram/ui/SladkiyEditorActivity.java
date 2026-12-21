package org.telegram.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyJs;
import org.telegram.messenger.SladkiyPlugins;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import static org.telegram.messenger.AndroidUtilities.dp;

public final class SladkiyEditorActivity extends BaseFragment {
    private static final String PY = "meta = {\"name\": \"Мой плагин\", \"version\": \"1.0\"}\n\n\ndef on_command(cmd, args, chat_id):\n    if cmd == \"hi\":\n        return \"Привет! 🍬\"\n";
    private static final String JS = "var meta = {name: 'Мой плагин', version: '1.0'};\n\nfunction onSend(text, chatId) {\n    return text;\n}\n";
    private final String initialName;
    private String original, initialCode;
    private EditText name, code;
    private TextView status;
    private boolean busy;

    public SladkiyEditorActivity(String id, boolean python) {
        initialName = id == null ? (python ? "my_plugin.py" : "my_plugin.js") : id;
        initialCode = id == null ? (python ? PY : JS) : null;
    }

    @Override public View createView(Context context) {
        actionBar.setTitle("Редактор плагинов");
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1 && onBackPressed(true)) finishFragment();
            }
        });
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        layout.setPadding(dp(14), dp(6), dp(14), dp(10));
        name = field(context);
        name.setSingleLine(true);
        name.setText(initialName);
        name.setEnabled(initialCode != null);
        layout.addView(name, -1, dp(48));
        code = field(context);
        code.setGravity(Gravity.TOP | Gravity.START);
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setTypeface(Typeface.MONOSPACE);
        code.setTextSize(14);
        code.setHorizontallyScrolling(true);
        code.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        code.setPadding(dp(10), dp(10), dp(10), dp(10));
        layout.addView(code, new LinearLayout.LayoutParams(-1, 0, 1));
        status = new TextView(context);
        status.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        status.setTextSize(14);
        status.setMaxLines(4);
        status.setText("Проверка синтаксиса не запускает код");
        layout.addView(status, -1, -2);
        LinearLayout bar = new LinearLayout(context);
        layout.addView(bar, -1, dp(48));
        button(bar, "Tab", .55f, v -> {
            int pos = code.getSelectionStart();
            if (!busy && pos >= 0) code.getText().insert(pos, "    ");
        });
        button(bar, "Проверить", 1, v -> check(false));
        button(bar, "Сохранить", 1, v -> {
            if (busy) return;
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Сохранить и загрузить код?")
                    .setMessage("При загрузке код выполняется. Python имеет полный доступ к приложению. Запускай только доверенный код.")
                    .setNegativeButton("Отмена", null).setPositiveButton("Сохранить и загрузить", (d, w) -> check(true)).create());
        });
        if (initialCode != null) code.setText(initialCode);
        else {
            setBusy(true);
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    String source = SladkiyPlugins.editorSource(initialName);
                    AndroidUtilities.runOnUIThread(() -> {
                        initialCode = original = source;
                        code.setText(source);
                        setBusy(false);
                    });
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() -> { busy = false; status.setText(e.getMessage()); });
                }
            });
        }
        return fragmentView = layout;
    }

    private EditText field(Context context) {
        EditText input = new EditText(context);
        input.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        input.setTextSize(16);
        return input;
    }

    private void button(LinearLayout row, String label, float weight, View.OnClickListener action) {
        TextView b = new TextView(row.getContext());
        b.setGravity(Gravity.CENTER);
        b.setText(label);
        b.setTextSize(15);
        b.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
        b.setOnClickListener(action);
        row.addView(b, new LinearLayout.LayoutParams(0, -1, weight));
    }

    private void setBusy(boolean value) {
        busy = value;
        name.setEnabled(!value && original == null);
        code.setEnabled(!value);
    }

    private void check(boolean save) {
        if (busy || initialCode == null) return;
        String id = name.getText().toString().trim(), source = code.getText().toString();
        setBusy(true);
        status.setText("Проверка…");
        Utilities.globalQueue.postRunnable(() -> {
            try {
                String error = SladkiyPlugins.validateSource(id, source);
                if (!error.isEmpty() || !save) {
                    result(error.isEmpty() ? "Синтаксис в порядке" : error);
                    return;
                }
                SladkiyJs.Plugin p = SladkiyPlugins.saveEditor(id, source, original);
                AndroidUtilities.runOnUIThread(() -> {
                    initialCode = original = source;
                    setBusy(false);
                    if (p.error != null && !p.error.isEmpty()) status.setText("Сохранено. Ошибка загрузки — " + p.error);
                    else if (getParentActivity() != null) finishFragment();
                });
            } catch (Exception e) { result(e.getMessage()); }
        });
    }

    private void result(String text) {
        AndroidUtilities.runOnUIThread(() -> { status.setText(text); setBusy(false); });
    }

    @Override public boolean canBeginSlide() { return false; }
    @Override public boolean onBackPressed(boolean invoked) {
        if (busy) return false;
        if (initialCode == null || initialCode.contentEquals(code.getText()) && initialName.contentEquals(name.getText())) return true;
        if (invoked) showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Выйти без сохранения?")
                .setNegativeButton("Продолжить", null).setPositiveButton("Выйти", (d, w) -> finishFragment()).create());
        return false;
    }
}

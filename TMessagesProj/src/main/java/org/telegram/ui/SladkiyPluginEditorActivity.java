package org.telegram.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.Spannable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyJs;
import org.telegram.messenger.SladkiyPlugins;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;

import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SladkiyGram 6.3: редактор плагинов прямо в приложении.
 * Моноширинный текст, подсветка Python/JS, панель символов над клавиатурой, автоотступ.
 * Перед сохранением код проверяется без запуска, ошибка показывается со строкой.
 */
public class SladkiyPluginEditorActivity extends BaseFragment {

    public static final String TEMPLATE =
            "meta = {\n" +
            "    \"name\": \"Мой плагин\",\n" +
            "    \"description\": \"Что он делает\",\n" +
            "    \"author\": \"\",\n" +
            "    \"version\": \"1.0\",\n" +
            "}\n\n" +
            "# команда .hi в чате\n" +
            "def on_command(cmd, args, chat_id):\n" +
            "    if cmd == \"hi\":\n" +
            "        return f\"Привет, {args}! 🍬\"\n" +
            "    return None\n\n" +
            "# каждое исходящее сообщение: верни новый текст, None — не менять, False — не отправлять\n" +
            "def on_send(text, chat_id):\n" +
            "    return None\n\n" +
            "# входящее сообщение: верни текст, чтобы ответить\n" +
            "def on_message(text, chat_id, sender_id):\n" +
            "    return None\n";

    public static final String TEMPLATE_JS =
            "var meta = {\n" +
            "    name: \"Мой плагин\",\n" +
            "    description: \"Что он делает\",\n" +
            "    author: \"\",\n" +
            "    version: \"1.0\"\n" +
            "};\n\n" +
            "// команда .hi в чате\n" +
            "function onCommand(cmd, args, chatId) {\n" +
            "    if (cmd == \"hi\") return \"Привет, \" + args + \"! 🍬\";\n" +
            "    return null;\n" +
            "}\n\n" +
            "// каждое исходящее сообщение: верни новый текст, null — не менять, false — не отправлять\n" +
            "function onSend(text, chatId) {\n" +
            "    return null;\n" +
            "}\n\n" +
            "// входящее сообщение: верни текст, чтобы ответить\n" +
            "function onMessage(text, chatId, senderId) {\n" +
            "    return null;\n" +
            "}\n";

    private static final int MENU_SAVE = 1;
    private static final int MENU_UNDO = 2;
    private static final int MENU_TEMPLATE = 3;
    private static final int MENU_HELP = 4;

    private static final String[] KEYS = {"⇥", "(", ")", ":", "\"", "'", "=", "[", "]", "{", "}", ".", ",", "_", "#", "+", "-", "*", "/", "<", ">", "!", ";", "\\n"};

    private final String fileName;
    private EditText editor;
    private String saved = "";
    /** Что лежит в файле; null — файла ещё нет. */
    private String disk;
    private boolean busy;
    private String undo;
    private boolean highlighting;
    private final Runnable highlightRunnable = this::highlight;

    public SladkiyPluginEditorActivity(String fileName) {
        this.fileName = fileName;
    }

    private boolean js() {
        return fileName.endsWith(".js");
    }

    private String template() {
        return js() ? TEMPLATE_JS : TEMPLATE;
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(fileName);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (onBackPressed(true)) finishFragment();
                } else if (id == MENU_SAVE) {
                    save(false, null);
                } else if (id == MENU_UNDO) {
                    if (undo != null) {
                        String cur = editor.getText().toString();
                        editor.setText(undo);
                        undo = cur;
                    }
                } else if (id == MENU_TEMPLATE) {
                    undo = editor.getText().toString();
                    editor.setText(template());
                } else if (id == MENU_HELP) {
                    showDialog(new AlertDialog.Builder(getParentActivity())
                            .setTitle("Редактор")
                            .setMessage("Напиши код и нажми ✓. SladkiyGram проверит его, сохранит и загрузит плагин. " +
                                    "Если есть ошибка, покажет строку.\n\n" +
                                    "Панель над клавиатурой вставляет символы, ⇥ — отступ в 4 пробела. " +
                                    "После Enter отступ строки сохраняется, после «:» и «{» добавляется.\n\n" +
                                    (js() ? "Функции: onCommand, onSend, onMessage. Ещё есть SG.toast, SG.get, SG.set."
                                    : "Функции: on_command, on_send, on_message. Ещё есть sg.toast, sg.get, sg.set. " +
                                    "Плагины exteraGram (.plugin) тоже можно править здесь.") +
                                    "\n\nPython-плагины имеют полный доступ к приложению: запускай только код, которому доверяешь.")
                            .setPositiveButton("Понятно", null)
                            .create());
                }
            }
        });
        ActionBarMenu menu = actionBar.createMenu();
        menu.addItem(MENU_SAVE, R.drawable.ic_ab_done);
        ActionBarMenuItem other = menu.addItem(0, R.drawable.ic_ab_other);
        other.addSubItem(MENU_UNDO, R.drawable.msg_retry, "Вернуть, что было до шаблона");
        other.addSubItem(MENU_TEMPLATE, R.drawable.msg_edit, "Вставить шаблон");
        other.addSubItem(MENU_HELP, R.drawable.msg_info, "Подсказка");

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

        editor = new EditText(context);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        editor.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        editor.setBackground(null);
        editor.setGravity(Gravity.TOP | Gravity.LEFT);
        editor.setHorizontallyScrolling(true);
        editor.setVerticalScrollBarEnabled(true);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editor.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(8), AndroidUtilities.dp(10), AndroidUtilities.dp(8));
        editor.setHint("Код плагина");
        editor.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        root.addView(editor, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        HorizontalScrollView keysScroll = new HorizontalScrollView(context);
        keysScroll.setHorizontalScrollBarEnabled(false);
        keysScroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        LinearLayout keys = new LinearLayout(context);
        keys.setOrientation(LinearLayout.HORIZONTAL);
        for (String k : KEYS) {
            TextView b = new TextView(context);
            b.setText(k);
            b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            b.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            b.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            b.setGravity(Gravity.CENTER);
            b.setMinWidth(AndroidUtilities.dp(40));
            b.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 2));
            b.setOnClickListener(v -> insert(k));
            keys.addView(b, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 44));
        }
        keysScroll.addView(keys);
        root.addView(keysScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));

        try {
            disk = new File(SladkiyPlugins.dir(), fileName).exists() ? SladkiyPlugins.editorSource(fileName) : null;
            saved = disk == null ? template() : disk;
        } catch (Exception e) {
            // файл не прочитался: не даём случайно сохранить поверх него пустоту
            busy = true;
            editor.setEnabled(false);
            saved = "";
            editor.setHint(e.getMessage());
        }
        editor.setText(saved);
        editor.addTextChangedListener(new TextWatcher() {
            private int autoIndentAt = -1;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                autoIndentAt = count == 1 && before == 0 && start < s.length() && s.charAt(start) == '\n' ? start : -1;
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (highlighting) return;
                if (autoIndentAt >= 0) {
                    int at = autoIndentAt;
                    autoIndentAt = -1;
                    String indent = indentBefore(s, at);
                    if (!indent.isEmpty()) s.insert(at + 1, indent);
                }
                AndroidUtilities.cancelRunOnUIThread(highlightRunnable);
                AndroidUtilities.runOnUIThread(highlightRunnable, 400);
            }
        });
        highlight();

        fragmentView = root;
        return fragmentView;
    }

    /** Отступ предыдущей строки, плюс 4 пробела после «:» или «{». */
    private static String indentBefore(CharSequence s, int newlineAt) {
        int lineStart = newlineAt - 1;
        while (lineStart >= 0 && s.charAt(lineStart) != '\n') lineStart--;
        lineStart++;
        StringBuilder sb = new StringBuilder();
        for (int i = lineStart; i < newlineAt && (s.charAt(i) == ' ' || s.charAt(i) == '\t'); i++) sb.append(s.charAt(i));
        int last = newlineAt - 1;
        while (last >= lineStart && s.charAt(last) == ' ') last--;
        if (last >= lineStart && (s.charAt(last) == ':' || s.charAt(last) == '{')) sb.append("    ");
        return sb.toString();
    }

    private void insert(String k) {
        if (editor == null) return;
        String text;
        switch (k) {
            case "⇥": text = "    "; break;
            case "\\n": text = "\\n"; break;
            default: text = k;
        }
        int s = Math.max(0, editor.getSelectionStart()), e = Math.max(0, editor.getSelectionEnd());
        editor.getText().replace(Math.min(s, e), Math.max(s, e), text);
    }

    private static final Pattern KEYWORDS = Pattern.compile("\\b(def|class|return|if|elif|else|for|while|in|not|and|or|import|from|as|try|except|finally|with|lambda|None|True|False|pass|break|continue|yield|async|await|global|self|function|var|let|const|null|true|false|new)\\b");
    private static final Pattern STRINGS = Pattern.compile("[fFrRbB]?(\"\"\"[\\s\\S]*?\"\"\"|\"(?:[^\"\\\\\\n]|\\\\.)*\"|'(?:[^'\\\\\\n]|\\\\.)*')");
    private static final Pattern COMMENTS = Pattern.compile("(#|//)[^\\n]*");
    private static final Pattern NUMBERS = Pattern.compile("\\b\\d+(\\.\\d+)?\\b");
    private static final Pattern DEFS = Pattern.compile("(?<=\\bdef |\\bclass |\\bfunction )\\w+");

    private void highlight() {
        if (editor == null) return;
        Editable text = editor.getText();
        if (text.length() > 60000) return;
        highlighting = true;
        try {
            for (ForegroundColorSpan sp : text.getSpans(0, text.length(), ForegroundColorSpan.class)) text.removeSpan(sp);
            boolean dark = Theme.isCurrentThemeDark();
            color(text, KEYWORDS, dark ? 0xFFC792EA : 0xFF7C3AED);
            color(text, DEFS, dark ? 0xFF82AAFF : 0xFF1E66F5);
            color(text, NUMBERS, dark ? 0xFFF78C6C : 0xFFD9480F);
            color(text, STRINGS, dark ? 0xFFC3E88D : 0xFF2F9E44);
            color(text, COMMENTS, dark ? 0xFF7F8C98 : 0xFF868E96);
        } catch (Throwable e) {
            FileLog.e(e);
        }
        highlighting = false;
    }

    private static void color(Editable text, Pattern p, int color) {
        Matcher m = p.matcher(text);
        while (m.find()) {
            text.setSpan(new ForegroundColorSpan(color), m.start(), m.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void save(boolean force, Runnable done) {
        if (busy) return;
        String code = editor.getText().toString();
        if (code.trim().isEmpty()) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Код пуст").show();
            return;
        }
        busy = true;
        Utilities.globalQueue.postRunnable(() -> {
            String error = "", failure = null;
            SladkiyJs.Plugin plugin = null;
            try {
                if (!force) error = SladkiyPlugins.validateSource(fileName, code);
                if (error.isEmpty()) plugin = SladkiyPlugins.saveEditor(fileName, code, disk);
            } catch (Throwable e) {
                failure = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            String syntax = error, fail = failure;
            SladkiyJs.Plugin loaded = plugin;
            AndroidUtilities.runOnUIThread(() -> {
                busy = false;
                if (loaded != null) disk = saved = code;
                if (getParentActivity() == null) return;
                if (fail != null) {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не сохранилось: " + fail).show();
                } else if (loaded == null) {
                    showError(syntax);
                } else if (!TextUtils.isEmpty(loaded.error)) {
                    showDialog(new AlertDialog.Builder(getParentActivity())
                            .setTitle("Сохранено, но не запускается")
                            .setMessage(loaded.error)
                            .setPositiveButton("Понятно", null)
                            .create());
                } else if (done != null) {
                    done.run();
                } else {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, org.telegram.messenger.SladkiyPluginGuard.active() ? "Сохранено. Сейчас безопасный режим, плагины не работают" : SladkiyPlugins.isEnabled(fileName)
                            ? "Сохранено, плагин работает" : "Сохранено. Включи плагин в списке").show();
                }
            });
        });
    }

    private void showError(String error) {
        Matcher m = Pattern.compile("Строка (\\d+)|#(\\d+)\\)").matcher(error);
        int line = m.find() ? Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2)) : 0;
        showDialog(new AlertDialog.Builder(getParentActivity())
                .setTitle("Ошибка в коде")
                .setMessage(error)
                .setPositiveButton(line > 0 ? "К строке " + line : "Исправить", (d, w) -> goToLine(line))
                .setNegativeButton("Сохранить так", (d, w) -> save(true, null))
                .create());
    }

    private void goToLine(int line) {
        if (line <= 0) return;
        String text = editor.getText().toString();
        int start = 0;
        for (int i = 1; i < line; i++) {
            int next = text.indexOf('\n', start);
            if (next < 0) break;
            start = next + 1;
        }
        int end = text.indexOf('\n', start);
        editor.requestFocus();
        editor.setSelection(start, end < 0 ? text.length() : end);
        AndroidUtilities.runOnUIThread(() -> AndroidUtilities.showKeyboard(editor), 200);
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (editor != null && !editor.getText().toString().equals(saved)) {
            if (invoked) {
                showDialog(new AlertDialog.Builder(getParentActivity())
                        .setTitle("Сохранить изменения?")
                        .setPositiveButton("Сохранить", (d, w) -> save(false, this::finishFragment))
                        .setNegativeButton("Выйти без сохранения", (d, w) -> {
                            saved = editor.getText().toString();
                            finishFragment();
                        })
                        .create());
            }
            return false;
        }
        return super.onBackPressed(invoked);
    }

    @Override
    public boolean isSwipeBackEnabled(MotionEvent event) {
        return false;
    }

    /** Новый плагин: спросить язык и имя файла, открыть редактор с шаблоном. Файл появится при сохранении. */
    public static void createNew(BaseFragment parent) {
        if (parent.getParentActivity() == null) return;
        parent.showDialog(new AlertDialog.Builder(parent.getParentActivity())
                .setTitle("На чём писать")
                .setItems(new CharSequence[]{"Python — полный доступ к приложению", "JavaScript — только сообщения и команды"},
                        (d, which) -> AndroidUtilities.runOnUIThread(() -> askName(parent, which == 0 ? ".py" : ".js"), 200))
                .create());
    }

    private static void askName(BaseFragment parent, String extension) {
        Context ctx = parent.getParentActivity();
        if (ctx == null) return;
        EditText input = new EditText(ctx);
        input.setHint("my_plugin");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        input.setHintTextColor(Theme.getColor(Theme.key_dialogTextBlack) & 0x60FFFFFF);
        FrameLayout box = new FrameLayout(ctx);
        box.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 8, 24, 0));
        parent.showDialog(new AlertDialog.Builder(ctx)
                .setTitle("Новый плагин")
                .setMessage("Имя файла. Расширение " + extension + " добавится само.")
                .setView(box)
                .setPositiveButton("Создать", (d, w) -> {
                    String name = input.getText().toString().trim().replaceAll("\\.(py|js|plugin)$", "").replaceAll("[^\\p{L}\\p{N}_-]", "_");
                    if (name.isEmpty()) name = "my_plugin";
                    if (name.length() > 60) name = name.substring(0, 60);
                    String base = name;
                    for (int i = 2; new File(SladkiyPlugins.dir(), name + extension).exists(); i++) name = base + "_" + i;
                    name += extension;
                    parent.presentFragment(new SladkiyPluginEditorActivity(name));
                })
                .setNegativeButton("Отмена", null)
                .create());
        AndroidUtilities.runOnUIThread(() -> {
            input.requestFocus();
            AndroidUtilities.showKeyboard(input);
        }, 200);
    }
}

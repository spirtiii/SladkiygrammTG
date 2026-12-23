package org.telegram.messenger;

import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;

/** SladkiyGram 6.3: пункт «SladkiyGram» в меню чата, шаблоны ответов и действие на двойной тап. */
public class SladkiyChatTools {

    public static final int MENU = 0x5a1006;

    // ===================== меню чата =====================

    /** Все действия мода одним листом, чтобы меню чата не разрасталось. */
    public static void show(ChatActivity chat, Runnable summary) {
        Context context = chat.getParentActivity();
        if (context == null) return;
        ArrayList<CharSequence> names = new ArrayList<>();
        ArrayList<Integer> icons = new ArrayList<>();
        ArrayList<Runnable> actions = new ArrayList<>();
        if (chat.getCurrentEncryptedChat() == null) {
            add(names, icons, actions, "Пересказать чат", R.drawable.msg_list, summary);
        }
        if (chat.getCurrentEncryptedChat() == null) {
            add(names, icons, actions, "Машина времени", R.drawable.msg_calendar2, () -> org.telegram.ui.Components.SladkiyTimeline.toggle(chat));
            add(names, icons, actions, "Найди мне в этом чате", R.drawable.msg_search, () -> chat.presentFragment(new org.telegram.ui.SladkiyFindActivity(chat.getDialogId())));
            add(names, icons, actions, "Два чата сразу", R.drawable.sg_split, () -> org.telegram.ui.SladkiySplitActivity.open(chat));
        }
        if (chat.getCurrentEncryptedChat() == null) {
            add(names, icons, actions, "Картинка из переписки", R.drawable.msg_photos, () -> org.telegram.ui.SladkiyShotActivity.open(chat, chat.sgOnScreen()));
        }
        add(names, icons, actions, "Шаблоны ответов", R.drawable.menu_quickreply, () -> chooseTemplate(chat));
        add(names, icons, actions, "Стиль текста", R.drawable.msg_photo_text_framed, () -> SladkiyFeatures.chooseTextStyle(chat));
        add(names, icons, actions, "Войсченджер", R.drawable.msg_voicechat, () -> SladkiyFeatures.chooseVoice(chat));
        long dialogId = chat.getDialogId();
        if (SladkiyFeatures.chatPinEnabled()) {
            add(names, icons, actions, SladkiyFeatures.isChatLocked(chat.getCurrentAccount(), dialogId) ? "Убрать PIN с чата" : "PIN на этот чат",
                    R.drawable.msg_secret, () -> SladkiyFeatures.toggleChatPin(chat, dialogId));
        }
        if (chat.getCurrentEncryptedChat() == null) {
            add(names, icons, actions, "Вибрация чата", R.drawable.msg_noise_on, () -> chat.showDialog(org.telegram.ui.Components.SladkiyVibrationSheet.choose(context, "Вибрация чата",
                    SladkiyVibration.forChat(chat.getCurrentAccount(), dialogId), chat.getResourceProvider(), id -> SladkiyVibration.setChat(chat.getCurrentAccount(), dialogId, id))));
        }
        if (!SladkiyPlugins.menuItems("chat").isEmpty()) {
            add(names, icons, actions, "Плагины", R.drawable.msg_addbot, () -> SladkiyFeatures.showPluginActions(chat, "chat", dialogId));
        }
        int[] drawables = new int[icons.size()];
        for (int i = 0; i < drawables.length; i++) drawables[i] = icons.get(i);
        chat.showDialog(new BottomSheet.Builder(context, false, chat.getResourceProvider())
                .setTitle("SladkiyGram")
                // пункт открывает своё окно: ждём, пока закроется лист
                .setItems(names.toArray(new CharSequence[0]), drawables, (d, which) -> AndroidUtilities.runOnUIThread(actions.get(which), 200))
                .create());
    }

    private static void add(ArrayList<CharSequence> names, ArrayList<Integer> icons, ArrayList<Runnable> actions, String name, int icon, Runnable action) {
        names.add(name);
        icons.add(icon);
        actions.add(action);
    }

    // ===================== шаблоны =====================

    private static final String TEMPLATES = "templates";
    private static final int MAX_LENGTH = 4000;

    public static ArrayList<String> templates() {
        ArrayList<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(SladkiyFeatures.prefs().getString(TEMPLATES,
                    "[\"Привет! Как дела?\",\"Сейчас занят, отвечу позже\",\"Уже еду\",\"Спасибо!\"]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Exception e) {
            FileLog.e(e);
        }
        return out;
    }

    private static void save(ArrayList<String> list) {
        SladkiyFeatures.prefs().edit().putString(TEMPLATES, new JSONArray(list).toString()).apply();
    }

    private static void chooseTemplate(ChatActivity chat) {
        if (chat.getParentActivity() == null) return;
        ArrayList<String> list = templates();
        CharSequence[] names = new CharSequence[list.size() + 1];
        for (int i = 0; i < list.size(); i++) names[i] = shorten(list.get(i));
        names[list.size()] = "Новый шаблон…";
        chat.showDialog(new AlertDialog.Builder(chat.getParentActivity(), chat.getResourceProvider())
                .setTitle("Шаблоны ответов")
                .setItems(names, (d, which) -> {
                    if (which == list.size()) {
                        AndroidUtilities.runOnUIThread(() -> editTemplate(chat, -1, null), 200);
                    } else {
                        insert(chat, list.get(which));
                    }
                })
                .create());
    }

    public static String shorten(String s) {
        s = s.replace('\n', ' ');
        return s.length() > 60 ? s.substring(0, 59).trim() + "…" : s;
    }

    /** Вставляет текст в поле ввода у курсора: отправляет сам человек. */
    private static void insert(ChatActivity chat, String text) {
        if (chat.getChatActivityEnterView() == null) return;
        CharSequence field = chat.getChatActivityEnterView().getFieldText();
        if (field == null) {
            chat.getChatActivityEnterView().setFieldText(text, false);
        } else {
            int at = Math.max(0, Math.min(field.length(), chat.getChatActivityEnterView().getCursorPosition()));
            boolean space = at > 0 && !Character.isWhitespace(field.charAt(at - 1));
            chat.getChatActivityEnterView().replaceWithText(at, 0, space ? " " + text : text, true);
        }
        chat.getChatActivityEnterView().openKeyboard();
    }

    /** Окно нового (index = -1) или существующего шаблона. */
    public static void editTemplate(BaseFragment fragment, int index, Runnable done) {
        Context context = fragment.getParentActivity();
        if (context == null) return;
        ArrayList<String> list = templates();
        boolean exists = index >= 0 && index < list.size();
        EditTextBoldCursor edit = new EditTextBoldCursor(context);
        edit.setText(exists ? list.get(index) : "");
        edit.setHint("Текст ответа");
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setMaxLines(6);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setHintTextColor(Theme.getColor(Theme.key_dialogTextGray3));
        edit.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setBackground(null);
        edit.setLineColors(Theme.getColor(Theme.key_dialogInputField), Theme.getColor(Theme.key_dialogInputFieldActivated), Theme.getColor(Theme.key_text_RedBold));
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_LENGTH)});
        edit.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
        edit.setSelection(edit.length());
        FrameLayout box = new FrameLayout(context);
        box.addView(edit, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 4, 24, 0));
        AlertDialog.Builder b = new AlertDialog.Builder(context)
                .setTitle(exists ? "Шаблон" : "Новый шаблон")
                .setView(box)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String text = edit.getText().toString().trim();
                    if (text.isEmpty()) return;
                    if (exists) list.set(index, text);
                    else list.add(text);
                    save(list);
                    if (done != null) done.run();
                })
                .setNegativeButton("Отмена", null);
        if (exists) {
            b.setNeutralButton("Удалить", (d, w) -> {
                list.remove(index);
                save(list);
                if (done != null) done.run();
            });
        }
        fragment.showDialog(b.create());
        AndroidUtilities.runOnUIThread(() -> {
            edit.requestFocus();
            AndroidUtilities.showKeyboard(edit);
        }, 200);
    }

    // ===================== двойной тап =====================

    public static final String DOUBLE_TAP = "doubleTap";
    public static final int TAP_REACTION = 0, TAP_REPLY = 1, TAP_COPY = 2, TAP_FORWARD = 3, TAP_NONE = 4;
    public static final String[] TAP_NAMES = {"Реакция", "Ответить", "Копировать текст", "Переслать", "Ничего"};

    public static int doubleTap() {
        int v = SladkiyFeatures.integer(DOUBLE_TAP, TAP_REACTION);
        return v >= 0 && v < TAP_NAMES.length ? v : TAP_REACTION;
    }
}

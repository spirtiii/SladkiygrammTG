package org.telegram.ui.Components;

import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

/** SladkiyGram: окно с одним полем ввода. */
public class SladkiyInput {

    public static void ask(BaseFragment fragment, String title, String value, String hint, int max, boolean multiline, Utilities.Callback<String> done) {
        ask(fragment, title, value, hint, max, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0), done);
    }

    /** type — вид клавиатуры из InputType. */
    public static void ask(BaseFragment fragment, String title, String value, String hint, int max, int type, Utilities.Callback<String> done) {
        boolean multiline = (type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT && (type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        Context context = fragment.getParentActivity();
        if (context == null) return;
        Theme.ResourcesProvider provider = fragment.getResourceProvider();
        EditTextBoldCursor edit = new EditTextBoldCursor(context);
        edit.setText(value == null ? "" : value);
        edit.setHint(hint);
        edit.setInputType(type);
        edit.setMaxLines(multiline ? 6 : 1);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        edit.setHintTextColor(Theme.getColor(Theme.key_dialogTextGray3, provider));
        edit.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        edit.setBackground(null);
        edit.setLineColors(Theme.getColor(Theme.key_dialogInputField, provider), Theme.getColor(Theme.key_dialogInputFieldActivated, provider), Theme.getColor(Theme.key_text_RedBold, provider));
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        edit.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
        edit.setSelection(edit.length());
        FrameLayout box = new FrameLayout(context);
        box.addView(edit, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 4, 24, 0));
        AlertDialog dialog = new AlertDialog.Builder(context, provider)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("Готово", (d, w) -> done.run(edit.getText().toString().trim()))
                .setNegativeButton("Отмена", null)
                .create();
        dialog.setOnShowListener(d -> AndroidUtilities.runOnUIThread(() -> {
            edit.requestFocus();
            AndroidUtilities.showKeyboard(edit);
        }, 100));
        fragment.showDialog(dialog);
    }
}

package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyArchive;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.FlickerLoadingView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Locale;

/** SladkiyGram: удалённые и изменённые сообщения из всех чатов, с поиском. */
public class SladkiyArchiveActivity extends UniversalFragment {

    private static final int ID_MORE = 1, ID_ROW = 1000, PAGE = 100;

    private SladkiyArchive.Result result;
    private final ArrayList<SladkiyArchive.Row> shown = new ArrayList<>();
    private String query = "";
    private boolean edited;
    private int limit = PAGE;
    private Tabs tabs;
    private final Runnable search = this::refresh;

    @Override
    public boolean onFragmentCreate() {
        SladkiyArchive.load(currentAccount, r -> {
            result = r;
            if (r.deleted.isEmpty() && !r.edited.isEmpty()) edited = true;
            if (listView != null) refresh();
        });
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        AndroidUtilities.cancelRunOnUIThread(search);
        super.onFragmentDestroy();
    }

    @Override
    protected CharSequence getTitle() {
        return "Удалённые и изменённые";
    }

    @Override
    public View createView(Context context) {
        tabs = new Tabs(context);
        View view = super.createView(context);
        ActionBarMenuItem item = actionBar.createMenu().addItem(0, R.drawable.outline_header_search, getResourceProvider())
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchCollapse() {
                        setQuery("");
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        setQuery(editText.getText().toString());
                    }
                });
        item.setSearchFieldHint("Текст, чат или имя");
        item.setContentDescription("Поиск");
        return view;
    }

    private void setQuery(String text) {
        text = text.trim().toLowerCase(Locale.ROOT);
        if (text.equals(query)) return;
        query = text;
        AndroidUtilities.cancelRunOnUIThread(search);
        AndroidUtilities.runOnUIThread(search, text.isEmpty() ? 0 : 200);
    }

    /** Список с начала: сменилась вкладка или запрос. */
    private void refresh() {
        limit = PAGE;
        listView.adapter.update(false);
        listView.scrollToPosition(0);
    }

    private static int count(ArrayList<SladkiyArchive.Row> rows, String query) {
        int n = 0;
        for (SladkiyArchive.Row row : rows) if (row.matches(query)) n++;
        return n;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        shown.clear();
        if (result == null) {
            for (int i = 0; i < 8; i++) items.add(UItem.asFlicker(-1 - i, FlickerLoadingView.DIALOG_CELL_TYPE));
            return;
        }
        int deletedCount = count(result.deleted, query), editedCount = count(result.edited, query);
        tabs.set(deletedCount, editedCount);
        items.add(UItem.asCustom(tabs, 56));
        int total = edited ? editedCount : deletedCount;
        for (SladkiyArchive.Row row : edited ? result.edited : result.deleted) {
            if (shown.size() >= limit) break;
            if (!row.matches(query)) continue;
            items.add(UItem.asSearchMessage(ID_ROW + shown.size(), row.object()));
            shown.add(row);
        }
        if (total > shown.size()) {
            items.add(UItem.asButton(ID_MORE, R.drawable.msg_download, "Показать ещё", String.valueOf(total - shown.size())));
        }
        items.add(UItem.asShadow(footer(total)));
    }

    private String footer(int total) {
        if (total == 0) {
            if (!TextUtils.isEmpty(query)) return "Ничего не нашлось.";
            return edited ? "Пока пусто. Сюда попадёт сообщение, если собеседник его изменит."
                    : "Пока пусто. Сюда попадёт сообщение, если собеседник его удалит.";
        }
        return (edited ? "Здесь текст до правки. " : "") + "Нажми, чтобы открыть в чате. Удерживай, чтобы скопировать текст. Чатов из тайника и под PIN здесь нет, пока они закрыты.";
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_MORE) {
            limit += PAGE;
            listView.adapter.update(true);
            return;
        }
        SladkiyArchive.Row row = row(item);
        if (row == null) return;
        Bundle args = new Bundle();
        if (row.dialogId > 0) args.putLong("user_id", row.dialogId);
        else args.putLong("chat_id", -row.dialogId);
        args.putInt("message_id", row.message.id);
        if (getMessagesController().checkCanOpenChat(args, this)) presentFragment(new ChatActivity(args));
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        SladkiyArchive.Row row = row(item);
        if (row == null || TextUtils.isEmpty(row.message.message)) return false;
        AndroidUtilities.addToClipboard(row.message.message);
        BulletinFactory.of(this).createCopyBulletin("Текст скопирован").show();
        return true;
    }

    private SladkiyArchive.Row row(UItem item) {
        int i = item.id - ID_ROW;
        return i >= 0 && i < shown.size() ? shown.get(i) : null;
    }

    private class Tabs extends LinearLayout {
        private final TextView[] tab = new TextView[2];

        Tabs(Context context) {
            super(context);
            setPadding(dp(12), dp(9), dp(12), dp(9));
            for (int i = 0; i < 2; i++) {
                final boolean second = i == 1;
                TextView v = tab[i] = new TextView(context);
                v.setGravity(Gravity.CENTER);
                v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                v.setTypeface(AndroidUtilities.bold());
                v.setSingleLine(true);
                v.setOnClickListener(x -> {
                    if (edited == second) return;
                    edited = second;
                    refresh();
                });
                addView(v, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f, second ? 4 : 0, 0, second ? 0 : 4, 0));
            }
        }

        void set(int deletedCount, int editedCount) {
            for (int i = 0; i < 2; i++) {
                boolean on = edited == (i == 1);
                tab[i].setText((i == 0 ? "Удалённые " : "Изменённые ") + (i == 0 ? deletedCount : editedCount));
                tab[i].setSelected(on);
                int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
                tab[i].setTextColor(on ? Theme.getColor(Theme.key_featuredStickers_buttonText) : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                tab[i].setBackground(on ? Theme.createSimpleSelectorRoundRectDrawable(dp(10), accent, Theme.getColor(Theme.key_featuredStickers_addButtonPressed))
                        : Theme.createSimpleSelectorRoundRectDrawable(dp(10), 0, Theme.getColor(Theme.key_listSelector)));
            }
        }
    }
}

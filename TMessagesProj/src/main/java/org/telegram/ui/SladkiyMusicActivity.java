package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyCandy;
import org.telegram.messenger.SladkiyMusic;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.FlickerLoadingView;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.SladkiyInput;
import org.telegram.ui.Components.SladkiyPlayerSheet;
import org.telegram.ui.Components.SladkiyTrackCell;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** SladkiyGram: музыка из всех чатов. Песни, исполнители и плейлисты, снизу маленький плеер. */
public class SladkiyMusicActivity extends UniversalFragment {

    /** С этим действием приложение открывает значок «Музыка» на рабочем столе. */
    public static final String ACTION = "sladkiygram.music";

    private static final int SONGS = 0, ARTISTS = 1, LISTS = 2;
    private static final String[] TABS = {"Песни", "Исполнители", "Плейлисты"};
    private static final String[] SORTS = {"Сначала новые", "По названию", "По исполнителю"};
    private static final int ID_TABS = 1, ID_PLAY = 2, ID_NEW = 3, ID_ROW = 1000;
    private static final int MENU_SEARCH = 10, MENU_MORE = 11;

    private static int tab, sort;

    private final String artist, listId;
    private SladkiyMusic.Library library;
    private SladkiyMusic.Loader loader;
    private boolean searching = true;
    private String query = "";
    private final ArrayList<SladkiyMusic.Song> shown = new ArrayList<>();
    private final ArrayList<Map.Entry<String, ArrayList<SladkiyMusic.Song>>> shownArtists = new ArrayList<>();
    private ArrayList<Map.Entry<String, ArrayList<SladkiyMusic.Song>>> artists;
    private final ArrayList<SladkiyMusic.Playlist> shownLists = new ArrayList<>();
    private Tabs tabs;
    private PlayButtons play;
    private SladkiyPlayerSheet.Mini mini;
    private ActionBarMenuItem searchItem;

    public SladkiyMusicActivity() {
        this(null, null, null);
    }

    private SladkiyMusicActivity(String artist, String listId, SladkiyMusic.Library library) {
        this.artist = artist;
        this.listId = listId;
        this.library = library;
    }

    public static SladkiyMusicActivity artist(String name) {
        return new SladkiyMusicActivity(name, null, null);
    }

    private boolean home() {
        return artist == null && listId == null;
    }

    private SladkiyMusic.Playlist list() {
        return listId == null ? null : SladkiyMusic.playlist(currentAccount, listId);
    }

    @Override
    protected CharSequence getTitle() {
        return artist != null ? artist : listId != null ? (list() == null ? "Плейлист" : list().name) : "Музыка";
    }

    @Override
    public View createView(Context context) {
        tabs = new Tabs(context);
        play = new PlayButtons(context);
        View view = super.createView(context);
        ActionBarMenu menu = actionBar.createMenu();
        searchItem = menu.addItem(MENU_SEARCH, R.drawable.outline_header_search, getResourceProvider())
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchCollapse() {
                        query = "";
                        refresh();
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        query = editText.getText().toString().trim().toLowerCase(Locale.ROOT);
                        refresh();
                    }
                });
        searchItem.setSearchFieldHint("Песня или исполнитель");
        searchItem.setContentDescription("Поиск");
        ActionBarMenuItem more = menu.addItem(MENU_MORE, R.drawable.ic_ab_other);
        more.setContentDescription("Ещё");
        more.setOnClickListener(this::openMenu);

        mini = new SladkiyPlayerSheet.Mini(context, () -> showDialog(new SladkiyPlayerSheet(context)), this::playingChanged);
        contentView.addView(mini, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 64, Gravity.BOTTOM, 12, 0, 12, 12));
        listView.setClipToPadding(false);
        playingChanged();
        return view;
    }

    private void playingChanged() {
        listView.setPadding(0, 0, 0, mini.getVisibility() == View.VISIBLE ? dp(88) : 0);
        for (int i = 0; i < listView.getChildCount(); i++) listView.getChildAt(i).invalidate();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (loader == null && library == null) {
            loader = SladkiyMusic.load(currentAccount, (found, searching) -> {
                library = found;
                artists = null;
                this.searching = searching;
                refresh();
            });
        } else {
            refresh(); // могли изменить плейлист
        }
    }

    @Override
    public void onFragmentDestroy() {
        if (loader != null) loader.cancel();
        super.onFragmentDestroy();
    }

    private void refresh() {
        if (listView != null) listView.adapter.update(true);
    }

    // ===================== список =====================

    private static boolean has(String text, String query) {
        return query.isEmpty() || text.toLowerCase(Locale.ROOT).contains(query);
    }

    private void collect(List<SladkiyMusic.Song> from) {
        shown.clear();
        for (SladkiyMusic.Song s : from) if (has(s.title + " " + s.artist, query)) shown.add(s);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        shown.clear();
        shownArtists.clear();
        shownLists.clear();
        if (home() && query.isEmpty()) items.add(UItem.asCustom(ID_TABS, tabs));
        if (library == null) {
            for (int i = 0; i < 8; i++) items.add(UItem.asFlicker(-10 - i, FlickerLoadingView.DIALOG_CELL_TYPE));
            return;
        }
        if (home() && tab == ARTISTS && query.isEmpty()) fillArtists(items);
        else if (home() && tab == LISTS && query.isEmpty()) fillLists(items);
        else fillSongs(items);
    }

    private void fillSongs(ArrayList<UItem> items) {
        List<SladkiyMusic.Song> from = library.songs;
        SladkiyMusic.Playlist list = list();
        if (artist != null) {
            from = library.of(artist);
        } else if (listId != null) {
            from = list == null ? new ArrayList<>() : list.in(library);
        } else if (sort != 0) {
            from = new ArrayList<>(from);
            Collections.sort(from, (a, b) -> {
                int byArtist = sort == 2 ? a.by().compareToIgnoreCase(b.by()) : 0;
                return byArtist != 0 ? byArtist : a.title.compareToIgnoreCase(b.title);
            });
        }
        collect(from);
        if (shown.isEmpty()) {
            items.add(UItem.asShadow(!query.isEmpty() ? "Такой песни нет." : listId != null ? "Здесь пока пусто. Открой ⋮ у песни и выбери «В плейлист»."
                    : searching ? "Ищу музыку в чатах…" : "В чатах пока нет музыки. Пришли песню в «Избранное» или открой канал с музыкой, и она появится здесь."));
            return;
        }
        if (query.isEmpty()) {
            play.set(shown.size(), seconds(shown), searching && home());
            items.add(UItem.asCustom(ID_PLAY, play));
        }
        for (int i = 0; i < shown.size(); i++) {
            SladkiyMusic.Song s = shown.get(i);
            items.add(SladkiyTrackCell.Factory.song(ID_ROW + i, s, v -> songMenu(v, s)));
        }
        items.add(UItem.asShadow(null));
    }

    private ArrayList<Map.Entry<String, ArrayList<SladkiyMusic.Song>>> artists() {
        if (artists == null) artists = new ArrayList<>(library.artists().entrySet());
        return artists;
    }

    private void fillArtists(ArrayList<UItem> items) {
        shownArtists.addAll(artists());
        if (shownArtists.isEmpty()) {
            items.add(UItem.asShadow(searching ? "Ищу музыку в чатах…" : "Исполнителей пока нет."));
            return;
        }
        for (int i = 0; i < shownArtists.size(); i++) {
            Map.Entry<String, ArrayList<SladkiyMusic.Song>> e = shownArtists.get(i);
            items.add(SladkiyTrackCell.Factory.group(ID_ROW + i, e.getKey(), songs(e.getValue().size()), e.getValue(), true, null));
        }
        items.add(UItem.asShadow(null));
    }

    private void fillLists(ArrayList<UItem> items) {
        shownLists.addAll(SladkiyMusic.playlists(currentAccount));
        for (int i = 0; i < shownLists.size(); i++) {
            SladkiyMusic.Playlist p = shownLists.get(i);
            ArrayList<SladkiyMusic.Song> in = p.in(library);
            items.add(SladkiyTrackCell.Factory.group(ID_ROW + i, p.name, in.isEmpty() ? "пусто" : songs(in.size()) + " · " + length(seconds(in)), in, false,
                    SladkiyMusic.LIKED.equals(p.id) ? null : v -> listMenu(v, p)));
        }
        items.add(UItem.asButton(ID_NEW, R.drawable.msg_add, "Новый плейлист").accent());
        items.add(UItem.asShadow("Плейлисты живут на этом телефоне и попадают в резервную копию."));
    }

    private static int seconds(List<SladkiyMusic.Song> songs) {
        int sum = 0;
        for (SladkiyMusic.Song s : songs) sum += s.seconds;
        return sum;
    }

    /** 1 песня, 2 песни, 5 песен. */
    static String songs(int n) {
        int a = n % 10, b = n % 100;
        return n + (a == 1 && b != 11 ? " песня" : a >= 2 && a <= 4 && (b < 12 || b > 14) ? " песни" : " песен");
    }

    static String length(int seconds) {
        int m = Math.max(1, seconds / 60);
        return m < 60 ? m + " мин" : m / 60 + " ч" + (m % 60 == 0 || m >= 600 ? "" : " " + m % 60 + " мин");
    }

    // ===================== нажатия =====================

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_NEW) {
            SladkiyInput.ask(this, "Новый плейлист", "", "Название", 40, false, name -> {
                if (name.trim().isEmpty()) return;
                SladkiyMusic.create(currentAccount, name.trim());
                refresh();
            });
            return;
        }
        int i = item.id - ID_ROW;
        if (i < 0) return;
        if (i < shown.size()) {
            SladkiyMusic.play(shown, shown.get(i));
        } else if (i < shownArtists.size()) {
            presentFragment(new SladkiyMusicActivity(shownArtists.get(i).getKey(), null, library));
        } else if (i < shownLists.size()) {
            presentFragment(new SladkiyMusicActivity(null, shownLists.get(i).id, library));
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        int i = item.id - ID_ROW;
        if (i < 0) return false;
        if (i < shown.size()) songMenu(view, shown.get(i));
        else if (i < shownLists.size() && !SladkiyMusic.LIKED.equals(shownLists.get(i).id)) listMenu(view, shownLists.get(i));
        else return false;
        return true;
    }

    private void songMenu(View v, SladkiyMusic.Song s) {
        boolean liked = SladkiyMusic.liked(currentAccount, s.id);
        SladkiyMusic.Playlist here = list();
        ItemOptions.makeOptions(this, v)
                .add(liked ? R.drawable.msg_unfave : R.drawable.msg_fave, liked ? "Убрать из любимого" : "В любимое", () -> {
                    SladkiyMusic.toggle(currentAccount, SladkiyMusic.playlists(currentAccount).get(0), s.id);
                    refresh();
                })
                .add(R.drawable.msg_addfolder, "В плейлист", () -> SladkiyPlayerSheet.addSheet(getContext(), currentAccount, s.id))
                .add(R.drawable.msg_openin, "Открыть в чате", () -> SladkiyPlayerSheet.openChat(this, s.dialogId(), s.messageId()))
                .addIf(here != null && !SladkiyMusic.LIKED.equals(listId), R.drawable.msg_delete, "Убрать из плейлиста", true, () -> {
                    if (here.songs.contains(s.id)) SladkiyMusic.toggle(currentAccount, here, s.id);
                    refresh();
                })
                .setGravity(Gravity.RIGHT)
                .show();
    }

    private void listMenu(View v, SladkiyMusic.Playlist p) {
        ItemOptions.makeOptions(this, v)
                .add(R.drawable.msg_edit, "Переименовать", () -> SladkiyInput.ask(this, "Название", p.name, "Название", 40, false, name -> {
                    if (name.trim().isEmpty()) return;
                    p.name = name.trim();
                    SladkiyMusic.save(currentAccount);
                    refresh();
                }))
                .add(R.drawable.msg_delete, "Удалить", true, () -> showDialog(new AlertDialog.Builder(getContext(), getResourceProvider())
                        .setTitle("Удалить «" + p.name + "»?")
                        .setMessage("Сами песни останутся в чатах.")
                        .setPositiveButton("Удалить", (d, w) -> {
                            SladkiyMusic.delete(currentAccount, p);
                            refresh();
                        })
                        .setNegativeButton("Отмена", null)
                        .create()))
                .setGravity(Gravity.RIGHT)
                .show();
    }

    private void openMenu(View v) {
        ItemOptions o = ItemOptions.makeOptions(this, v);
        if (home() && tab == SONGS) {
            for (int i = 0; i < SORTS.length; i++) {
                int index = i;
                o.addChecked(sort == i, SORTS[i], () -> {
                    sort = index;
                    refresh();
                    listView.scrollToPosition(0);
                });
            }
            o.addGap();
        }
        o.add(R.drawable.msg_home, "Значок на рабочий стол", this::pin);
        o.addChecked(SladkiyMusic.own(), "Большой плеер вместо обычного", () -> SladkiyMusic.setOwn(!SladkiyMusic.own()));
        o.setGravity(Gravity.RIGHT).show();
    }

    /** Отдельный значок, который открывает сразу музыку. */
    private void pin() {
        Context context = getContext();
        try {
            int size = dp(108); // адаптивный значок: рисунок в средних двух третях
            Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            int[] palette = SladkiyCandy.palette(Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon));
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(SladkiyCandy.gradient(size, size, palette[0], palette[1]));
            c.drawRect(0, 0, size, size, p);
            p.setShader(null);
            p.setColor(0xFFFFFFFF);
            // нота, у которой вместо головки конфета
            float u = size / 108f;
            SladkiyCandy.drawFlat(c, 47 * u, 65 * u, 8.2f * u, SladkiyCandy.REST, p);
            c.drawRoundRect(53 * u, 34 * u, 57.5f * u, 64 * u, 2 * u, 2 * u, p);
            android.graphics.Path flag = new android.graphics.Path();
            flag.moveTo(53 * u, 34 * u);
            flag.cubicTo(58 * u, 42 * u, 71 * u, 42 * u, 68 * u, 56 * u);
            flag.cubicTo(66 * u, 48 * u, 60 * u, 49 * u, 57 * u, 48 * u);
            flag.close();
            c.drawPath(flag, p);
            Intent intent = new Intent(context, LaunchActivity.class).setAction(ACTION).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            boolean asked = ShortcutManagerCompat.isRequestPinShortcutSupported(context) && ShortcutManagerCompat.requestPinShortcut(context,
                    new ShortcutInfoCompat.Builder(context, "sladkiy_music").setShortLabel("Музыка").setIntent(intent).setIcon(IconCompat.createWithAdaptiveBitmap(b)).build(), null);
            if (!asked) BulletinFactory.of(this).createErrorBulletin("Этот рабочий стол не умеет добавлять значки").show();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    // ===================== верх экрана =====================

    private static TextView chip(Context context, String name) {
        TextView t = new TextView(context);
        t.setText(name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14.5f);
        t.setTypeface(AndroidUtilities.bold());
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        ScaleStateListAnimator.apply(t, 0.04f, 1.2f);
        return t;
    }

    private static GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    /** Песни, исполнители, плейлисты. */
    private class Tabs extends LinearLayout {
        private final TextView[] names = new TextView[TABS.length];

        Tabs(Context context) {
            super(context);
            setPadding(dp(16), dp(12), dp(16), dp(8));
            LinearLayout bar = new LinearLayout(context);
            bar.setBackground(round(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), 0.07f), 20));
            for (int i = 0; i < TABS.length; i++) {
                int index = i;
                names[i] = chip(context, TABS[i]);
                names[i].setOnClickListener(v -> {
                    if (tab == index) return;
                    tab = index;
                    paint();
                    refresh();
                    listView.scrollToPosition(0);
                });
                bar.addView(names[i], LayoutHelper.createLinear(0, 40, 1f));
            }
            addView(bar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40));
            paint();
        }

        private void paint() {
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon);
            for (int i = 0; i < names.length; i++) {
                names[i].setBackground(i == tab ? round(accent, 20) : null);
                names[i].setTextColor(i == tab ? SladkiyPlayerSheet.onAccent(accent) : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
                names[i].setSelected(i == tab);
            }
        }
    }

    /** «Слушать», «Перемешать» и сколько здесь музыки. */
    private class PlayButtons extends LinearLayout {
        private final TextView info;

        PlayButtons(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(dp(16), dp(8), dp(16), dp(8));
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon);
            LinearLayout row = new LinearLayout(context);
            TextView all = chip(context, "Слушать"), mix = chip(context, "Перемешать");
            all.setBackground(round(accent, 22));
            all.setTextColor(SladkiyPlayerSheet.onAccent(accent));
            all.setOnClickListener(v -> {
                if (shown.isEmpty()) return;
                if (org.telegram.messenger.SharedConfig.shuffleMusic) org.telegram.messenger.MediaController.getInstance().setPlaybackOrderType(0);
                SladkiyMusic.play(shown, shown.get(0));
            });
            mix.setBackground(round(Theme.multAlpha(accent, 0.16f), 22));
            mix.setTextColor(accent);
            mix.setOnClickListener(v -> SladkiyMusic.shuffle(shown));
            row.addView(all, LayoutHelper.createLinear(0, 44, 1f, 0, 0, 4, 0));
            row.addView(mix, LayoutHelper.createLinear(0, 44, 1f, 4, 0, 0, 0));
            addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
            info = new TextView(context);
            info.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            info.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            info.setGravity(Gravity.CENTER);
            addView(info, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));
        }

        void set(int count, int seconds, boolean more) {
            String text = songs(count) + " · " + length(seconds) + (more ? " · ищу ещё" : "");
            if (!TextUtils.equals(info.getText(), text)) info.setText(text);
        }
    }
}

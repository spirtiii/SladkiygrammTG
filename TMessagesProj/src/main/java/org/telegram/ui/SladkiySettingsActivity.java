package org.telegram.ui;

import android.view.View;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyConfig;
import org.telegram.messenger.SladkiyEdits;
import org.telegram.messenger.SladkiyExtras;
import org.telegram.messenger.SladkiyJs;
import org.telegram.messenger.SladkiyPlugins;
import org.telegram.messenger.SladkiyThemes;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** SladkiyGram: экран настроек мода. */
public class SladkiySettingsActivity extends UniversalFragment {

    private static final int ID_GHOST_ALL = 1;
    private static final int ID_ONLINE = 2;
    private static final int ID_TYPING = 3;
    private static final int ID_READ = 4;
    private static final int ID_STORIES = 5;
    private static final int ID_DELETED = 6;
    private static final int ID_CLEAR_DELETED = 7;
    private static final int ID_ADS = 8;
    private static final int ID_PLUGINS = 9;
    private static final int ID_CANDY = 10;
    private static final int ID_BLUR = 11;
    private static final int ID_GLASS = 12;
    private static final int ID_SNOW = 13;
    private static final int ID_STORE = 14;
    private static final int ID_FADED = 15;
    private static final int ID_EDITS = 16;
    private static final int ID_IDS = 17;
    private static final int ID_HIDDEN = 18;
    private static final int ID_FONT = 19;
    private static final int ID_SOUND = 20;
    private static final int ID_ICON = 21;
    private static final int ID_RESTART = 22;
    private static final int ID_THEME = 500;

    @Override
    public boolean onFragmentCreate() {
        SladkiyConfig.load();
        return super.onFragmentCreate();
    }

    @Override
    protected CharSequence getTitle() {
        return "SladkiyGram";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader("Сладкие темы 🎨"));
        int current = SladkiyThemes.currentId();
        for (int i = 0; i < SladkiyThemes.ALL.length; i++) {
            SladkiyThemes.Sweet s = SladkiyThemes.ALL[i];
            items.add(UItem.asButton(ID_THEME + i, s.emoji + "  " + s.name, s.id == current ? "✓" : (s.dark ? "тёмная" : "светлая")));
        }
        items.add(UItem.asShadow("Темы только для SladkiyGram: градиентный фон и пузыри сообщений. Включаются с анимацией."));

        items.add(UItem.asHeader("Только в SladkiyGram ⭐"));
        items.add(UItem.asButton(ID_HIDDEN, R.drawable.msg_secret, "Скрытые чаты", SladkiyExtras.unlocked ? "открыт" : "🔒"));
        items.add(UItem.asButton(ID_FONT, R.drawable.msg_text_outlined, "Шрифт сообщений", SladkiyExtras.FONT_NAMES[SladkiyExtras.currentFont()]));
        items.add(UItem.asButton(ID_SOUND, R.drawable.msg_unmute, "Звук уведомлений", SladkiyExtras.SOUND_NAMES[SladkiyExtras.currentSound()]));
        items.add(UItem.asButton(ID_ICON, R.drawable.msg_customize, "Иконка приложения"));
        items.add(UItem.asShadow("Скрыть чат — напиши в нём .hide. Статистика чата — напиши .stats. Иконки (6 цветов конфеты) — внизу экрана «Оформление»."));

        items.add(UItem.asHeader("Плагины 🧩"));
        items.add(UItem.asButton(ID_PLUGINS, R.drawable.msg_addbot, "Мои плагины", String.valueOf(countEnabledPlugins())));
        items.add(UItem.asButton(ID_STORE, R.drawable.msg_add, "Магазин плагинов"));
        items.add(UItem.asShadow("Плагины на Python: команды прямо в чате (.help, .calc, .zb, .tr), автоответчик и многое другое."));

        items.add(UItem.asHeader("Режим призрака 👻"));
        items.add(UItem.asCheck(ID_GHOST_ALL, "Включить всё сразу").setChecked(SladkiyConfig.isGhostFull()));
        items.add(UItem.asCheck(ID_ONLINE, "Не показывать «в сети»").setChecked(SladkiyConfig.ghostOnline));
        items.add(UItem.asCheck(ID_TYPING, "Не показывать «печатает…»").setChecked(SladkiyConfig.ghostTyping));
        items.add(UItem.asCheck(ID_READ, "Не ставить «прочитано»").setChecked(SladkiyConfig.ghostRead));
        items.add(UItem.asCheck(ID_STORIES, "Смотреть истории незаметно").setChecked(SladkiyConfig.ghostStories));
        items.add(UItem.asShadow("Собеседники не увидят, что ты в сети, печатаешь или прочитал. Если ответишь в чате, Telegram всё равно отметит его прочитанным."));

        items.add(UItem.asHeader("Удалённые и изменённые 🗑"));
        items.add(UItem.asCheck(ID_DELETED, "Сохранять удалённые").setChecked(SladkiyConfig.keepDeleted));
        items.add(UItem.asCheck(ID_FADED, "Удалённые полупрозрачные").setChecked(SladkiyConfig.deletedFaded));
        items.add(UItem.asCheck(ID_EDITS, "Показывать, что было до правки").setChecked(SladkiyConfig.keepEdits));
        items.add(UItem.asButton(ID_CLEAR_DELETED, "Забыть сохранённое", String.valueOf(SladkiyConfig.deletedCount() + SladkiyEdits.count())));
        items.add(UItem.asShadow("Удалённое сообщение остаётся с пометкой «удалено». У изменённого вместо «изменено» снизу мелким шрифтом виден старый текст. Работает для сообщений, которые SladkiyGram успел увидеть до удаления или правки."));

        items.add(UItem.asHeader("Профиль 🪪"));
        items.add(UItem.asCheck(ID_IDS, "Показывать ID и год регистрации").setChecked(SladkiyConfig.showIds));
        items.add(UItem.asShadow("В профиле человека появится его ID (нажми, чтобы скопировать) и примерный год регистрации — он считается по ID, поэтому неточный."));

        items.add(UItem.asHeader("Эффекты ✨"));
        if (LiteMode.isBlurSupported()) {
            items.add(UItem.asCheck(ID_BLUR, "Размытие (стекло)").setChecked(LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)));
            items.add(UItem.asCheck(ID_GLASS, "Жидкое стекло").setChecked(LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)));
        }
        items.add(UItem.asCheck(ID_SNOW, "Снегопад").setChecked(SladkiyConfig.snow));
        items.add(UItem.asCheck(ID_CANDY, "Конфетный дождь").setChecked(SladkiyConfig.candyRain));
        items.add(UItem.asButton(ID_RESTART, R.drawable.msg_retry, "Перезапустить и применить"));
        items.add(UItem.asShadow("Размытие и жидкое стекло включаются после перезапуска приложения — нажми кнопку выше. Снег идёт в шапке списка чатов и на фоне чатов. Конфетный дождь — когда в чате пишут 🍬 или 🍭."));

        items.add(UItem.asHeader("Реклама 🚫"));
        items.add(UItem.asCheck(ID_ADS, "Убрать рекламу").setChecked(SladkiyConfig.noAds));
        items.add(UItem.asShadow("Скрывает рекламу в каналах и пункты Premium и Business в настройках."));

        items.add(UItem.asCenterShadow("SladkiyGram " + SladkiyJs.VERSION + "\nСоздатель: " + SladkiyConfig.CREATOR + " · " + SladkiyConfig.YEAR));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_THEME && item.id - ID_THEME < SladkiyThemes.ALL.length) {
            SladkiyThemes.apply(SladkiyThemes.ALL[item.id - ID_THEME], view);
            listView.adapter.update(true);
            return;
        }
        switch (item.id) {
            case ID_GHOST_ALL:
                SladkiyConfig.setGhostFull(!SladkiyConfig.isGhostFull());
                break;
            case ID_ONLINE:
                SladkiyConfig.ghostOnline = !SladkiyConfig.ghostOnline;
                break;
            case ID_TYPING:
                SladkiyConfig.ghostTyping = !SladkiyConfig.ghostTyping;
                break;
            case ID_READ:
                SladkiyConfig.ghostRead = !SladkiyConfig.ghostRead;
                break;
            case ID_STORIES:
                SladkiyConfig.ghostStories = !SladkiyConfig.ghostStories;
                break;
            case ID_DELETED:
                SladkiyConfig.keepDeleted = !SladkiyConfig.keepDeleted;
                break;
            case ID_FADED:
                SladkiyConfig.deletedFaded = !SladkiyConfig.deletedFaded;
                break;
            case ID_EDITS:
                SladkiyConfig.keepEdits = !SladkiyConfig.keepEdits;
                break;
            case ID_IDS:
                SladkiyConfig.showIds = !SladkiyConfig.showIds;
                break;
            case ID_CLEAR_DELETED:
                SladkiyConfig.clearDeleted();
                SladkiyEdits.clear();
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Сохранённое очищено").show();
                break;
            case ID_ADS:
                SladkiyConfig.noAds = !SladkiyConfig.noAds;
                break;
            case ID_CANDY:
                SladkiyConfig.candyRain = !SladkiyConfig.candyRain;
                break;
            case ID_SNOW:
                SladkiyConfig.snow = !SladkiyConfig.snow;
                break;
            case ID_BLUR:
                LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, !LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR));
                break;
            case ID_GLASS:
                LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, !LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS));
                break;
            case ID_PLUGINS:
                presentFragment(new SladkiyPluginsActivity());
                return;
            case ID_RESTART:
                restartApp();
                return;
            case ID_STORE:
                presentFragment(new SladkiyStoreActivity());
                return;
            case ID_HIDDEN:
                presentFragment(new SladkiyHiddenActivity());
                return;
            case ID_ICON:
                presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC));
                return;
            case ID_FONT:
                showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                        .setTitle("Шрифт сообщений")
                        .setItems(SladkiyExtras.FONT_NAMES, (d, which) -> {
                            SladkiyExtras.setFont(which);
                            listView.adapter.update(true);
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Шрифт применится к новым и заново открытым чатам").show();
                        })
                        .create());
                return;
            case ID_SOUND:
                showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                        .setTitle("Звук уведомлений")
                        .setItems(SladkiyExtras.SOUND_NAMES, (d, which) -> {
                            SladkiyExtras.setSound(which);
                            SladkiyExtras.previewSound(which);
                            listView.adapter.update(true);
                        })
                        .create());
                return;
            default:
                return;
        }
        SladkiyConfig.save();
        listView.adapter.update(true);
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        LiteMode.savePreference();
        Theme.reloadWallpaper(true);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(false);
        }
    }

    private void restartApp() {
        SladkiyConfig.save();
        LiteMode.savePreference();
        android.app.Activity activity = getParentActivity();
        if (activity == null) return;
        android.content.Intent launch = activity.getPackageManager().getLaunchIntentForPackage(activity.getPackageName());
        if (launch == null) return;
        activity.startActivity(android.content.Intent.makeRestartActivityTask(launch.getComponent()));
        org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> Runtime.getRuntime().exit(0), 300);
    }

    private static int countEnabledPlugins() {
        int n = 0;
        for (SladkiyJs.Plugin p : SladkiyPlugins.list()) {
            if (SladkiyPlugins.isEnabled(p.id)) n++;
        }
        return n;
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

package org.telegram.ui;

import android.view.View;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.SladkiyConfig;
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
        items.add(UItem.asHeader("Плагины 🧩"));
        items.add(UItem.asButton(ID_PLUGINS, org.telegram.messenger.R.drawable.msg_addbot, "Плагины", String.valueOf(countEnabledPlugins())));
        items.add(UItem.asShadow("Плагины на Python: команды прямо в чате (.help, .calc, .zb, .tr) и свои плагины по ссылке."));

        items.add(UItem.asHeader("Режим призрака 👻"));
        items.add(UItem.asCheck(ID_GHOST_ALL, "Включить всё сразу").setChecked(SladkiyConfig.isGhostFull()));
        items.add(UItem.asCheck(ID_ONLINE, "Не показывать «в сети»").setChecked(SladkiyConfig.ghostOnline));
        items.add(UItem.asCheck(ID_TYPING, "Не показывать «печатает…»").setChecked(SladkiyConfig.ghostTyping));
        items.add(UItem.asCheck(ID_READ, "Не ставить «прочитано»").setChecked(SladkiyConfig.ghostRead));
        items.add(UItem.asCheck(ID_STORIES, "Смотреть истории незаметно").setChecked(SladkiyConfig.ghostStories));
        items.add(UItem.asShadow("Собеседники не увидят, что ты в сети, печатаешь или прочитал. Если ответишь в чате, Telegram всё равно отметит его прочитанным."));

        items.add(UItem.asHeader("Удалённые сообщения 🗑"));
        items.add(UItem.asCheck(ID_DELETED, "Сохранять удалённые").setChecked(SladkiyConfig.keepDeleted));
        items.add(UItem.asButton(ID_CLEAR_DELETED, "Забыть пометки", String.valueOf(SladkiyConfig.deletedCount())));
        items.add(UItem.asShadow("Если собеседник удалит сообщение, оно останется у тебя с пометкой «удалено». Работает для сообщений, которые уже успели загрузиться."));

        items.add(UItem.asHeader("Реклама 🚫"));
        items.add(UItem.asCheck(ID_ADS, "Убрать рекламу").setChecked(SladkiyConfig.noAds));
        items.add(UItem.asShadow("Скрывает рекламу в каналах и пункты Premium и Business в настройках."));

        items.add(UItem.asHeader("Эффекты ✨"));
        if (LiteMode.isBlurSupported()) {
            items.add(UItem.asCheck(ID_BLUR, "Размытие (стекло)").setChecked(LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)));
            items.add(UItem.asCheck(ID_GLASS, "Жидкое стекло").setChecked(LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)));
        }
        items.add(UItem.asCheck(ID_SNOW, "Снегопад").setChecked(SladkiyConfig.snow));
        items.add(UItem.asCheck(ID_CANDY, "Конфетный дождь").setChecked(SladkiyConfig.candyRain));
        items.add(UItem.asShadow("Размытие делает шапку, меню и панели полупрозрачными. Снег идёт в шапке и на фоне чатов. Конфетный дождь — когда в чате пишут 🍬 или 🍭. Конфетный дождь есть только в SladkiyGram."));

        items.add(UItem.asCenterShadow("SladkiyGram " + org.telegram.messenger.SladkiyJs.VERSION + "\nСоздатель: " + SladkiyConfig.CREATOR + " · " + SladkiyConfig.YEAR));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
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
            case ID_CLEAR_DELETED:
                SladkiyConfig.clearDeleted();
                BulletinFactory.of(this).createSimpleBulletin(org.telegram.messenger.R.raw.done, "Пометки очищены").show();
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
        org.telegram.ui.ActionBar.Theme.reloadWallpaper(true);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(false);
        }
    }

    private static int countEnabledPlugins() {
        int n = 0;
        for (org.telegram.messenger.SladkiyJs.Plugin p : org.telegram.messenger.SladkiyPlugins.list()) {
            if (org.telegram.messenger.SladkiyPlugins.isEnabled(p.id)) n++;
        }
        return n;
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

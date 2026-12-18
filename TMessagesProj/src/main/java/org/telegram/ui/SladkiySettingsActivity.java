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
    private static final int ID_PARTICLES = 23;
    private static final int ID_BUBBLE_ALPHA = 24;
    private static final int ID_RADIUS = 25;
    private static final int ID_BADGES = 26;
    private static final int ID_EXPORT = 27;
    private static final int ID_IMPORT = 28;
    private static final int REQ_IMPORT = 7731;
    private static final int ID_FREE_TRANSLATE = 29;
    private static final int ID_FREE_VOICE = 30;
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

        items.add(UItem.asHeader("Без Premium 💎"));
        items.add(UItem.asCheck(ID_FREE_TRANSLATE, "Перевод чатов в пузырях").setChecked(SladkiyConfig.freeTranslate));
        items.add(UItem.asCheck(ID_FREE_VOICE, "Расшифровка голосовых в текст").setChecked(SladkiyConfig.freeVoice));
        items.add(UItem.asShadow("Перевод: в чате на другом языке сверху появится «Перевести на русский», и сообщения переведутся прямо в пузырях. Перевод идёт на телефоне (модель языка ~30 МБ скачивается один раз), а если язык не поддерживается — через бесплатный онлайн-переводчик. Расшифровка: кнопка под голосовым, распознавание на телефоне; при первом нажатии скачается модель речи."));

        items.add(UItem.asHeader("Оформление чатов 💬"));
        items.add(UItem.asButton(ID_PARTICLES, R.drawable.msg_customize, "Живой фон", org.telegram.messenger.SladkiyParticles.NAMES[Math.max(0, Math.min(4, org.telegram.messenger.SladkiyParticles.kind()))]));
        items.add(UItem.asButton(ID_BUBBLE_ALPHA, R.drawable.msg_photo_settings, "Прозрачность пузырей", SladkiyExtras.BUBBLE_ALPHA_NAMES[Math.max(0, Math.min(4, SladkiyExtras.bubbleAlphaIndex()))]));
        items.add(UItem.asButton(ID_RADIUS, R.drawable.msg_photo_settings, "Скругление пузырей", SladkiyExtras.radiusName()));
        items.add(UItem.asCheck(ID_BADGES, "Значки 🍬 у пользователей SladkiyGram").setChecked(org.telegram.messenger.SladkiyBackup.badgesEnabled()));
        items.add(UItem.asShadow("Живой фон — плавающие конфеты, сердечки, звёзды или пузырьки за сообщениями. Значок 🍬 появляется у тебя и у тех, кто есть в списке пользователей SladkiyGram. Перевод сообщений — пункт «Перевести» в меню сообщения, он теперь включён сразу."));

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

        items.add(UItem.asHeader("Резервная копия 💾"));
        items.add(UItem.asButton(ID_EXPORT, R.drawable.msg_photo_settings, "Сохранить настройки в файл"));
        items.add(UItem.asButton(ID_IMPORT, R.drawable.msg_photo_settings, "Восстановить из файла"));
        items.add(UItem.asShadow("В файл попадают все настройки мода, темы, плагины и сохранённые удалённые/изменённые сообщения. Отправь его себе в «Избранное», а после переустановки восстанови."));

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
            case ID_FREE_TRANSLATE:
                SladkiyConfig.freeTranslate = !SladkiyConfig.freeTranslate;
                break;
            case ID_FREE_VOICE:
                SladkiyConfig.freeVoice = !SladkiyConfig.freeVoice;
                break;
            case ID_BADGES:
                org.telegram.messenger.SladkiyBackup.setBadgesEnabled(!org.telegram.messenger.SladkiyBackup.badgesEnabled());
                break;
            case ID_PARTICLES:
                showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                        .setTitle("Живой фон")
                        .setItems(org.telegram.messenger.SladkiyParticles.NAMES, (d, which) -> {
                            org.telegram.messenger.SladkiyParticles.setKind(which);
                            listView.adapter.update(true);
                        })
                        .create());
                return;
            case ID_BUBBLE_ALPHA:
                showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                        .setTitle("Прозрачность пузырей")
                        .setItems(SladkiyExtras.BUBBLE_ALPHA_NAMES, (d, which) -> {
                            SladkiyExtras.setBubbleAlpha(which);
                            listView.adapter.update(true);
                        })
                        .create());
                return;
            case ID_RADIUS:
                showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                        .setTitle("Скругление пузырей")
                        .setItems(SladkiyExtras.RADIUS_NAMES, (d, which) -> {
                            SladkiyExtras.setRadius(which);
                            listView.adapter.update(true);
                        })
                        .create());
                return;
            case ID_EXPORT:
                exportBackup();
                return;
            case ID_IMPORT: {
                android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                try {
                    startActivityForResult(intent, REQ_IMPORT);
                } catch (Exception e) {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не удалось открыть выбор файла").show();
                }
                return;
            }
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

    private void exportBackup() {
        java.io.File file = org.telegram.messenger.SladkiyBackup.export();
        if (file == null || getParentActivity() == null) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не удалось сохранить").show();
            return;
        }
        android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_SEND);
        intent.setType("application/json");
        try {
            intent.putExtra(android.content.Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(getParentActivity(), org.telegram.messenger.ApplicationLoader.getApplicationId() + ".provider", file));
            intent.setFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(android.content.Intent.createChooser(intent, "Сохранить копию SladkiyGram"), 500);
        } catch (Exception e) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не удалось поделиться файлом").show();
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode != REQ_IMPORT || resultCode != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
        String err = org.telegram.messenger.SladkiyBackup.restore(data.getData());
        if (err != null) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, err).show();
            return;
        }
        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Восстановлено! Перезапускаю…").show();
        org.telegram.messenger.AndroidUtilities.runOnUIThread(this::restartApp, 1200);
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

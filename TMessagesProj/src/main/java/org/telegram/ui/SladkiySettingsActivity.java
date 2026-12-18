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
import org.telegram.messenger.SladkiyCustom;
import org.telegram.messenger.SladkiyUpdater;
import org.telegram.messenger.Utilities;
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

    // ---- разделы ----
    private static final int PAGE_MAIN = 0, PAGE_LOOK = 1, PAGE_CHATS = 2, PAGE_ANIM = 3, PAGE_PRIVACY = 4,
            PAGE_DELETED = 5, PAGE_PREMIUM = 6, PAGE_PLUGINS = 7, PAGE_UPDATES = 8;
    private static final String[] PAGE_TITLES = {"SladkiyGram", "Внешний вид", "Чаты", "Анимации и эффекты",
            "Приватность", "Удалённые и изменённые", "Без Premium", "Плагины", "Обновления и копия"};
    private static final int ID_PAGE = 600;

    private static final int ID_HEADER_TITLE = 40;
    private static final int ID_LOGO_COLOR = 41;
    private static final int ID_TEXT_SIZE = 42;
    private static final int ID_TIME_SECONDS = 43;
    private static final int ID_INPUT_HINT = 44;
    private static final int ID_P_DENSITY = 45;
    private static final int ID_P_SPEED = 46;
    private static final int ID_MOTION_BLUR = 47;
    private static final int ID_ANIM_SPEED = 48;
    private static final int ID_ANIM_STYLE = 49;
    private static final int ID_DEL_ALPHA = 50;
    private static final int ID_DEL_LABEL = 51;
    private static final int ID_AUTO_UPDATE = 52;
    private static final int ID_CHECK_UPDATE = 53;
    private static final int ID_RESET_LOOK = 54;

    private final int page;

    public SladkiySettingsActivity() {
        this(PAGE_MAIN);
    }

    public SladkiySettingsActivity(int page) {
        this.page = page;
    }

    @Override
    public boolean onFragmentCreate() {
        SladkiyConfig.load();
        return super.onFragmentCreate();
    }

    @Override
    protected CharSequence getTitle() {
        return PAGE_TITLES[page];
    }

    private static String pick(String[] names, int i) {
        return names[Math.max(0, Math.min(names.length - 1, i))];
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        switch (page) {
            case PAGE_MAIN: {
                items.add(UItem.asHeader("Разделы"));
                items.add(UItem.asButton(ID_PAGE + PAGE_LOOK, R.drawable.msg_palette, "🎨 Внешний вид", "темы, шапка, шрифт"));
                items.add(UItem.asButton(ID_PAGE + PAGE_CHATS, R.drawable.msg_msgbubble3, "💬 Чаты", "пузыри, фон, время"));
                items.add(UItem.asButton(ID_PAGE + PAGE_ANIM, R.drawable.msg_emoji_activities, "✨ Анимации и эффекты", "размытие, снег"));
                items.add(UItem.asButton(ID_PAGE + PAGE_PRIVACY, R.drawable.msg_secret, "👻 Приватность", SladkiyConfig.isGhostFull() ? "призрак вкл" : "призрак, тайник"));
                items.add(UItem.asButton(ID_PAGE + PAGE_DELETED, R.drawable.msg_delete, "🗑 Удалённые и изменённые", SladkiyConfig.keepDeleted ? "сохраняются" : "выкл"));
                items.add(UItem.asButton(ID_PAGE + PAGE_PREMIUM, R.drawable.msg_language, "💎 Без Premium", "перевод, голосовые"));
                items.add(UItem.asButton(ID_PAGE + PAGE_PLUGINS, R.drawable.msg_addbot, "🧩 Плагины", String.valueOf(countEnabledPlugins())));
                items.add(UItem.asButton(ID_PAGE + PAGE_UPDATES, R.drawable.msg_download, "🔄 Обновления и копия", "сборка " + SladkiyUpdater.currentBuild()));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Быстро"));
                items.add(UItem.asCheck(ID_GHOST_ALL, "👻 Режим призрака").setChecked(SladkiyConfig.isGhostFull()));
                items.add(UItem.asCheck(ID_ADS, "🚫 Без рекламы").setChecked(SladkiyConfig.noAds));
                items.add(UItem.asCheck(ID_DELETED, "🗑 Сохранять удалённые").setChecked(SladkiyConfig.keepDeleted));
                items.add(UItem.asCenterShadow("SladkiyGram " + SladkiyJs.VERSION + " · сборка " + SladkiyUpdater.currentBuild() + "\nСоздатель: " + SladkiyConfig.CREATOR + " · " + SladkiyConfig.YEAR));
                break;
            }
            case PAGE_LOOK: {
                items.add(UItem.asHeader("Тема"));
                int current = SladkiyThemes.currentId();
                for (int i = 0; i < SladkiyThemes.ALL.length; i++) {
                    SladkiyThemes.Sweet st = SladkiyThemes.ALL[i];
                    items.add(UItem.asButton(ID_THEME + i, st.emoji + "  " + st.name, st.id == current ? "✓" : (st.dark ? "тёмная" : "светлая")));
                }
                items.add(UItem.asShadow("Нажми на тему — она включится с анимацией."));
                items.add(UItem.asHeader("Шапка"));
                items.add(UItem.asButton(ID_HEADER_TITLE, R.drawable.msg_edit, "Надпись", SladkiyCustom.headerTitle()));
                items.add(UItem.asButton(ID_LOGO_COLOR, R.drawable.msg_palette, "Цвет надписи", pick(SladkiyCustom.LOGO_COLOR_NAMES, SladkiyCustom.logoColor())));
                items.add(UItem.asShadow("Что написано сверху над списком чатов."));
                items.add(UItem.asHeader("Текст"));
                items.add(UItem.asButton(ID_TEXT_SIZE, R.drawable.msg_text_outlined, "Размер текста", pick(SladkiyCustom.TEXT_SIZE_NAMES, SladkiyCustom.textSizeIndex())));
                items.add(UItem.asButton(ID_FONT, R.drawable.msg_text_outlined, "Шрифт", SladkiyExtras.FONT_NAMES[SladkiyExtras.currentFont()]));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Иконка и звук"));
                items.add(UItem.asButton(ID_ICON, R.drawable.msg_customize, "Иконка приложения"));
                items.add(UItem.asButton(ID_SOUND, R.drawable.msg_unmute, "Звук уведомлений", SladkiyExtras.SOUND_NAMES[SladkiyExtras.currentSound()]));
                items.add(UItem.asShadow("Иконки — внизу экрана «Оформление»."));
                items.add(UItem.asButton(ID_RESET_LOOK, R.drawable.msg_retry, "Сбросить внешний вид"));
                items.add(UItem.asShadow(null));
                break;
            }
            case PAGE_CHATS: {
                items.add(UItem.asHeader("Пузыри сообщений"));
                items.add(UItem.asButton(ID_BUBBLE_ALPHA, R.drawable.msg_photo_settings, "Прозрачность", SladkiyExtras.BUBBLE_ALPHA_NAMES[Math.max(0, Math.min(4, SladkiyExtras.bubbleAlphaIndex()))]));
                items.add(UItem.asButton(ID_RADIUS, R.drawable.msg_photo_settings, "Скругление", SladkiyExtras.radiusName()));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Живой фон"));
                items.add(UItem.asButton(ID_PARTICLES, R.drawable.msg_customize, "Что летает", pick(org.telegram.messenger.SladkiyParticles.NAMES, org.telegram.messenger.SladkiyParticles.kind())));
                items.add(UItem.asButton(ID_P_DENSITY, R.drawable.msg_customize, "Сколько", pick(SladkiyCustom.DENSITY_NAMES, SladkiyCustom.densityIndex())));
                items.add(UItem.asButton(ID_P_SPEED, R.drawable.msg_customize, "Скорость", pick(SladkiyCustom.PSPEED_NAMES, SladkiyCustom.pspeedIndex())));
                items.add(UItem.asShadow("Конфеты, сердечки, звёзды или пузырьки плавают за сообщениями."));
                items.add(UItem.asHeader("Мелочи"));
                items.add(UItem.asCheck(ID_TIME_SECONDS, "Время с секундами").setChecked(SladkiyCustom.timeSeconds()));
                items.add(UItem.asButton(ID_INPUT_HINT, R.drawable.msg_edit, "Надпись в поле ввода", SladkiyCustom.inputHint("Сообщение")));
                items.add(UItem.asCheck(ID_BADGES, "Значки 🍬 у пользователей SladkiyGram").setChecked(org.telegram.messenger.SladkiyBackup.badgesEnabled()));
                items.add(UItem.asCheck(ID_IDS, "ID и год регистрации в профиле").setChecked(SladkiyConfig.showIds));
                items.add(UItem.asShadow("Команды в любом чате: .stats — статистика, .hide — спрятать чат."));
                break;
            }
            case PAGE_ANIM: {
                items.add(UItem.asHeader("Переходы между экранами"));
                items.add(UItem.asButton(ID_MOTION_BLUR, R.drawable.msg_photo_settings, "Размытие в движении", pick(org.telegram.messenger.SladkiyMotion.BLUR_NAMES, org.telegram.messenger.SladkiyMotion.blurIndex())));
                items.add(UItem.asButton(ID_ANIM_STYLE, R.drawable.msg_customize, "Стиль", pick(org.telegram.messenger.SladkiyMotion.STYLE_NAMES, org.telegram.messenger.SladkiyMotion.styleIndex())));
                items.add(UItem.asButton(ID_ANIM_SPEED, R.drawable.msg_customize, "Скорость", pick(org.telegram.messenger.SladkiyMotion.SPEED_NAMES, org.telegram.messenger.SladkiyMotion.speedIndex())));
                items.add(UItem.asShadow(android.os.Build.VERSION.SDK_INT >= 31
                        ? "Экран размывается, пока едет, и становится чётким в конце."
                        : "Размытие в движении работает на Android 12 и новее. Стиль и скорость — везде."));
                items.add(UItem.asHeader("Эффекты"));
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    items.add(UItem.asCheck(ID_BLUR, "Размытие (стекло)").setChecked(LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)));
                    items.add(UItem.asCheck(ID_GLASS, "Жидкое стекло").setChecked(LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)));
                }
                items.add(UItem.asCheck(ID_SNOW, "Снегопад").setChecked(SladkiyConfig.snow));
                items.add(UItem.asCheck(ID_CANDY, "Конфетный дождь от 🍬 и 🍭").setChecked(SladkiyConfig.candyRain));
                items.add(UItem.asButton(ID_RESTART, R.drawable.msg_retry, "Перезапустить и применить"));
                items.add(UItem.asShadow("Стекло включается после перезапуска."));
                break;
            }
            case PAGE_PRIVACY: {
                items.add(UItem.asHeader("Режим призрака"));
                items.add(UItem.asCheck(ID_GHOST_ALL, "Включить всё").setChecked(SladkiyConfig.isGhostFull()));
                items.add(UItem.asCheck(ID_ONLINE, "Не показывать «в сети»").setChecked(SladkiyConfig.ghostOnline));
                items.add(UItem.asCheck(ID_TYPING, "Не показывать «печатает…»").setChecked(SladkiyConfig.ghostTyping));
                items.add(UItem.asCheck(ID_READ, "Не ставить «прочитано»").setChecked(SladkiyConfig.ghostRead));
                items.add(UItem.asCheck(ID_STORIES, "Смотреть истории незаметно").setChecked(SladkiyConfig.ghostStories));
                items.add(UItem.asShadow("Если ответишь в чате, он всё равно станет прочитанным."));
                items.add(UItem.asHeader("Тайник"));
                items.add(UItem.asButton(ID_HIDDEN, R.drawable.msg_secret, "Скрытые чаты", SladkiyExtras.unlocked ? "открыт" : "🔒"));
                items.add(UItem.asShadow("Спрятать чат — напиши в нём .hide"));
                items.add(UItem.asCheck(ID_ADS, "Без рекламы и Premium-пунктов").setChecked(SladkiyConfig.noAds));
                items.add(UItem.asShadow(null));
                break;
            }
            case PAGE_DELETED: {
                items.add(UItem.asHeader("Удалённые"));
                items.add(UItem.asCheck(ID_DELETED, "Сохранять удалённые").setChecked(SladkiyConfig.keepDeleted));
                items.add(UItem.asCheck(ID_FADED, "Делать прозрачными").setChecked(SladkiyConfig.deletedFaded));
                items.add(UItem.asButton(ID_DEL_ALPHA, R.drawable.msg_photo_settings, "Насколько прозрачные", pick(SladkiyCustom.DELETED_ALPHA_NAMES, SladkiyCustom.deletedAlphaIndex())));
                items.add(UItem.asButton(ID_DEL_LABEL, R.drawable.msg_edit, "Пометка", pick(SladkiyCustom.DELETED_LABEL_NAMES, SladkiyCustom.deletedLabelIndex())));
                items.add(UItem.asShadow("Удалённое сообщение остаётся в чате, становится полупрозрачным, а рядом со временем видно «удалено»."));
                items.add(UItem.asHeader("Изменённые"));
                items.add(UItem.asCheck(ID_EDITS, "Показывать, что было до правки").setChecked(SladkiyConfig.keepEdits));
                items.add(UItem.asShadow("Старый текст виден мелко под сообщением."));
                items.add(UItem.asButton(ID_CLEAR_DELETED, R.drawable.msg_delete, "Забыть сохранённое", String.valueOf(SladkiyConfig.deletedCount() + SladkiyEdits.count())));
                items.add(UItem.asShadow("Работает для сообщений, которые SladkiyGram успел увидеть."));
                break;
            }
            case PAGE_PREMIUM: {
                items.add(UItem.asHeader("Бесплатно"));
                items.add(UItem.asCheck(ID_FREE_TRANSLATE, "Перевод чатов").setChecked(SladkiyConfig.freeTranslate));
                items.add(UItem.asCheck(ID_FREE_VOICE, "Голосовые в текст").setChecked(SladkiyConfig.freeVoice));
                items.add(UItem.asShadow("Перевод: сверху в чате на другом языке появится «Перевести». Голосовые: кнопка под сообщением. Модели скачиваются один раз."));
                break;
            }
            case PAGE_PLUGINS: {
                items.add(UItem.asHeader("Плагины"));
                items.add(UItem.asButton(ID_PLUGINS, R.drawable.msg_addbot, "Мои плагины", String.valueOf(countEnabledPlugins())));
                items.add(UItem.asButton(ID_STORE, R.drawable.msg_add, "Магазин плагинов"));
                items.add(UItem.asShadow("Поставить плагин из чата — просто нажми на файл .py или .plugin: SladkiyGram проверит его и предложит установить. Плагины exteraGram (.plugin) работают, если меняют отправляемые сообщения или добавляют пункты в меню."));
                break;
            }
            case PAGE_UPDATES: {
                items.add(UItem.asHeader("Обновления"));
                items.add(UItem.asCheck(ID_AUTO_UPDATE, "Сообщать о новых версиях").setChecked(SladkiyUpdater.enabled()));
                items.add(UItem.asButton(ID_CHECK_UPDATE, R.drawable.msg_download, "Проверить сейчас", "сборка " + SladkiyUpdater.currentBuild()));
                items.add(UItem.asShadow("Когда выйдет новая версия, появится окно «Обновить / Позже». «Обновить» скачает и поставит её поверх — чаты и настройки останутся."));
                items.add(UItem.asHeader("Резервная копия"));
                items.add(UItem.asButton(ID_EXPORT, R.drawable.msg_photo_settings, "Сохранить в файл"));
                items.add(UItem.asButton(ID_IMPORT, R.drawable.msg_photo_settings, "Восстановить из файла"));
                items.add(UItem.asShadow("Настройки, темы и плагины. Отправь файл себе в «Избранное»."));
                break;
            }
        }
    }

    private void choose(String title, String[] names, Utilities.Callback<Integer> cb) {
        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                .setTitle(title)
                .setItems(names, (d, which) -> {
                    cb.run(which);
                    listView.adapter.update(true);
                })
                .create());
    }

    private void askText(String title, String current, String hint, Utilities.Callback<String> cb) {
        android.content.Context ctx = getParentActivity();
        if (ctx == null) return;
        org.telegram.ui.Components.EditTextBoldCursor edit = new org.telegram.ui.Components.EditTextBoldCursor(ctx);
        edit.setText(current);
        edit.setHint(hint);
        edit.setSingleLine(true);
        edit.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 18);
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setHintTextColor(Theme.getColor(Theme.key_dialogTextGray3));
        edit.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setBackground(null);
        edit.setLineColors(Theme.getColor(Theme.key_dialogInputField), Theme.getColor(Theme.key_dialogInputFieldActivated), Theme.getColor(Theme.key_text_RedBold));
        edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        android.widget.FrameLayout box = new android.widget.FrameLayout(ctx);
        box.addView(edit, org.telegram.ui.Components.LayoutHelper.createFrame(-1, 40, 0, 24, 6, 24, 0));
        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(ctx)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("Готово", (d, w) -> {
                    cb.run(edit.getText().toString().trim());
                    listView.adapter.update(true);
                })
                .setNeutralButton("Как было", (d, w) -> {
                    cb.run("");
                    listView.adapter.update(true);
                })
                .setNegativeButton("Отмена", null)
                .create());
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_THEME && item.id - ID_THEME < SladkiyThemes.ALL.length) {
            SladkiyThemes.apply(SladkiyThemes.ALL[item.id - ID_THEME], view);
            listView.adapter.update(true);
            return;
        }
        if (item.id > ID_PAGE && item.id <= ID_PAGE + PAGE_UPDATES) {
            presentFragment(new SladkiySettingsActivity(item.id - ID_PAGE));
            return;
        }
        switch (item.id) {
            case ID_HEADER_TITLE:
                askText("Надпись в шапке", SladkiyCustom.headerTitle(), "SladkiyGram", t -> {
                    SladkiyCustom.setString("headerTitle", t);
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Шапка обновится, когда вернёшься к чатам").show();
                });
                return;
            case ID_INPUT_HINT:
                askText("Надпись в поле ввода", SladkiyCustom.inputHint(""), "Сообщение", t -> SladkiyCustom.setString("inputHint", t));
                return;
            case ID_LOGO_COLOR:
                choose("Цвет надписи", SladkiyCustom.LOGO_COLOR_NAMES, w -> SladkiyCustom.setInt("logoColor", w));
                return;
            case ID_TEXT_SIZE:
                choose("Размер текста", SladkiyCustom.TEXT_SIZE_NAMES, SladkiyCustom::setTextSize);
                return;
            case ID_TIME_SECONDS:
                SladkiyCustom.setBool("timeSeconds", !SladkiyCustom.timeSeconds());
                listView.adapter.update(true);
                return;
            case ID_P_DENSITY:
                choose("Сколько частиц", SladkiyCustom.DENSITY_NAMES, w -> SladkiyCustom.setInt("pDensity", w));
                return;
            case ID_P_SPEED:
                choose("Скорость частиц", SladkiyCustom.PSPEED_NAMES, w -> SladkiyCustom.setInt("pSpeed", w));
                return;
            case ID_MOTION_BLUR:
                choose("Размытие в движении", org.telegram.messenger.SladkiyMotion.BLUR_NAMES, w -> org.telegram.messenger.SladkiyMotion.set("motionBlur", w));
                return;
            case ID_ANIM_STYLE:
                choose("Стиль перехода", org.telegram.messenger.SladkiyMotion.STYLE_NAMES, w -> org.telegram.messenger.SladkiyMotion.set("animStyle", w));
                return;
            case ID_ANIM_SPEED:
                choose("Скорость анимаций", org.telegram.messenger.SladkiyMotion.SPEED_NAMES, w -> org.telegram.messenger.SladkiyMotion.set("animSpeed", w));
                return;
            case ID_DEL_ALPHA:
                choose("Прозрачность удалённых", SladkiyCustom.DELETED_ALPHA_NAMES, w -> SladkiyCustom.setInt("deletedAlpha", w));
                return;
            case ID_DEL_LABEL:
                choose("Пометка удалённых", SladkiyCustom.DELETED_LABEL_NAMES, w -> SladkiyCustom.setInt("deletedLabel", w));
                return;
            case ID_AUTO_UPDATE:
                SladkiyUpdater.setEnabled(!SladkiyUpdater.enabled());
                listView.adapter.update(true);
                return;
            case ID_CHECK_UPDATE:
                SladkiyUpdater.check(true);
                return;
            case ID_RESET_LOOK:
                SladkiyCustom.setString("headerTitle", "");
                SladkiyCustom.setInt("logoColor", 1);
                SladkiyCustom.setString("inputHint", "");
                SladkiyExtras.setFont(0);
                SladkiyCustom.setTextSize(2);
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Внешний вид сброшен").show();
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

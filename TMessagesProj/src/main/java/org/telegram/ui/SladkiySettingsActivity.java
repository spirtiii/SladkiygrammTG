package org.telegram.ui;

import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyConfig;
import org.telegram.messenger.SladkiyDouble;
import org.telegram.messenger.SladkiyEdits;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiyHome;
import org.telegram.messenger.SladkiyPet;
import org.telegram.messenger.SladkiyExtras;
import org.telegram.messenger.SladkiyJs;
import org.telegram.messenger.SladkiyLight;
import org.telegram.messenger.SladkiyVpn;
import org.telegram.messenger.SladkiyCamera;
import org.telegram.messenger.SladkiyCaptions;
import org.telegram.messenger.SladkiyClean;
import org.telegram.messenger.SladkiyGuard;
import org.telegram.messenger.SladkiyChatTools;
import org.telegram.messenger.SladkiyDelivery;
import org.telegram.messenger.SladkiyMonet;
import org.telegram.messenger.SladkiySummary;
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

    // ---- разделы ----
    private static final int PAGE_MAIN = 0, PAGE_LOOK = 1, PAGE_CHATS = 2, PAGE_ANIM = 3, PAGE_PRIVACY = 4,
            PAGE_DELETED = 5, PAGE_PREMIUM = 6, PAGE_PLUGINS = 7, PAGE_UPDATES = 8,
            PAGE_SECURITY = 9, PAGE_MESSAGES = 10, PAGE_MEDIA = 11, PAGE_FUN = 12, PAGE_THEME_BUILDER = 13, PAGE_VOICE = 14,
            PAGE_SOUND = 15, PAGE_CAMERA = 16, PAGE_TEMPLATES = 17;
    private static final int PAGE_LAST = PAGE_TEMPLATES;
    private static final String[] PAGE_TITLES = {"SladkiyGram", "Внешний вид", "Чаты", "Анимации",
            "Приватность", "Удалённые и изменённые", "Без Premium", "Плагины", "Обновления и копия",
            "Защита", "Сообщения", "Медиа и профиль", "Весёлое", "Своя тема", "Войсченджер",
            "Звуки и уведомления", "Камера", "Шаблоны ответов"};
    private static final int ID_V_EFFECT = 150, ID_V_PREVIEW = 151, ID_V_CALLS = 152, ID_V_VOICE = 153, ID_V_ROUND = 154;

    // ---- новые функции (SladkiyFeatures) ----
    private static final int ID_F_PANIC = 100, ID_F_BLUR_RECENTS = 101, ID_F_IDLE_BLUR = 102, ID_F_CHAT_PIN = 103,
            ID_F_LOCKED_LIST = 104, ID_F_TEXT_STYLE = 105, ID_F_SWIPE_REPEAT = 106, ID_F_WARN_LONG = 107,
            ID_F_WARN_WRONG = 108, ID_F_CHAR_COUNTER = 109, ID_F_VOICE_3X = 110, ID_F_PHOTO_HQ = 111,
            ID_F_GIF_VIDEO = 112, ID_F_FIRST_MSG = 113, ID_F_COMMON_GROUPS = 114,
            ID_F_GLASS = 116,
            ID_F_WORD_FX = 120, ID_F_PET = 121, ID_F_PET_KIND = 122, ID_F_AVATAR = 123, ID_F_COMPACT = 124,
            ID_F_MSG_ANIM = 125, ID_F_FX_TEST = 126, ID_CT_DARK = 130, ID_CT_APPLY = 131, ID_CT_RESET = 132,
            ID_CT_COLOR = 140; // 140..144 — цвета
    private boolean needRestart;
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

    // звуки, камера, шаблоны; у списков id = начало + номер
    private static final int ID_DELIVERY = 200, ID_NOTIFICATIONS = 201, ID_MATERIAL = 202, ID_CAM_PHOTO = 203, ID_CAM_ROUND = 204,
            ID_DOUBLE_TAP = 205, ID_SUMMARY = 206, ID_SPLASH = 207, ID_TEMPLATE_ADD = 208,
            ID_ANIM_SET = 209, ID_SEND_FX = 210, ID_CASCADE = 211, ID_PRESS = 212, ID_SPINNER = 213, ID_GHOST_VOICE = 214,
            ID_ARCHIVE = 215, ID_CRASH = 216, ID_LIVE_BG = 217, ID_YEAR = 218, ID_VIBRATION = 219, ID_RULES = 220, ID_LOOK = 221, ID_FIND = 222,
            ID_HOME_ART = 223, ID_HOME_DECOR = 224, ID_CALL_PANEL = 225, ID_MUSIC = 226, ID_DOUBLE = 227, ID_CALL_SCENE = 228, ID_LIVE_TOUCH = 229, ID_T_ICONS = 230, ID_T_LOCK = 231, ID_T_VOICE = 232, ID_T_TYPING = 233, ID_T_PROFILE = 234,
            ID_PET_WALKS = 235, ID_BEAT = 236, ID_T_DELETE = 237, ID_T_WAVE = 238, ID_AMBIENT = 239, ID_AMBIENT_VOLUME = 240,
            ID_LIGHT = 241, ID_LIGHT_LEVEL = 242, ID_VPN = 243, ID_CAPTIONS = 244, ID_CAPTIONS_TR = 245, ID_SPEECH = 246, ID_GUARD = 247, ID_CLEAN = 248, ID_STRIP = 249;
    private static final int ID_SOUND_MODE = 700, ID_TONE = 710, ID_PACK = 730, ID_TEMPLATE = 800;

    private org.telegram.ui.Components.SladkiyCameraPicker cameraPicker;
    private org.telegram.ui.Components.SladkiyAnimPreview animPreview;
    private org.telegram.ui.Components.SladkiyThemePicker themePicker;
    private org.telegram.ui.Components.SladkiyHomePreview homePreview;
    private org.telegram.ui.Components.SladkiyPetPreview petPreview;

    // наборы анимаций: появление, при отправке, переход, скорость, размытие, каскад, нажатие, конфета вместо крутилки
    private static final String[] ANIM_SETS = {"Как в Telegram", "Спокойно", "Живо", "На максимум"};
    private static final int[][] ANIM_SET = {{0, 0, 0, 2, 0, 0, 0, 0}, {3, 0, 4, 1, 0, 1, 0, 1}, {2, 1, 3, 1, 1, 1, 1, 1}, {7, 1, 5, 1, 2, 1, 1, 1}};

    /** Тему выбрали, а иконка другая: предлагаем подходящую. */
    private void offerIcon() {
        LauncherIconController.LauncherIcon icon = LauncherIconController.ofTheme();
        if (icon == null || getParentActivity() == null || isFinishing() || LauncherIconController.isEnabled(icon)) return;
        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "У темы «" + icon.sgName() + "» есть своя иконка приложения", "Поставить", () -> {
            LauncherIconController.setIcon(icon);
            listView.adapter.update(true);
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, org.telegram.ui.Components.Bulletin.TYPE_APP_ICON, icon);
        }).show();
    }

    private static int[] animNow() {
        return new int[]{SladkiyFeatures.msgAnim(), org.telegram.messenger.SladkiyBurst.kind(), org.telegram.messenger.SladkiyMotion.styleIndex(),
                org.telegram.messenger.SladkiyMotion.speedIndex(), org.telegram.messenger.SladkiyMotion.blurIndex(),
                SladkiyFeatures.cascade() ? 1 : 0, SladkiyFeatures.pressBounce() ? 1 : 0, SladkiyFeatures.candySpinner() ? 1 : 0};
    }

    private static String animSetName() {
        int[] now = animNow();
        for (int i = 0; i < ANIM_SET.length; i++) {
            if (java.util.Arrays.equals(now, ANIM_SET[i])) return ANIM_SETS[i];
        }
        return "Свой";
    }

    private void applyAnimSet(int index) {
        int[] s = ANIM_SET[index];
        SladkiyFeatures.put(SladkiyFeatures.MSG_ANIM, s[0]);
        SladkiyFeatures.put(org.telegram.messenger.SladkiyBurst.KEY, s[1]);
        org.telegram.messenger.SladkiyMotion.set("animStyle", s[2]);
        org.telegram.messenger.SladkiyMotion.set("animSpeed", s[3]);
        org.telegram.messenger.SladkiyMotion.set("motionBlur", s[4]);
        SladkiyFeatures.put(SladkiyFeatures.CASCADE, s[5] == 1);
        SladkiyFeatures.put(SladkiyFeatures.PRESS, s[6] == 1);
        SladkiyFeatures.put(SladkiyFeatures.SPINNER, s[7] == 1);
        replayAnim();
    }

    private void replayAnim() {
        if (animPreview != null) animPreview.post(animPreview::replay);
    }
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

    private static String onOff(boolean on) {
        return on ? "вкл" : "выкл";
    }

    /** Кружок цвета для подписи. */
    private static CharSequence swatch(int color, String text) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("●  " + text);
        sb.setSpan(new android.text.style.ForegroundColorSpan(color), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private void restartHint(ArrayList<UItem> items) {
        if (needRestart) {
            items.add(UItem.asButton(ID_RESTART, R.drawable.msg_retry, "Перезапустить, чтобы применить").accent());
            items.add(UItem.asShadow(null));
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        switch (page) {
            case PAGE_MAIN: {
                items.add(UItem.asHeader("Быстро"));
                items.add(UItem.asCheck(ID_GHOST_ALL, "Режим призрака").setChecked(SladkiyConfig.isGhostFull()));
                items.add(UItem.asCheck(ID_ADS, "Без рекламы").setChecked(SladkiyConfig.noAds));
                items.add(UItem.asCheck(ID_DELETED, "Сохранять удалённые").setChecked(SladkiyConfig.keepDeleted));
                items.add(UItem.asCheck(ID_LIGHT, "Лёгкий режим").setChecked(SladkiyLight.byHand()));
                items.add(UItem.asButton(ID_VPN, R.drawable.outline_shield_plain_24, "VPN", SladkiyVpn.has() ? SladkiyVpn.active() ? SladkiyVpn.serverName() : "выключен" : "нужен ключ"));
                items.add(UItem.asShadow(SladkiyLight.byBattery() ? "Батарея садится, лёгкий режим включился сам. Порог можно поменять в «Анимациях»." : null));
                items.add(UItem.asHeader("Оформление"));
                items.add(UItem.asButton(ID_PAGE + PAGE_LOOK, R.drawable.msg_palette, "Внешний вид", SladkiyThemes.currentName()));
                items.add(UItem.asButton(ID_PAGE + PAGE_CHATS, R.drawable.msg_msgbubble3, "Чаты", "пузыри, фон, время"));
                items.add(UItem.asButton(ID_PAGE + PAGE_ANIM, R.drawable.msg_emoji_activities, "Анимации", animSetName()));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Переписка"));
                items.add(UItem.asButton(ID_YEAR, R.drawable.msg_stats, "Итоги года", "открытка за " + org.telegram.messenger.SladkiyYear.year()));
                items.add(UItem.asButton(ID_PAGE + PAGE_MESSAGES, R.drawable.msg_edit, "Сообщения", SladkiyFeatures.textStyle() == 0 ? "шаблоны, жесты" : "стиль включён"));
                items.add(UItem.asButton(ID_PAGE + PAGE_FUN, R.drawable.msg_reactions2, "Весёлое", SladkiyFeatures.pet() ? "питомец с тобой" : "эффекты, питомец"));
                items.add(UItem.asButton(ID_PAGE + PAGE_PREMIUM, R.drawable.msg_translate, "Без Premium", "перевод, субтитры"));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Звук и камера"));
                items.add(UItem.asButton(ID_PAGE + PAGE_SOUND, R.drawable.msg_notifications, "Звуки и уведомления", SladkiyExtras.soundMode() == 2
                        ? SladkiyExtras.TONE_NAMES[SladkiyExtras.tone()] : SladkiyExtras.MODES[SladkiyExtras.soundMode()]));
                items.add(UItem.asButton(ID_LOOK, R.drawable.msg_edit, "Собери свой Telegram", "кнопки и меню"));
                items.add(UItem.asButton(ID_MUSIC, R.drawable.msg_filled_data_music, "Музыка", "вся из чатов"));
                items.add(UItem.asButton(ID_FIND, R.drawable.msg_search, "Найди мне", "поиск по смыслу"));
                boolean second = SladkiyDouble.second(); // двойное дно: там, где видны названия чатов или сама защита, ничего не показываем
                if (!second) {
                    items.add(UItem.asButton(ID_RULES, R.drawable.msg_customize, "Правила", "если → то"));
                    items.add(UItem.asButton(ID_VIBRATION, R.drawable.msg_noise_on, "Вибрация", "свой ритм на всё"));
                }
                items.add(UItem.asButton(ID_PAGE + PAGE_CAMERA, R.drawable.msg_camera, "Камера", cameraSummary()));
                items.add(UItem.asButton(ID_PAGE + PAGE_VOICE, R.drawable.msg_voicechat, "Войсченджер", pick(org.telegram.messenger.SladkiyVoice.NAMES, org.telegram.messenger.SladkiyVoice.effect())));
                items.add(UItem.asButton(ID_PAGE + PAGE_MEDIA, R.drawable.msg_gallery, "Медиа и профиль", "голосовые до " + (SladkiyFeatures.voice3x() ? "3x" : "2x")));
                items.add(UItem.asShadow(null));
                if (!second) {
                    items.add(UItem.asHeader("Безопасность"));
                    items.add(UItem.asButton(ID_PAGE + PAGE_SECURITY, R.drawable.msg_secret, "Защита", SladkiyFeatures.panic() ? "паника вкл" : "PIN, размытие"));
                    items.add(UItem.asButton(ID_PAGE + PAGE_PRIVACY, R.drawable.msg_stories_stealth, "Приватность", SladkiyConfig.isGhostFull() ? "призрак вкл" : "призрак, тайник"));
                    items.add(UItem.asButton(ID_PAGE + PAGE_DELETED, R.drawable.msg_delete, "Удалённые и изменённые", SladkiyConfig.keepDeleted ? "сохраняются" : "выкл"));
                    items.add(UItem.asShadow(null));
                }
                items.add(UItem.asHeader("Ещё"));
                int plugins = SladkiyPlugins.enabledCount();
                items.add(UItem.asButton(ID_PAGE + PAGE_PLUGINS, R.drawable.msg_addbot, "Плагины", org.telegram.messenger.SladkiyPluginGuard.active() ? "безопасный режим" : plugins == 0 ? "нет включённых" : "включено: " + plugins));
                if (!second) items.add(UItem.asButton(ID_PAGE + PAGE_UPDATES, R.drawable.msg_download, "Обновления и копия", "сборка " + SladkiyUpdater.currentBuild()));
                items.add(UItem.asCenterShadow("SladkiyGram " + SladkiyJs.VERSION + " · сборка " + SladkiyUpdater.currentBuild() + "\nСоздатель: " + SladkiyConfig.CREATOR + " · " + SladkiyConfig.YEAR));
                break;
            }
            case PAGE_SOUND: {
                int mode = SladkiyExtras.soundMode();
                items.add(UItem.asHeader("Какие звуки"));
                for (int i = SladkiyExtras.MODES.length - 1; i >= 0; i--) {
                    items.add(UItem.asRadio(ID_SOUND_MODE + i, SladkiyExtras.MODES[i]).setChecked(i == mode));
                }
                items.add(UItem.asShadow("Свой звук отдельного чата из настроек Telegram остаётся важнее."));
                if (mode == 2) {
                    items.add(UItem.asHeader("Уведомление"));
                    for (int i = 0; i < SladkiyExtras.TONE_NAMES.length; i++) {
                        items.add(UItem.asRadio(ID_TONE + i, SladkiyExtras.TONE_NAMES[i]).setChecked(i == SladkiyExtras.tone()));
                    }
                    items.add(UItem.asShadow(null));
                    items.add(UItem.asHeader("В открытом чате"));
                    for (int i = 0; i < SladkiyExtras.PACK_NAMES.length; i++) {
                        items.add(UItem.asRadio(ID_PACK + i, SladkiyExtras.PACK_NAMES[i]).setChecked(i == SladkiyExtras.chatPack()));
                    }
                    items.add(UItem.asShadow("Нажми, чтобы выбрать и послушать: сначала отправка, потом ответ."));
                }
                items.add(UItem.asHeader("Доставка"));
                items.add(UItem.asCheck(ID_DELIVERY, "Держать связь в фоне").setChecked(SladkiyDelivery.enabled()));
                items.add(UItem.asButton(ID_NOTIFICATIONS, R.drawable.msg_notifications, "Уведомления Android"));
                items.add(UItem.asShadow("Включи, если сообщения приходят с опозданием. В шторке появится тихое уведомление, батарея может тратиться быстрее.\n\nЗвуки: akx/Notifications и UISFX, свободные лицензии CC0 и CC BY."));
                break;
            }
            case PAGE_CAMERA: {
                items.add(UItem.asHeader("Фильтр и маска"));
                if (cameraPicker == null) {
                    cameraPicker = new org.telegram.ui.Components.SladkiyCameraPicker(getContext());
                    cameraPicker.embed();
                }
                items.add(UItem.asCustom(cameraPicker, 174));
                items.add(UItem.asShadow("То же самое есть в самой камере: кнопка с маской. Маска сама находит лицо и следует за ним."));
                items.add(UItem.asHeader("Где работает"));
                items.add(UItem.asCheck(ID_CAM_PHOTO, "Фото и видео из вложений").setChecked(SladkiyCamera.forPhoto()));
                items.add(UItem.asCheck(ID_CAM_ROUND, "Кружки").setChecked(SladkiyCamera.forRound()));
                items.add(UItem.asShadow(null));
                break;
            }
            case PAGE_TEMPLATES: {
                items.add(UItem.asHeader("Готовые ответы"));
                ArrayList<String> templates = SladkiyChatTools.templates();
                for (int i = 0; i < templates.size(); i++) {
                    items.add(UItem.asButton(ID_TEMPLATE + i, SladkiyChatTools.shorten(templates.get(i))));
                }
                items.add(UItem.asButton(ID_TEMPLATE_ADD, R.drawable.msg_add, "Новый шаблон").accent());
                items.add(UItem.asShadow("В чате: ⋮ → SladkiyGram → «Шаблоны ответов». Текст встанет в поле ввода, отправишь сам."));
                break;
            }
            case PAGE_SECURITY: {
                items.add(UItem.asHeader("Вход"));
                items.add(UItem.asButton(ID_DOUBLE, R.drawable.msg_permissions, "Двойное дно", SladkiyDouble.ready() ? "включено" : "второй код"));
                items.add(UItem.asShadow("По второму коду открываются только выбранные чаты, об остальных никто не узнает."));
                items.add(UItem.asHeader("Антимошенник"));
                items.add(UItem.asCheck(ID_GUARD, "Предупреждать об обмане").setChecked(SladkiyGuard.enabled()));
                items.add(UItem.asShadow("Поддельные ссылки, программы от незнакомых, двойники твоих контактов и код входа, который у тебя выпрашивают. Всё проверяется на телефоне, решаешь всегда ты."));
                items.add(UItem.asHeader("Чистое фото"));
                items.add(UItem.asCheck(ID_CLEAN, "Кнопка «Закрыть личное» перед отправкой").setChecked(SladkiyClean.button()));
                items.add(UItem.asCheck(ID_STRIP, "Убирать место съёмки из файлов").setChecked(SladkiyClean.strips()));
                items.add(UItem.asShadow("Открой фото перед отправкой и нажми на каплю: лица, карты, документы, пароли и QR закроются размытием. Из фото, которые отправляешь файлом (JPEG, PNG, WebP), уходят место, имя владельца и номер камеры."));
                items.add(UItem.asHeader("Паника"));
                items.add(UItem.asCheck(ID_F_PANIC, "Три нажатия громкости").setChecked(SladkiyFeatures.panic()));
                items.add(UItem.asShadow("Быстро нажми кнопку громкости три раза: скрытые чаты закроются, а приложение свернётся и уйдёт из недавних."));
                items.add(UItem.asHeader("Размытие"));
                items.add(UItem.asCheck(ID_F_BLUR_RECENTS, "В списке недавних приложений").setChecked(SladkiyFeatures.blurRecents()));
                items.add(UItem.asButton(ID_F_IDLE_BLUR, R.drawable.msg_photo_settings, "Если долго не трогать", pick(SladkiyFeatures.IDLE_NAMES, SladkiyFeatures.idleBlurIndex())));
                items.add(UItem.asShadow("Экран размывается, когда приложение свёрнуто или ты отошёл. Коснись, чтобы вернуть."));
                items.add(UItem.asHeader("PIN на чат"));
                items.add(UItem.asCheck(ID_F_CHAT_PIN, "«PIN на этот чат» в меню чата").setChecked(SladkiyFeatures.chatPinEnabled()));
                int locked = SladkiyFeatures.lockedChats(currentAccount).size();
                items.add(UItem.asButton(ID_F_LOCKED_LIST, R.drawable.msg_secret, "Чаты с PIN", locked == 0 ? "нет" : String.valueOf(locked)));
                items.add(UItem.asShadow("Открой чат, нажми ⋮ → SladkiyGram → «PIN на этот чат». PIN спросят при каждом входе."));
                break;
            }
            case PAGE_MESSAGES: {
                items.add(UItem.asHeader("Быстрые действия"));
                items.add(UItem.asButton(ID_PAGE + PAGE_TEMPLATES, R.drawable.menu_quickreply, "Шаблоны ответов", String.valueOf(SladkiyChatTools.templates().size())));
                items.add(UItem.asButton(ID_DOUBLE_TAP, R.drawable.msg_reactions2, "Двойной тап", SladkiyChatTools.TAP_NAMES[SladkiyChatTools.doubleTap()]));
                items.add(UItem.asCheck(ID_F_SWIPE_REPEAT, "Свайп влево повторяет сообщение").setChecked(SladkiyFeatures.swipeRepeat()));
                items.add(UItem.asCheck(ID_SUMMARY, "Пункт «Кратко» у голосовых и длинных текстов").setChecked(SladkiySummary.enabled()));
                items.add(UItem.asShadow("Повтор свайпом отправляет сообщение ещё раз без автора вместо ответа. Пересказ считается на телефоне и никуда не уходит."));
                items.add(UItem.asHeader("Стиль текста"));
                items.add(UItem.asButton(ID_F_TEXT_STYLE, R.drawable.msg_photo_text_framed, "Стиль", pick(SladkiyFeatures.STYLE_NAMES, SladkiyFeatures.textStyle())));
                items.add(UItem.asShadow("Применяется к каждому отправленному тексту без форматирования. Команды и ссылки не трогает. Быстро сменить: ⋮ в чате → SladkiyGram."));
                items.add(UItem.asHeader("Перед отправкой"));
                items.add(UItem.asButton(ID_F_WARN_LONG, R.drawable.msg_limit_chats, "Длинное сообщение", pick(SladkiyFeatures.LONG_NAMES, SladkiyFeatures.warnLongIndex())));
                items.add(UItem.asCheck(ID_F_WARN_WRONG, "Спрашивать в каналах и больших группах").setChecked(SladkiyFeatures.warnWrong()));
                items.add(UItem.asCheck(ID_F_CHAR_COUNTER, "Счётчик символов в поле ввода").setChecked(SladkiyFeatures.charCounter()));
                items.add(UItem.asShadow("Проверка ловит сообщения в канал, в группу от 50 человек и в чат, где больше месяца было тихо."));
                break;
            }
            case PAGE_MEDIA: {
                items.add(UItem.asHeader("Медиа"));
                items.add(UItem.asCheck(ID_F_VOICE_3X, "Голосовые и музыка до 3x").setChecked(SladkiyFeatures.voice3x()));
                items.add(UItem.asCheck(ID_F_PHOTO_HQ, "Фото без сжатия по умолчанию").setChecked(SladkiyFeatures.photoHq()));
                items.add(UItem.asCheck(ID_F_GIF_VIDEO, "Сохранять GIF в галерею как видео").setChecked(SladkiyFeatures.gifVideo()));
                items.add(UItem.asShadow("Скорость меняется нажатием на кнопку скорости в плеере. GIF сохраняется из меню сообщения."));
                items.add(UItem.asHeader("Профиль"));
                items.add(UItem.asCheck(ID_F_FIRST_MSG, "Дата первого сообщения").setChecked(SladkiyFeatures.firstMsg()));
                items.add(UItem.asCheck(ID_F_COMMON_GROUPS, "Кнопка «Найти общие группы»").setChecked(SladkiyFeatures.commonGroups()));
                items.add(UItem.asShadow("Нажми на дату — откроется самое первое сообщение."));
                break;
            }
            case PAGE_FUN: {
                items.add(UItem.asHeader("Эффекты на слова"));
                items.add(UItem.asCheck(ID_F_WORD_FX, "Включить").setChecked(SladkiyFeatures.wordFx()));
                items.add(UItem.asButton(ID_F_FX_TEST, R.drawable.msg_reactions2, "Посмотреть"));
                items.add(UItem.asShadow("«С днём рождения» — салют, «люблю» — сердечки, «поздравляю» — конфетти, «снег» — снегопад."));
                items.add(UItem.asHeader("Питомец"));
                items.add(UItem.asCheck(ID_F_PET, "Питомец в списке чатов").setChecked(SladkiyFeatures.pet()));
                if (SladkiyFeatures.pet()) {
                    if (petPreview == null) petPreview = new org.telegram.ui.Components.SladkiyPetPreview(getContext());
                    items.add(UItem.asCustom(petPreview, org.telegram.ui.Components.SladkiyPetPreview.HEIGHT));
                    items.add(UItem.asButton(ID_F_PET_KIND, R.drawable.msg_emoji_cat, "Кто", pick(SladkiyPet.names(), SladkiyPet.kind())));
                    items.add(UItem.asCheck(ID_PET_WALKS, "Гуляет по экрану").setChecked(SladkiyFeatures.petWalks()));
                }
                items.add(UItem.asShadow("У каждой темы свой питомец: рыбка в «Океане», привидение в «Хэллоуине», лисёнок в «Осеннем лесу». Он радуется новым сообщениям и засыпает, если долго скучает. Погладь его."));
                break;
            }
            case PAGE_VOICE: {
                items.add(UItem.asHeader("Голос"));
                items.add(UItem.asButton(ID_V_EFFECT, R.drawable.msg_voicechat, "Эффект", pick(org.telegram.messenger.SladkiyVoice.NAMES, org.telegram.messenger.SladkiyVoice.effect())));
                items.add(UItem.asButton(ID_V_PREVIEW, R.drawable.msg_voice_unmuted, "Послушать себя", "3 секунды"));
                items.add(UItem.asShadow("Нажми «Послушать себя», скажи что-нибудь — и услышишь, как тебя слышат другие."));
                items.add(UItem.asHeader("Где менять голос"));
                items.add(UItem.asCheck(ID_V_CALLS, "В звонках").setChecked(org.telegram.messenger.SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoice.IN_CALLS, true)));
                items.add(UItem.asCheck(ID_CALL_PANEL, "Конфета на экране звонка").setChecked(org.telegram.messenger.SladkiyCall.enabled()));
                items.add(UItem.asCheck(ID_V_VOICE, "В голосовых").setChecked(org.telegram.messenger.SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoice.IN_VOICE, true)));
                items.add(UItem.asCheck(ID_V_ROUND, "В кружках").setChecked(org.telegram.messenger.SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoice.IN_ROUND, true)));
                items.add(UItem.asShadow("Голос меняется сразу, пока говоришь. В звонке эффект включится со следующего звонка. Быстро сменить: ⋮ в чате → SladkiyGram."));
                break;
            }
            case PAGE_THEME_BUILDER: {
                boolean dark = SladkiyFeatures.customThemeDark();
                items.add(UItem.asHeader("Основа"));
                items.add(UItem.asCheck(ID_CT_DARK, "Тёмная").setChecked(dark));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Цвета"));
                for (int i = 0; i < SladkiyFeatures.COLOR_TITLES.length; i++) {
                    int c = SladkiyFeatures.customColor(i, dark);
                    items.add(UItem.asButton(ID_CT_COLOR + i, swatch(c, SladkiyFeatures.COLOR_TITLES[i]), String.format("#%06X", c & 0xFFFFFF)));
                }
                items.add(UItem.asShadow("Для светлой и тёмной основы цвета хранятся отдельно."));
                items.add(UItem.asButton(ID_CT_APPLY, R.drawable.msg_theme, "Применить тему").accent());
                items.add(UItem.asButton(ID_CT_RESET, R.drawable.msg_retry, "Вернуть цвета по умолчанию"));
                items.add(UItem.asShadow(null));
                break;
            }
            case PAGE_LOOK: {
                items.add(UItem.asHeader("Тема"));
                if (themePicker == null) {
                    themePicker = new org.telegram.ui.Components.SladkiyThemePicker(getContext());
                    themePicker.setOnPick(() -> {
                        listView.adapter.update(true);
                        AndroidUtilities.runOnUIThread(this::offerIcon, 700); // дать теме раскрыться
                    });
                }
                themePicker.refresh();
                items.add(UItem.asCustom(themePicker, org.telegram.ui.Components.SladkiyThemePicker.HEIGHT));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Живые обои и украшения"));
                boolean sweet = org.telegram.messenger.SladkiyThemes.hasArt();
                if (sweet) {
                    if (homePreview == null) homePreview = new org.telegram.ui.Components.SladkiyHomePreview(getContext());
                    items.add(UItem.asCustom(homePreview, org.telegram.ui.Components.SladkiyHomePreview.HEIGHT));
                }
                items.add(UItem.asButton(ID_HOME_ART, R.drawable.msg_photos, "Обои на главном экране", SladkiyHome.ART_NAMES[SladkiyHome.art()]));
                items.add(UItem.asButton(ID_HOME_DECOR, R.drawable.msg_sticker, "Украшения у чатов", SladkiyHome.DECOR_NAMES[SladkiyHome.decor()]));
                items.add(UItem.asCheck(ID_LIVE_BG, "Живые обои в чатах").setChecked(SladkiyFeatures.bool(org.telegram.messenger.SladkiyLive.KEY, true)));
                items.add(UItem.asCheck(ID_LIVE_TOUCH, "Обои отвечают на касание и наклон").setChecked(org.telegram.messenger.SladkiyLive.answers()));
                items.add(UItem.asCheck(ID_BEAT, "Обои двигаются под музыку").setChecked(SladkiyFeatures.bool(org.telegram.messenger.SladkiyBeat.KEY, true)));
                items.add(UItem.asShadow(sweet ? "У каждой темы своё: шоколадки, облака, мандарины. В режиме энергосбережения обои замирают сами."
                        : "Обои и украшения есть у сладких тем. Выбери одну из них выше, и они появятся."));
                items.add(UItem.asHeader("В цвет темы"));
                items.add(UItem.asCheck(ID_T_ICONS, "Значки и кнопки").setChecked(SladkiyFeatures.bool(org.telegram.messenger.SladkiyIcons.KEY, true)));
                items.add(UItem.asCheck(ID_T_LOCK, "Экран блокировки").setChecked(org.telegram.messenger.SladkiyLock.enabled()));
                items.add(UItem.asCheck(ID_CALL_SCENE, "Экран звонка").setChecked(org.telegram.messenger.SladkiyCallScene.enabled()));
                items.add(UItem.asCheck(ID_T_PROFILE, "Шапка профиля").setChecked(org.telegram.messenger.SladkiyProfileArt.enabled()));
                items.add(UItem.asCheck(ID_T_VOICE, "Запись голосового").setChecked(SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoiceWaves.KEY, true)));
                items.add(UItem.asCheck(ID_T_TYPING, "«Печатает…»").setChecked(SladkiyFeatures.bool(org.telegram.messenger.SladkiyIcons.KEY_TYPING, true)));
                items.add(UItem.asCheck(ID_T_WAVE, "Полоска голосовых").setChecked(SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoiceFill.KEY, true)));
                items.add(UItem.asCheck(ID_T_DELETE, "Удаление сообщений").setChecked(SladkiyFeatures.bool(org.telegram.messenger.SladkiyScatter.KEY, true)));
                items.add(UItem.asShadow("Работает со сладкими темами. Всё это видно только тебе, у собеседников ничего не меняется."));
                items.add(UItem.asHeader("Звуки темы"));
                items.add(UItem.asCheck(ID_AMBIENT, "Тихий фон в чате").setChecked(org.telegram.messenger.SladkiyAmbient.enabled()));
                if (org.telegram.messenger.SladkiyAmbient.enabled()) {
                    items.add(UItem.asButton(ID_AMBIENT_VOLUME, R.drawable.msg_unmute, "Громкость", org.telegram.messenger.SladkiyAmbient.VOLUME_NAMES[org.telegram.messenger.SladkiyAmbient.volume()]));
                }
                items.add(UItem.asShadow("Дождь, волны, костёр или шорох листьев, у каждой темы своё. Замолкает, когда играет музыка, голосовое или идёт звонок."));
                if (SladkiyMonet.supported()) {
                    items.add(UItem.asButton(ID_MATERIAL, R.drawable.msg_photo_settings, "Material You", SladkiyMonet.active() ? "включена" : "цвета обоев"));
                }
                items.add(UItem.asButton(ID_PAGE + PAGE_THEME_BUILDER, R.drawable.msg_palette, "Собрать свою тему", "пузыри, фон, шапка"));
                items.add(UItem.asShadow("Material You берёт цвета обоев и меняется вместе с ними, а светлый или тёмный режим повторяет за телефоном."));
                items.add(UItem.asHeader("Интерфейс"));
                items.add(UItem.asButton(ID_F_AVATAR, R.drawable.msg_customize, "Форма аватарок", pick(SladkiyFeatures.SHAPE_NAMES, SladkiyFeatures.avatarShape())));
                items.add(UItem.asCheck(ID_F_COMPACT, "Компактный список чатов").setChecked(SladkiyFeatures.compact()));
                items.add(UItem.asCheck(ID_F_GLASS, "Прозрачная шапка и поле ввода в чате").setChecked(SladkiyFeatures.glass()));
                items.add(UItem.asShadow("С панелью профиль и настройки открываются долгим нажатием на «Избранное». Прозрачность работает, когда включено размытие."));
                restartHint(items);
                items.add(UItem.asHeader("Шапка"));
                items.add(UItem.asButton(ID_HEADER_TITLE, R.drawable.msg_edit, "Надпись", SladkiyCustom.headerTitle()));
                items.add(UItem.asButton(ID_LOGO_COLOR, R.drawable.msg_palette, "Цвет надписи", pick(SladkiyCustom.LOGO_COLOR_NAMES, SladkiyCustom.logoColor())));
                items.add(UItem.asShadow("Что написано сверху над списком чатов."));
                items.add(UItem.asHeader("Текст"));
                items.add(UItem.asButton(ID_TEXT_SIZE, R.drawable.msg_text_outlined, "Размер текста", pick(SladkiyCustom.TEXT_SIZE_NAMES, SladkiyCustom.textSizeIndex())));
                items.add(UItem.asButton(ID_FONT, R.drawable.msg_text_outlined, "Шрифт", SladkiyExtras.FONT_NAMES[SladkiyExtras.currentFont()]));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Иконка"));
                items.add(UItem.asButton(ID_ICON, R.drawable.msg_customize, "Иконка приложения", LauncherIconController.current().sgName()));
                items.add(UItem.asShadow("Своя иконка есть у каждой темы."));
                items.add(UItem.asButton(ID_RESET_LOOK, R.drawable.msg_retry, "Сбросить внешний вид"));
                items.add(UItem.asShadow(null));
                break;
            }
            case PAGE_CHATS: {
                items.add(UItem.asHeader("Пузыри сообщений"));
                items.add(UItem.asButton(ID_BUBBLE_ALPHA, R.drawable.msg_photo_settings, "Прозрачность", SladkiyExtras.BUBBLE_ALPHA_NAMES[Math.max(0, Math.min(4, SladkiyExtras.bubbleAlphaIndex()))]));
                items.add(UItem.asButton(ID_RADIUS, R.drawable.msg_photo_settings, "Скругление", SladkiyExtras.radiusName()));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Летают в чате"));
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
                if (animPreview == null) {
                    animPreview = new org.telegram.ui.Components.SladkiyAnimPreview(getContext());
                }
                items.add(UItem.asHeader("Лёгкий режим"));
                items.add(UItem.asCheck(ID_LIGHT, "Включить").setChecked(SladkiyLight.byHand()));
                items.add(UItem.asButton(ID_LIGHT_LEVEL, R.drawable.msg_settings, "Включать при заряде", SladkiyLight.LEVEL_NAMES[SladkiyLight.levelIndex()].toLowerCase()));
                items.add(UItem.asShadow((SladkiyLight.byBattery() ? "Сейчас включён из-за заряда. " : "") + "Темы и цвета остаются, а живые фоны, стекло, размытие, снег, звук темы и автозапуск видео замирают. Телефон меньше греется и дольше держит заряд. Твои настройки сохранятся и вернутся вместе с выключением."));
                items.add(UItem.asHeader("Сообщения"));
                items.add(UItem.asCustom(animPreview, 124));
                items.add(UItem.asButton(ID_ANIM_SET, R.drawable.msg_emoji_activities, "Готовый набор", animSetName()));
                items.add(UItem.asButton(ID_F_MSG_ANIM, R.drawable.msg_msgbubble3, "Появление", pick(SladkiyFeatures.ANIM_NAMES, SladkiyFeatures.msgAnim())));
                items.add(UItem.asButton(ID_SEND_FX, R.drawable.msg_send, "При отправке", pick(org.telegram.messenger.SladkiyBurst.NAMES, org.telegram.messenger.SladkiyBurst.kind())));
                items.add(UItem.asShadow("Нажми на пример, чтобы повторить. Набор меняет сразу все анимации на этой странице."));
                items.add(UItem.asHeader("Списки"));
                items.add(UItem.asCheck(ID_CASCADE, "Строки всплывают по очереди").setChecked(SladkiyFeatures.cascade()));
                items.add(UItem.asCheck(ID_PRESS, "Чат пружинит при нажатии").setChecked(SladkiyFeatures.pressBounce()));
                items.add(UItem.asShadow(null));
                items.add(UItem.asHeader("Загрузка"));
                items.add(UItem.asCheck(ID_SPINNER, "Конфета вместо крутилки").setChecked(SladkiyFeatures.candySpinner()));
                items.add(UItem.asShadow("Крутится, пока грузится чат, бежит по кольцу загрузки файла и прыгает, когда тянешь список чатов до архива."));
                items.add(UItem.asHeader("Переходы между экранами"));
                items.add(UItem.asButton(ID_MOTION_BLUR, R.drawable.msg_photo_settings, "Размытие в движении", pick(org.telegram.messenger.SladkiyMotion.BLUR_NAMES, org.telegram.messenger.SladkiyMotion.blurIndex())));
                items.add(UItem.asButton(ID_ANIM_STYLE, R.drawable.msg_customize, "Стиль", pick(org.telegram.messenger.SladkiyMotion.STYLE_NAMES, org.telegram.messenger.SladkiyMotion.styleIndex())));
                items.add(UItem.asButton(ID_ANIM_SPEED, R.drawable.msg_customize, "Скорость", pick(org.telegram.messenger.SladkiyMotion.SPEED_NAMES, org.telegram.messenger.SladkiyMotion.speedIndex())));
                items.add(UItem.asShadow(android.os.Build.VERSION.SDK_INT >= 31
                        ? "Экран размывается, пока едет, и становится чётким в конце."
                        : "Размытие в движении работает на Android 12 и новее. Стиль и скорость — везде."));
                items.add(UItem.asHeader("Эффекты"));
                items.add(UItem.asCheck(ID_SPLASH, "Заставка при запуске").setChecked(SladkiyFeatures.bool(SladkiySplash.KEY, true)));
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    items.add(UItem.asCheck(ID_BLUR, "Размытие (стекло)").setChecked(LiteMode.isEnabledSetting(LiteMode.FLAG_CHAT_BLUR)));
                    items.add(UItem.asCheck(ID_GLASS, "Жидкое стекло").setChecked(LiteMode.isEnabledSetting(LiteMode.FLAG_LIQUID_GLASS)));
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
                items.add(UItem.asCheck(ID_GHOST_VOICE, "Слушать голосовые незаметно").setChecked(SladkiyConfig.ghostVoice));
                items.add(UItem.asCheck(ID_STORIES, "Смотреть истории незаметно").setChecked(SladkiyConfig.ghostStories));
                items.add(UItem.asShadow("Если ответишь в чате, он всё равно станет прочитанным. Незаметно слушаются и кружки. Одноразовые сообщения отмечаются открытыми всегда."));
                items.add(UItem.asHeader("Тайник"));
                items.add(UItem.asButton(ID_HIDDEN, R.drawable.msg_secret, "Скрытые чаты", SladkiyExtras.unlocked ? "открыт" : "🔒"));
                items.add(UItem.asShadow("Спрятать чат — напиши в нём .hide"));
                items.add(UItem.asCheck(ID_ADS, "Без рекламы и Premium-пунктов").setChecked(SladkiyConfig.noAds));
                items.add(UItem.asShadow(null));
                break;
            }
            case PAGE_DELETED: {
                items.add(UItem.asButton(ID_ARCHIVE, R.drawable.msg_search, "Все сохранённые", "поиск"));
                items.add(UItem.asShadow("Удалённые и изменённые сообщения из всех чатов на одном экране."));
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
                items.add(UItem.asShadow("Перевод: сверху в чате на другом языке появится «Перевести». Голосовые: кнопка под сообщением, текст распознаётся на телефоне."));
                items.add(UItem.asHeader("Субтитры в звонке"));
                items.add(UItem.asCheck(ID_CAPTIONS, "Показывать слова собеседника").setChecked(SladkiyCaptions.enabled()));
                items.add(UItem.asCheck(ID_CAPTIONS_TR, "Переводить субтитры").setChecked(SladkiyCaptions.translates()));
                items.add(UItem.asShadow("Собеседник говорит, а над кнопками звонка идёт текст. Включить можно и во время звонка: конфета сверху → «Субтитры». Всё считается на телефоне и нигде не сохраняется."));
                items.add(UItem.asButton(ID_SPEECH, R.drawable.msg2_speech, "Языки речи", SladkiyCaptions.available() ? null : "ещё не скачаны"));
                items.add(UItem.asShadow("Для голосовых и субтитров нужен язык, около 30 МБ. Обычно он скачивается сам."));
                break;
            }
            case PAGE_PLUGINS: {
                items.add(UItem.asHeader("Плагины"));
                items.add(UItem.asButton(ID_PLUGINS, R.drawable.msg_addbot, "Мои плагины", org.telegram.messenger.SladkiyPluginGuard.active() ? "безопасный режим" : String.valueOf(countEnabledPlugins())));
                items.add(UItem.asButton(ID_STORE, R.drawable.msg_add, "Магазин плагинов"));
                items.add(UItem.asShadow("Поставить плагин из чата — нажми на файл .py или .plugin: SladkiyGram проверит его и предложит установить. Плагины exteraGram работают целиком: хуки запросов и обновлений, перехват методов, меню и свои настройки. Нажми на плагин в списке, чтобы открыть его настройки."));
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
                items.add(UItem.asShadow("Настройки, темы, шаблоны, закрепы и плагины. Отправь файл себе в «Избранное». PIN отдельных чатов в копию не попадает."));
                if (org.telegram.messenger.SladkiyCrash.has(getContext())) {
                    items.add(UItem.asButton(ID_CRASH, R.drawable.msg_report, "Последний отчёт об ошибке"));
                    items.add(UItem.asShadow("Если приложение вылетит, отчёт появится сам при следующем запуске."));
                }
                break;
            }
        }
    }

    private static String cameraSummary() {
        int filter = SladkiyCamera.filter(), mask = SladkiyCamera.mask();
        if (filter == 0 && mask == 0) return "фильтры, маски";
        if (filter == 0) return SladkiyCamera.MASKS[mask];
        return mask == 0 ? SladkiyCamera.FILTERS[filter] : SladkiyCamera.FILTERS[filter] + " + " + SladkiyCamera.MASKS[mask].toLowerCase();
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
        if (page == PAGE_SOUND && item.id >= ID_SOUND_MODE && item.id < ID_PACK + SladkiyExtras.PACK_NAMES.length) {
            if (item.id >= ID_PACK) {
                SladkiyExtras.setChatPack(item.id - ID_PACK);
                SladkiyExtras.previewPack(item.id - ID_PACK);
            } else if (item.id >= ID_TONE) {
                SladkiyExtras.setTone(item.id - ID_TONE);
                SladkiyExtras.previewTone(item.id - ID_TONE);
            } else {
                SladkiyExtras.stopPreview();
                SladkiyExtras.setSoundMode(item.id - ID_SOUND_MODE);
            }
            listView.adapter.update(true);
            return;
        }
        if (page == PAGE_TEMPLATES && (item.id == ID_TEMPLATE_ADD || item.id >= ID_TEMPLATE)) {
            SladkiyChatTools.editTemplate(this, item.id == ID_TEMPLATE_ADD ? -1 : item.id - ID_TEMPLATE, () -> listView.adapter.update(true));
            return;
        }
        if (item.id == ID_MATERIAL) {
            SladkiyMonet.apply(view);
            listView.adapter.update(true);
            return;
        }
        if (item.id == ID_DELIVERY) {
            SladkiyDelivery.setEnabled(!SladkiyDelivery.enabled());
            listView.adapter.update(true);
            return;
        }
        if (item.id == ID_NOTIFICATIONS) {
            android.app.Activity activity = getParentActivity();
            if (activity != null) {
                android.content.Intent i = new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + activity.getPackageName()));
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    android.content.Intent n = new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, activity.getPackageName());
                    if (n.resolveActivity(activity.getPackageManager()) != null) i = n;
                }
                activity.startActivity(i);
            }
            return;
        }
        if (item.id > ID_PAGE && item.id <= ID_PAGE + PAGE_LAST) {
            presentFragment(new SladkiySettingsActivity(item.id - ID_PAGE));
            return;
        }
        if (item.id >= ID_CT_COLOR && item.id < ID_CT_COLOR + SladkiyFeatures.COLOR_KEYS.length) {
            pickColor(item.id - ID_CT_COLOR);
            return;
        }
        if (onFeatureClick(item, view)) {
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
            case ID_GHOST_VOICE:
                SladkiyConfig.ghostVoice = !SladkiyConfig.ghostVoice;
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
                LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, !LiteMode.isEnabledSetting(LiteMode.FLAG_CHAT_BLUR));
                break;
            case ID_GLASS:
                LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, !LiteMode.isEnabledSetting(LiteMode.FLAG_LIQUID_GLASS));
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
            case ID_ARCHIVE:
                presentFragment(new SladkiyArchiveActivity());
                return;
            case ID_CRASH:
                org.telegram.messenger.SladkiyCrash.show(getParentActivity(), "Последний отчёт об ошибке");
                return;
            case ID_HIDDEN:
                presentFragment(new SladkiyHiddenActivity());
                return;
            case ID_ICON:
                org.telegram.ui.Components.SladkiyIconSheet.show(this, () -> listView.adapter.update(true));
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
            default:
                return;
        }
        SladkiyConfig.save();
        listView.adapter.update(true);
    }

    private void toggle(String key, boolean current) {
        SladkiyFeatures.put(key, !current);
        listView.adapter.update(true);
    }

    /** Для того, что включено с самого начала. */
    private void toggleLook(String key) {
        toggle(key, SladkiyFeatures.bool(key, true));
    }

    private void toggleRestart(String key, boolean current) {
        needRestart = true;
        toggle(key, current);
    }

    /** Новые функции. @return true — обработано. */
    private boolean onFeatureClick(UItem item, View view) {
        switch (item.id) {
            case ID_V_EFFECT: choose("Войсченджер", org.telegram.messenger.SladkiyVoice.NAMES, w -> SladkiyFeatures.put(org.telegram.messenger.SladkiyVoice.EFFECT, w)); return true;
            case ID_V_PREVIEW: {
                String err = org.telegram.messenger.SladkiyVoice.preview(getParentActivity(), null);
                BulletinFactory.of(this).createSimpleBulletin(err == null ? R.raw.voip_record_start : R.raw.error, err == null ? "Говори 3 секунды…" : err).show();
                return true;
            }
            case ID_V_CALLS: toggle(org.telegram.messenger.SladkiyVoice.IN_CALLS, SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoice.IN_CALLS, true)); return true;
            case ID_CALL_PANEL: toggle(org.telegram.messenger.SladkiyCall.KEY, org.telegram.messenger.SladkiyCall.enabled()); return true;
            case ID_V_VOICE: toggle(org.telegram.messenger.SladkiyVoice.IN_VOICE, SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoice.IN_VOICE, true)); return true;
            case ID_V_ROUND: toggle(org.telegram.messenger.SladkiyVoice.IN_ROUND, SladkiyFeatures.bool(org.telegram.messenger.SladkiyVoice.IN_ROUND, true)); return true;
            case ID_DOUBLE_TAP: choose("Двойной тап по сообщению", SladkiyChatTools.TAP_NAMES, w -> SladkiyFeatures.put(SladkiyChatTools.DOUBLE_TAP, w)); return true;
            case ID_CAPTIONS: toggle(SladkiyCaptions.KEY, SladkiyCaptions.enabled()); return true;
            case ID_CAPTIONS_TR: toggle(SladkiyCaptions.TRANSLATE, SladkiyCaptions.translates()); return true;
            case ID_SPEECH: presentFragment(new org.telegram.ui.Dictation.SpeechSettingsActivity()); return true;
            case ID_GUARD: toggle(SladkiyGuard.KEY, SladkiyGuard.enabled()); return true;
            case ID_CLEAN: toggle(SladkiyClean.BUTTON, SladkiyClean.button()); return true;
            case ID_STRIP: toggle(SladkiyClean.STRIP, SladkiyClean.strips()); return true;
            case ID_SUMMARY: toggle(SladkiySummary.KEY, SladkiySummary.enabled()); return true;
            case ID_SPLASH: toggle(SladkiySplash.KEY, SladkiyFeatures.bool(SladkiySplash.KEY, true)); return true;
            case ID_CAM_PHOTO: toggle(SladkiyCamera.KEY_PHOTO, SladkiyCamera.forPhoto()); return true;
            case ID_CAM_ROUND: toggle(SladkiyCamera.KEY_ROUND, SladkiyCamera.forRound()); return true;
            case ID_F_PANIC: toggle(SladkiyFeatures.PANIC, SladkiyFeatures.panic()); return true;
            case ID_F_BLUR_RECENTS: toggle(SladkiyFeatures.BLUR_RECENTS, SladkiyFeatures.blurRecents()); return true;
            case ID_F_IDLE_BLUR: choose("Размыть, если не трогать", SladkiyFeatures.IDLE_NAMES, w -> SladkiyFeatures.put(SladkiyFeatures.IDLE_BLUR, w)); return true;
            case ID_F_CHAT_PIN: toggle(SladkiyFeatures.CHAT_PIN, SladkiyFeatures.chatPinEnabled()); return true;
            case ID_F_LOCKED_LIST: showLockedChats(); return true;
            case ID_F_TEXT_STYLE: choose("Стиль текста", SladkiyFeatures.STYLE_NAMES, w -> SladkiyFeatures.put(SladkiyFeatures.TEXT_STYLE, w)); return true;
            case ID_F_SWIPE_REPEAT: toggle(SladkiyFeatures.SWIPE_REPEAT, SladkiyFeatures.swipeRepeat()); return true;
            case ID_F_WARN_LONG: choose("Спрашивать про длинные", SladkiyFeatures.LONG_NAMES, w -> SladkiyFeatures.put(SladkiyFeatures.WARN_LONG, w)); return true;
            case ID_F_WARN_WRONG: toggle(SladkiyFeatures.WARN_WRONG, SladkiyFeatures.warnWrong()); return true;
            case ID_F_CHAR_COUNTER: toggle(SladkiyFeatures.CHAR_COUNTER, SladkiyFeatures.charCounter()); return true;
            case ID_F_VOICE_3X: toggle(SladkiyFeatures.VOICE_3X, SladkiyFeatures.voice3x()); return true;
            case ID_F_PHOTO_HQ: toggle(SladkiyFeatures.PHOTO_HQ, SladkiyFeatures.photoHq()); return true;
            case ID_F_GIF_VIDEO: toggle(SladkiyFeatures.GIF_VIDEO, SladkiyFeatures.gifVideo()); return true;
            case ID_F_FIRST_MSG: toggle(SladkiyFeatures.FIRST_MSG, SladkiyFeatures.firstMsg()); return true;
            case ID_F_COMMON_GROUPS: toggle(SladkiyFeatures.COMMON_GROUPS, SladkiyFeatures.commonGroups()); return true;
            case ID_F_GLASS: toggle(SladkiyFeatures.GLASS, SladkiyFeatures.glass()); return true;
            case ID_F_WORD_FX: toggle(SladkiyFeatures.WORD_FX, SladkiyFeatures.wordFx()); return true;
            case ID_F_FX_TEST:
                choose("Какой эффект", new String[]{"Салют", "Сердечки", "Конфетти", "Снегопад"}, w -> {
                    android.app.Activity a = getParentActivity();
                    int[] kinds = {org.telegram.messenger.SladkiyEffects.FIREWORKS, org.telegram.messenger.SladkiyEffects.HEARTS,
                            org.telegram.messenger.SladkiyEffects.CONFETTI, org.telegram.messenger.SladkiyEffects.SNOW};
                    if (a != null) org.telegram.messenger.SladkiyEffects.play(a, kinds[w]);
                });
                return true;
            case ID_F_PET: toggle(SladkiyFeatures.PET, SladkiyFeatures.pet()); return true;
            case ID_PET_WALKS: toggle(SladkiyFeatures.PET_WALKS, SladkiyFeatures.petWalks()); return true;
            case ID_F_PET_KIND:
                choose("Питомец", SladkiyPet.names(), w -> {
                    SladkiyFeatures.put(SladkiyFeatures.PET_KIND, w);
                    if (petPreview != null) petPreview.show();
                });
                return true;
            case ID_F_AVATAR:
                choose("Форма аватарок", SladkiyFeatures.SHAPE_NAMES, w -> {
                    SladkiyFeatures.put(SladkiyFeatures.AVATAR_SHAPE, w);
                    needRestart = true;
                });
                return true;
            case ID_F_COMPACT: toggleRestart(SladkiyFeatures.COMPACT, SladkiyFeatures.compact()); return true;
            case ID_F_MSG_ANIM: choose("Появление новых сообщений", SladkiyFeatures.ANIM_NAMES, w -> { SladkiyFeatures.put(SladkiyFeatures.MSG_ANIM, w); replayAnim(); }); return true;
            case ID_SEND_FX: choose("При отправке", org.telegram.messenger.SladkiyBurst.NAMES, w -> { SladkiyFeatures.put(org.telegram.messenger.SladkiyBurst.KEY, w); replayAnim(); }); return true;
            case ID_ANIM_SET: choose("Готовый набор", ANIM_SETS, this::applyAnimSet); return true;
            case ID_CASCADE: toggle(SladkiyFeatures.CASCADE, SladkiyFeatures.cascade()); return true;
            case ID_SPINNER: toggle(SladkiyFeatures.SPINNER, SladkiyFeatures.candySpinner()); return true;
            case ID_LOOK: presentFragment(new SladkiyLookActivity()); return true;
            case ID_DOUBLE: presentFragment(new SladkiyDoubleActivity()); return true;
            case ID_VPN: presentFragment(new SladkiyVpnActivity()); return true;
            case ID_LIGHT: SladkiyLight.set(!SladkiyLight.byHand()); listView.adapter.update(true); return true;
            case ID_LIGHT_LEVEL:
                choose("Включать при заряде", SladkiyLight.LEVEL_NAMES, i -> {
                    SladkiyLight.setLevelIndex(i);
                    listView.adapter.update(true);
                });
                return true;
            case ID_MUSIC: presentFragment(new SladkiyMusicActivity()); return true;
            case ID_FIND: presentFragment(new SladkiyFindActivity(0)); return true;
            case ID_RULES: presentFragment(new SladkiyRulesActivity()); return true;
            case ID_VIBRATION: presentFragment(new SladkiyVibrationActivity()); return true;
            case ID_YEAR: presentFragment(new SladkiyYearActivity()); return true;
            case ID_HOME_ART: choose("Обои на главном экране", SladkiyHome.ART_NAMES, i -> SladkiyHome.set(SladkiyHome.KEY_ART, i)); return true;
            case ID_HOME_DECOR: choose("Украшения у чатов", SladkiyHome.DECOR_NAMES, i -> SladkiyHome.set(SladkiyHome.KEY_DECOR, i)); return true;
            case ID_CALL_SCENE: toggle(org.telegram.messenger.SladkiyCallScene.KEY, org.telegram.messenger.SladkiyCallScene.enabled()); return true;
            case ID_LIVE_TOUCH: toggle(org.telegram.messenger.SladkiyLive.KEY_TOUCH, org.telegram.messenger.SladkiyLive.answers()); return true;
            case ID_BEAT: toggle(org.telegram.messenger.SladkiyBeat.KEY, SladkiyFeatures.bool(org.telegram.messenger.SladkiyBeat.KEY, true)); return true;
            case ID_T_WAVE: toggleLook(org.telegram.messenger.SladkiyVoiceFill.KEY); return true;
            case ID_T_DELETE: toggleLook(org.telegram.messenger.SladkiyScatter.KEY); return true;
            case ID_AMBIENT:
                toggle(org.telegram.messenger.SladkiyAmbient.KEY, org.telegram.messenger.SladkiyAmbient.enabled());
                org.telegram.messenger.SladkiyAmbient.preview();
                return true;
            case ID_AMBIENT_VOLUME:
                choose("Громкость", org.telegram.messenger.SladkiyAmbient.VOLUME_NAMES, w -> {
                    SladkiyFeatures.put(org.telegram.messenger.SladkiyAmbient.KEY_VOLUME, w);
                    org.telegram.messenger.SladkiyAmbient.preview();
                });
                return true;
            case ID_T_ICONS: toggleLook(org.telegram.messenger.SladkiyIcons.KEY); return true;
            case ID_T_LOCK: toggle(org.telegram.messenger.SladkiyLock.KEY, org.telegram.messenger.SladkiyLock.enabled()); return true;
            case ID_T_PROFILE: toggle(org.telegram.messenger.SladkiyProfileArt.KEY, org.telegram.messenger.SladkiyProfileArt.enabled()); return true;
            case ID_T_VOICE: toggleLook(org.telegram.messenger.SladkiyVoiceWaves.KEY); return true;
            case ID_T_TYPING: toggleLook(org.telegram.messenger.SladkiyIcons.KEY_TYPING); return true;
            case ID_LIVE_BG: toggle(org.telegram.messenger.SladkiyLive.KEY, SladkiyFeatures.bool(org.telegram.messenger.SladkiyLive.KEY, true)); return true;
            case ID_PRESS: toggle(SladkiyFeatures.PRESS, SladkiyFeatures.pressBounce()); return true;
            case ID_CT_DARK: toggle("ctDark", SladkiyFeatures.customThemeDark()); return true;
            case ID_CT_APPLY:
                SladkiyFeatures.applyCustomTheme(view);
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Своя тема включена").show();
                return true;
            case ID_CT_RESET: {
                boolean dark = SladkiyFeatures.customThemeDark();
                android.content.SharedPreferences.Editor e = SladkiyFeatures.prefs().edit();
                for (String k : SladkiyFeatures.COLOR_KEYS) e.remove(k + (dark ? "N" : "D"));
                e.apply();
                SladkiyFeatures.version++;
                listView.adapter.update(true);
                return true;
            }
        }
        return false;
    }

    private void pickColor(int index) {
        if (getParentActivity() == null) return;
        boolean dark = SladkiyFeatures.customThemeDark();
        int[] palette = SladkiyFeatures.PALETTE;
        CharSequence[] names = new CharSequence[palette.length];
        int current = SladkiyFeatures.customColor(index, dark);
        for (int i = 0; i < palette.length; i++) {
            names[i] = swatch(palette[i], String.format("#%06X", palette[i] & 0xFFFFFF) + (palette[i] == current ? "  ✓" : ""));
        }
        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                .setTitle(SladkiyFeatures.COLOR_TITLES[index])
                .setItems(names, (d, which) -> {
                    SladkiyFeatures.put(SladkiyFeatures.COLOR_KEYS[index] + (dark ? "N" : "D"), palette[which]);
                    listView.adapter.update(true);
                })
                .create());
    }

    private void showLockedChats() {
        ArrayList<Long> ids = SladkiyFeatures.lockedChats(currentAccount);
        if (ids.isEmpty() || getParentActivity() == null) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.info, "Чатов с PIN пока нет").show();
            return;
        }
        CharSequence[] names = new CharSequence[ids.size()];
        for (int i = 0; i < names.length; i++) {
            long did = ids.get(i);
            if (did < 0) {
                org.telegram.tgnet.TLRPC.Chat c = getMessagesController().getChat(-did);
                names[i] = c == null ? String.valueOf(did) : c.title;
            } else {
                org.telegram.tgnet.TLRPC.User u = getMessagesController().getUser(did);
                names[i] = u == null ? String.valueOf(did) : org.telegram.messenger.UserObject.getUserName(u);
            }
        }
        showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())
                .setTitle("Выбери чат, чтобы снять PIN")
                .setItems(names, (d, which) -> {
                    long did = ids.get(which);
                    org.telegram.messenger.AndroidUtilities.runOnUIThread(() ->
                            SladkiyFeatures.toggleChatPin(this, did));
                })
                .create());
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        LiteMode.savePreference();
        Theme.reloadWallpaper(true);
    }

    @Override
    public void onPause() {
        super.onPause();
        SladkiyExtras.stopPreview();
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
        return SladkiyPlugins.enabledCount(); // без загрузки плагинов в UI-потоке
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

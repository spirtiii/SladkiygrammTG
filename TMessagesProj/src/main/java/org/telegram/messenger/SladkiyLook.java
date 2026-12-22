package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.MainTabsActivity;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/**
 * SladkiyGram 7.0: «Собери свой Telegram» — вкладки снизу, кнопки в шапке чата, меню сообщения и вложения.
 * Пока раздел не трогали, он работает как в обычном Telegram. Новые кнопки, которых ещё не было в сохранённом
 * виде, встают на своё место по умолчанию.
 */
public class SladkiyLook {

    public static class Kind {
        public final String key, name;
        public final int icon;
        final int[] ids;
        public final boolean on, locked;

        Kind(String key, String name, int icon, boolean on, boolean locked, int... ids) {
            this.key = key;
            this.name = name;
            this.icon = icon;
            this.on = on;
            this.locked = locked;
            this.ids = ids;
        }
    }

    private static Kind kind(String key, String name, int icon, boolean on, int... ids) {
        return new Kind(key, name, icon, on, false, ids);
    }

    private static Kind locked(String key, String name, int icon, int... ids) {
        return new Kind(key, name, icon, true, true, ids);
    }

    public static class Section {
        public final String key, title, hint;
        public final int max;
        public final boolean list;
        public final Kind[] kinds;

        Section(String key, String title, String hint, int max, boolean list, Kind... kinds) {
            this.key = key;
            this.title = title;
            this.hint = hint;
            this.max = max;
            this.list = list;
            this.kinds = kinds;
        }

        public Kind kind(String key) {
            for (Kind k : kinds) if (k.key.equals(key)) return k;
            return null;
        }
    }

    public static final int OPTION_SAVED = 0x5a2003, OPTION_REPEAT = 0x5a2004;
    /** Номера своих кнопок в шапке чата: HEADER + место в HEADER_KINDS. */
    public static final int HEADER = 0x5a3000;

    public static final Section TABS = new Section("tabs", "Нижняя панель", "До пяти вкладок. Чаты убрать нельзя, а из профиля и настроек нужно оставить хотя бы одно.", 5, false,
            locked("chats", "Чаты", R.drawable.msg_discuss),
            kind("news", "Новости", R.drawable.msg_channel, false),
            kind("contacts", "Контакты", R.drawable.msg_contacts, true),
            kind("calls", "Звонки", R.drawable.msg_calls, false),
            kind("settings", "Настройки", R.drawable.msg_settings, true),
            kind("profile", "Профиль", R.drawable.msg_openprofile, true),
            kind("saved", "Избранное", R.drawable.msg_saved, false),
            kind("find", "Найди мне", R.drawable.msg_search, false),
            kind("music", "Музыка", R.drawable.msg_filled_data_music, false),
            kind("sladkiy", "SladkiyGram", R.drawable.msg_customize, false));

    public static final Section HEADER_BUTTONS = new Section("header", "Шапка чата", "До трёх кнопок рядом с именем. Меню ⋮ остаётся всегда.", 3, false,
            kind("search", "Поиск", R.drawable.outline_header_search, false),
            kind("media", "Медиа", R.drawable.msg_photos, false),
            kind("time", "Машина времени", R.drawable.msg_calendar2, false),
            kind("split", "Два чата", R.drawable.sg_split, false),
            kind("mute", "Без звука", R.drawable.msg_mute, false),
            kind("sladkiy", "SladkiyGram", R.drawable.msg_customize, false),
            kind("call", "Звонок", R.drawable.msg_calls, true));

    public static final Section MENU = new Section("menu", "Меню сообщения", "Открывается по нажатию на сообщение. Telegram показывает только то, что к сообщению подходит.", 100, true,
            kind("reply", "Ответить", R.drawable.menu_reply, true, ChatActivity.OPTION_REPLY),
            kind("thread", "Комментарии", R.drawable.msg_viewreplies, true, ChatActivity.OPTION_VIEW_REPLIES_OR_THREAD, ChatActivity.OPTION_VIEW_IN_TOPIC),
            kind("copy", "Копировать", R.drawable.msg_copy, true, ChatActivity.OPTION_COPY),
            kind("link", "Ссылка", R.drawable.msg_link, true, ChatActivity.OPTION_COPY_LINK),
            kind("save", "Сохранить", R.drawable.msg_download, true, ChatActivity.OPTION_SAVE_TO_GALLERY, ChatActivity.OPTION_SAVE_TO_GALLERY2,
                    ChatActivity.OPTION_SAVE_TO_DOWNLOADS_OR_MUSIC, ChatActivity.OPTION_ADD_TO_GIFS, ChatActivity.OPTION_SG_GIF_TO_GALLERY),
            kind("share", "Поделиться", R.drawable.msg_shareout, true, ChatActivity.OPTION_SHARE),
            kind("forward", "Переслать", R.drawable.msg_forward, true, ChatActivity.OPTION_FORWARD),
            kind("saved", "В Избранное", R.drawable.msg_saved, false, OPTION_SAVED),
            kind("repeat", "Повторить", R.drawable.msg_retry, false, OPTION_REPEAT),
            kind("pin", "Закрепить", R.drawable.msg_pin, true, ChatActivity.OPTION_PIN, ChatActivity.OPTION_UNPIN),
            kind("translate", "Перевести", R.drawable.msg_translate, true, ChatActivity.OPTION_TRANSLATE),
            kind("summary", "Кратко", R.drawable.msg_list, true, SladkiySummary.OPTION_SUMMARY),
            kind("edit", "Изменить", R.drawable.msg_edit, true, ChatActivity.OPTION_EDIT),
            kind("report", "Пожаловаться", R.drawable.msg_report, true, ChatActivity.OPTION_REPORT_CHAT),
            kind("delete", "Удалить", R.drawable.msg_delete, true, ChatActivity.OPTION_DELETE));

    public static final Section ATTACH = new Section("attach", "Вложения", "Открываются скрепкой. Боты и вложения, которых нет в этом чате, сюда не входят.", 100, false,
            locked("gallery", "Галерея", R.drawable.msg_gallery, 1),
            kind("file", "Файл", R.drawable.msg_sendfile, true, 4),
            kind("money", "Деньги", R.drawable.msg_payment_provider, true, 17),
            kind("location", "Геопозиция", R.drawable.msg_location, true, 6),
            kind("article", "Статья", R.drawable.msg_instant, true, 16),
            kind("poll", "Опрос", R.drawable.msg_stats, true, 9),
            kind("contact", "Контакт", R.drawable.msg_contacts, true, 5),
            kind("music", "Музыка", R.drawable.msg_filled_data_music, true, 3),
            kind("todo", "Список дел", R.drawable.msg_text_check, true, 12),
            kind("replies", "Быстрые ответы", R.drawable.menu_quickreply, true, 11));

    public static final Section[] SECTIONS = {TABS, HEADER_BUTTONS, MENU, ATTACH};

    // ===================== хранение =====================

    public static final String PREFS = "sladkiy_look";
    private static final HashMap<String, ArrayList<String>> cache = new HashMap<>();

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean changed(Section s) {
        return prefs().contains(s.key) || s == TABS && SladkiyFeatures.bottomBar();
    }

    /** Что показано, по порядку. */
    public static synchronized ArrayList<String> on(Section s) {
        ArrayList<String> list = cache.get(s.key);
        if (list == null) cache.put(s.key, list = parse(s, prefs().getString(s.key, s == TABS && SladkiyFeatures.bottomBar() ? "chats,contacts,calls,saved|settings,profile" : null)));
        return new ArrayList<>(list);
    }

    private static ArrayList<String> standard(Section s) {
        ArrayList<String> out = new ArrayList<>();
        if (s == TABS) {
            // Telegram сам решает, показать новости или контакты, звонки или настройки
            MessagesController c = MessagesController.getInstance(UserConfig.selectedAccount);
            if (c.newsFeedAllowed()) out.add("news");
            out.add("chats");
            if (!c.newsFeedAllowed()) out.add("contacts");
            out.add(c.callsTabShown() ? "calls" : "settings");
            out.add("profile");
            return out;
        }
        for (Kind k : s.kinds) if (k.on) out.add(k.key);
        return out;
    }

    /** «показанные|убранные». Чужой строке не верим: лишнее и повторы выбрасываем, обязательное возвращаем. */
    private static ArrayList<String> parse(Section s, String saved) {
        if (saved == null) return standard(s);
        String[] parts = saved.split("\\|", -1);
        List<String> off = parts.length > 1 ? Arrays.asList(parts[1].split(",")) : new ArrayList<>();
        ArrayList<String> out = new ArrayList<>();
        for (String key : parts[0].split(",")) {
            if (s.kind(key) != null && !out.contains(key) && out.size() < s.max) out.add(key);
        }
        for (int i = 0; i < s.kinds.length; i++) {
            Kind k = s.kinds[i];
            if (out.contains(k.key)) continue;
            if (k.locked) out.add(0, k.key);
            else if (s != TABS && k.on && !off.contains(k.key) && out.size() < s.max) out.add(Math.min(i, out.size()), k.key);
        }
        while (out.size() > s.max) out.remove(out.size() - 1);
        if (s == TABS && !reachable(out)) {
            if (out.size() == s.max) out.remove(out.size() - 1);
            out.add("settings");
        }
        return out;
    }

    /** Из нижней панели должен оставаться путь в настройки. С «Избранного» они открываются долгим нажатием. */
    public static boolean reachable(List<String> tabs) {
        return tabs.contains("settings") || tabs.contains("profile") || tabs.contains("saved");
    }

    private static String pack(Section s, List<String> on) {
        ArrayList<String> off = new ArrayList<>();
        for (Kind k : s.kinds) if (!on.contains(k.key)) off.add(k.key);
        return TextUtils.join(",", on) + "|" + TextUtils.join(",", off);
    }

    public static synchronized void set(Section s, List<String> on) {
        prefs().edit().putString(s.key, pack(s, on)).apply();
        applied(s);
    }

    public static synchronized void reset(Section s) {
        prefs().edit().remove(s.key).apply();
        if (s == TABS) SladkiyFeatures.put(SladkiyFeatures.BOTTOM_BAR, false);
        applied(s);
    }

    private static void applied(Section s) {
        cache.remove(s.key);
        if (s != TABS) return;
        AndroidUtilities.runOnUIThread(() -> {
            LaunchActivity activity = LaunchActivity.instance;
            if (activity == null || activity.getActionBarLayout() == null) return;
            for (BaseFragment f : activity.getActionBarLayout().getFragmentStack()) {
                if (f instanceof MainTabsActivity) ((MainTabsActivity) f).sgTabsChanged();
            }
        });
    }

    // ===================== применение =====================

    /** Меню сообщения: известные пункты встают в выбранном порядке, остальные остаются на своих местах. */
    public static void menu(ArrayList<Integer> icons, ArrayList<CharSequence> items, ArrayList<Integer> options) {
        if (!changed(MENU) || options.size() != items.size() || options.size() != icons.size()) return;
        ArrayList<String> on = on(MENU);
        ArrayList<Integer> known = new ArrayList<>(); // места известных пунктов
        for (int i = 0; i < options.size(); i++) {
            Kind k = byId(MENU, options.get(i));
            if (k == null) continue;
            if (on.contains(k.key)) {
                known.add(i);
            } else if (options.size() > 1) {
                options.remove(i);
                items.remove(i);
                icons.remove(i);
                i--;
            }
        }
        ArrayList<Integer> sorted = new ArrayList<>(known);
        java.util.Collections.sort(sorted, (a, b) -> on.indexOf(byId(MENU, options.get(a)).key) - on.indexOf(byId(MENU, options.get(b)).key));
        ArrayList<Integer> newOptions = new ArrayList<>(options), newIcons = new ArrayList<>(icons);
        ArrayList<CharSequence> newItems = new ArrayList<>(items);
        for (int i = 0; i < known.size(); i++) {
            newOptions.set(known.get(i), options.get(sorted.get(i)));
            newIcons.set(known.get(i), icons.get(sorted.get(i)));
            newItems.set(known.get(i), items.get(sorted.get(i)));
        }
        options.clear();
        options.addAll(newOptions);
        icons.clear();
        icons.addAll(newIcons);
        items.clear();
        items.addAll(newItems);
    }

    /** Нужен ли в меню сообщения свой пункт. */
    public static boolean inMenu(String key) {
        return changed(MENU) && on(MENU).contains(key);
    }

    /** Новые места кнопок вложений: ids — какие кнопки сейчас есть, -1 — убрана. */
    public static int[] attach(int[] ids) {
        int[] places = new int[ids.length];
        ArrayList<String> on = on(ATTACH);
        int next = 0;
        Arrays.fill(places, -1);
        for (String key : on) {
            for (int i = 0; i < ids.length; i++) {
                Kind k = byId(ATTACH, ids[i]);
                if (k != null && k.key.equals(key)) places[i] = next++;
            }
        }
        return places;
    }

    private static Kind byId(Section s, int id) {
        for (Kind k : s.kinds) for (int i : k.ids) if (i == id) return k;
        return null;
    }

    public static boolean callInHeader() {
        return !changed(HEADER_BUTTONS) || on(HEADER_BUTTONS).contains("call");
    }

    // ===================== сохранённые виды и файл =====================

    private static final int MAX_SAVED = 20, MAX_FILE = 64 * 1024;
    public static final String EXTENSION = ".sglook";

    /** Оформление, которое едет вместе с видом: только цифры и галочки, без личных данных. */
    private static final String[] FEATURE_INTS = {SladkiyFeatures.AVATAR_SHAPE, SladkiyFeatures.MSG_ANIM};
    private static final String[] FEATURE_BOOLS = {SladkiyFeatures.COMPACT, SladkiyFeatures.GLASS, "liveBg", SladkiyFeatures.CASCADE, SladkiyFeatures.PRESS, SladkiyFeatures.SPINNER};
    private static final String[] MOTION = {"motionBlur", "animSpeed", "animStyle"};

    public static JSONObject current(String name) {
        JSONObject o = new JSONObject();
        try {
            o.put("sladkiygram", 1).put("name", name);
            for (Section s : SECTIONS) if (changed(s)) o.put(s.key, pack(s, on(s)));
            JSONObject style = new JSONObject();
            SharedPreferences f = SladkiyFeatures.prefs(), e = ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_extras", Context.MODE_PRIVATE);
            for (String k : FEATURE_INTS) if (f.contains(k)) style.put(k, f.getInt(k, 0));
            for (String k : FEATURE_BOOLS) if (f.contains(k)) style.put(k, f.getBoolean(k, false));
            for (String k : MOTION) if (e.contains(k)) style.put(k, e.getInt(k, 0));
            style.put("font", SladkiyExtras.currentFont()).put("bubbleAlpha", SladkiyExtras.bubbleAlphaIndex()).put("bubbleRadius", SharedConfig.bubbleRadius);
            o.put("style", style);
            int theme = SladkiyThemes.currentId();
            if (SladkiyThemes.exists(theme)) o.put("theme", theme);
        } catch (Exception e) {
            FileLog.e(e);
        }
        return o;
    }

    /** Проверить вид из файла. null — это не вид или он сломан. */
    public static JSONObject check(String text) {
        try {
            JSONObject o = new JSONObject(text);
            if (o.optInt("sladkiygram") != 1) return null;
            String name = o.optString("name", "Вид").replaceAll("\\p{Cntrl}", " ").trim();
            o.put("name", name.isEmpty() ? "Вид" : name.length() > 40 ? name.substring(0, 40) : name);
            return o;
        } catch (Exception e) {
            return null;
        }
    }

    public static void apply(JSONObject look) {
        SharedPreferences.Editor e = prefs().edit();
        for (Section s : SECTIONS) {
            String v = look.optString(s.key, null);
            if (v == null) e.remove(s.key);
            else e.putString(s.key, pack(s, parse(s, v)));
        }
        e.apply();
        if (!look.has(TABS.key)) SladkiyFeatures.put(SladkiyFeatures.BOTTOM_BAR, false);
        synchronized (SladkiyLook.class) {
            cache.clear();
        }
        JSONObject style = look.optJSONObject("style");
        if (style != null) {
            limit(style, SladkiyFeatures.AVATAR_SHAPE, SladkiyFeatures.SHAPE_NAMES.length, v -> SladkiyFeatures.put(SladkiyFeatures.AVATAR_SHAPE, v));
            limit(style, SladkiyFeatures.MSG_ANIM, SladkiyFeatures.ANIM_NAMES.length, v -> SladkiyFeatures.put(SladkiyFeatures.MSG_ANIM, v));
            for (String k : FEATURE_BOOLS) if (style.opt(k) instanceof Boolean) SladkiyFeatures.put(k, style.optBoolean(k));
            limit(style, "motionBlur", 3, v -> SladkiyMotion.set("motionBlur", v));
            limit(style, "animSpeed", 3, v -> SladkiyMotion.set("animSpeed", v));
            limit(style, "animStyle", SladkiyMotion.STYLE_NAMES.length, v -> SladkiyMotion.set("animStyle", v));
            limit(style, "font", SladkiyExtras.FONT_NAMES.length, SladkiyExtras::setFont);
            limit(style, "bubbleAlpha", SladkiyExtras.BUBBLE_ALPHAS.length, SladkiyExtras::setBubbleAlpha);
            for (int i = 0; i < SladkiyExtras.RADII.length; i++) if (SladkiyExtras.RADII[i] == style.optInt("bubbleRadius", -1)) SladkiyExtras.setRadius(i);
        }
        applied(TABS);
    }

    private static void limit(JSONObject style, String key, int count, Utilities.Callback<Integer> set) {
        int v = style.optInt(key, -1);
        if (v >= 0 && v < count) set.run(v);
    }

    /** Коротко, что в этом виде: чтобы видеть заранее, что поменяется. */
    public static String describe(JSONObject look) {
        ArrayList<String> out = new ArrayList<>();
        for (Section s : SECTIONS) {
            String v = look.optString(s.key, null);
            if (v == null) continue;
            ArrayList<String> names = new ArrayList<>();
            for (String key : parse(s, v)) names.add(s.kind(key).name);
            out.add(s.title + ": " + (names.isEmpty() ? "пусто" : TextUtils.join(", ", names)));
        }
        String theme = SladkiyThemes.name(look.optInt("theme"));
        if (theme != null) out.add("Тема: " + theme);
        if (look.optJSONObject("style") != null) out.add("Аватарки, шрифт, пузыри и анимации");
        return TextUtils.join("\n", out);
    }

    public static ArrayList<JSONObject> saved() {
        ArrayList<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs().getString("saved", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = check(a.getJSONObject(i).toString());
                if (o != null) out.add(o);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return out;
    }

    public static void setSaved(List<JSONObject> list) {
        while (list.size() > MAX_SAVED) list.remove(list.size() - 1);
        prefs().edit().putString("saved", new JSONArray(list).toString()).apply();
    }

    /** Сохранить сверху списка, одноимённый заменить. */
    public static void save(JSONObject look) {
        ArrayList<JSONObject> list = saved();
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).optString("name").equals(look.optString("name"))) list.remove(i);
        list.add(0, look);
        setSaved(list);
    }

    public static File file(JSONObject look) {
        try {
            File dir = new File(AndroidUtilities.getCacheDir(), "sharing");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, SladkiyRules.folderName(look.optString("name", "Вид")) + EXTENSION);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(look.toString().getBytes("UTF-8"));
            }
            return f;
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Нажали на файл вида в чате. */
    public static boolean tryOpenFile(File f, String fileName) {
        if (f == null || !f.exists() || fileName == null || !fileName.toLowerCase().endsWith(EXTENSION)) return false;
        JSONObject look = null;
        if (f.length() <= MAX_FILE) {
            try (FileInputStream in = new FileInputStream(f)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                look = check(out.toString("UTF-8"));
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        BaseFragment fragment = LaunchActivity.getSafeLastFragment();
        if (look == null || fragment == null) SladkiyFeatures.toast("Не получилось прочитать вид");
        else org.telegram.ui.SladkiyLookActivity.preview(fragment, look, null);
        return true;
    }
}

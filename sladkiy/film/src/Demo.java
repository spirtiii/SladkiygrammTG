package sgfilm;

import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.TextView;
import org.telegram.messenger.*;
import org.telegram.tgnet.*;
import org.telegram.tgnet.tl.TL_update;
import org.telegram.ui.*;
import org.telegram.ui.ActionBar.*;
import org.telegram.ui.Cells.*;
import org.telegram.ui.Components.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Съёмка ролика: придуманные чаты в настоящем приложении. Сообщения приходят тем же путём, что и с сервера. */
public class Demo {
    static final int A = 0;
    static final long ME = 700000001L;
    // id, имя, картинка: питомец темы или рисунок темы
    static final Object[][] PEOPLE = {
        {700000002L, "Марина Ким", "p:sakura"}, {700000003L, "Лёша", "p:space"}, {700000004L, "Тимур", "p:neon"}, {700000005L, "Мама", "p:strawberry"},
        {700000006L, "Соня", "p:lavender"}, {700000007L, "Артём", "p:ocean"}, {700000008L, "Даша", "p:halloween"}, {700000009L, "Кирилл", "p:matcha"}};
    /** Их нет в контактах: собеседник из Германии, двойник Марины и «поддержка». */
    static final Object[][] STRANGERS = {{700000010L, "Йонас", "p:desert"}, {700000011L, "Марина Ким", "p:sakura"}, {700000012L, "Telegram Support", null}, {777000L, "Telegram", null}};
    static final long GROUP = 900000001L, GROUP2 = 900000002L;

    static Field field(Class<?> c, String n) throws Exception {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) try { Field f = k.getDeclaredField(n); f.setAccessible(true); return f; } catch (NoSuchFieldException ignore) {}
        throw new NoSuchFieldException(c + "." + n);
    }
    static Object get(Object o, String n) throws Exception { return field(o instanceof Class ? (Class<?>) o : o.getClass(), n).get(o instanceof Class ? null : o); }
    static void set(Object o, String n, Object v) throws Exception { field(o instanceof Class ? (Class<?>) o : o.getClass(), n).set(o instanceof Class ? null : o, v); }
    static Object call0(Object o, String n) { try { return o.getClass().getMethod(n).invoke(o); } catch (Throwable e) { return "" + e; } }
    static Object call(Object o, Class<?> c, String n, Object... a) throws Exception {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) for (Method m : k.getDeclaredMethods()) if (m.getName().equals(n) && m.getParameterCount() == a.length) { m.setAccessible(true); return m.invoke(o, a); }
        throw new NoSuchMethodException(c + "." + n);
    }

    static File out() { File f = new File(ApplicationLoader.applicationContext.getExternalFilesDir(null), "film"); f.mkdirs(); return f; }
    static Bitmap art(String name) throws Exception { try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("sladkiy_themes/" + name + ".webp")) { return BitmapFactory.decodeStream(in); } }
    static SladkiyThemes.Sweet sweet(String id) { for (SladkiyThemes.Sweet s : SladkiyThemes.ALL) if (s.art.equals(id)) return s; return null; }

    /** Аватарка: питомец темы на её рисунке. */
    static Bitmap avatar(String what) throws Exception {
        String id = what.substring(2); Bitmap b = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Paint p = new Paint(3);
        Bitmap w = art(id); int side = w.getWidth(); int y = (w.getHeight() - side) / 3; c.drawBitmap(w, new Rect(0, y, side, y + side), new Rect(0, 0, 320, 320), p);
        if (what.startsWith("p:")) {
            Bitmap f = (Bitmap) call(null, SladkiyPet.class, "face", call(null, SladkiyPet.class, "neighbour", id, 0)); if (f != null) c.drawBitmap(f, null, new Rect(30, 40, 290, 300), p);
        }
        return b;
    }
    static void jpg(Bitmap b, String name) throws Exception {
        for (int d : new int[]{FileLoader.MEDIA_DIR_CACHE, FileLoader.MEDIA_DIR_IMAGE}) { File f = new File(FileLoader.getDirectory(d), name); f.getParentFile().mkdirs(); try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 93, o); } }
    }
    static TLRPC.TL_userProfilePhoto face(long id, String what) throws Exception {
        TLRPC.TL_userProfilePhoto p = new TLRPC.TL_userProfilePhoto(); p.photo_id = id; p.dc_id = 2;
        p.photo_small = new TLRPC.TL_fileLocationToBeDeprecated(); p.photo_small.volume_id = -id; p.photo_small.local_id = 'a';
        p.photo_big = new TLRPC.TL_fileLocationToBeDeprecated(); p.photo_big.volume_id = -id; p.photo_big.local_id = 'c';
        Bitmap b = avatar(what); jpg(b, -id + "_97.jpg"); jpg(b, -id + "_99.jpg"); return p;
    }
    static TLRPC.TL_user person(long id, String name, String what) throws Exception {
        TLRPC.TL_user u = new TLRPC.TL_user(); u.id = id; u.first_name = name; u.access_hash = id; u.flags = 1 | 2 | (what == null ? 0 : 32); if (what != null) u.photo = face(id, what);
        u.status = new TLRPC.TL_userStatusOnline(); u.status.expires = (int) (System.currentTimeMillis() / 1000) + 86400; u.flags |= 64;
        if (id != ME) { u.contact = true; u.mutual_contact = true; u.phone = ""; } else { u.self = true; u.phone = "10000000000"; u.flags |= 16; } return u;
    }
    static ArrayList<TLRPC.User> users() throws Exception { ArrayList<TLRPC.User> l = new ArrayList<>(); l.add(person(ME, "Я", "a:candy")); for (Object[] p : PEOPLE) l.add(person((Long) p[0], (String) p[1], (String) p[2]));
        for (Object[] p : STRANGERS) { TLRPC.TL_user u = person((Long) p[0], (String) p[1], (String) p[2]); if (u.id != (Long) STRANGERS[0][0]) { u.contact = u.mutual_contact = false; } if (u.id == 777000L) u.verified = true; l.add(u); } return l; }
    static File pic(String name) { return new File(out(), "ph/" + name + ".jpg"); }
    /** Снимок файлом, как есть, без обрезки. */
    static void real(TLRPC.TL_message m, String name) throws Exception {
        Bitmap b = BitmapFactory.decodeFile(pic(name).getPath()); int w = b.getWidth(), h = b.getHeight(); long id = 5000000 + m.id; TLRPC.TL_photo p = new TLRPC.TL_photo(); p.id = id; p.access_hash = id; p.file_reference = new byte[0]; p.date = m.date; p.dc_id = 2;
        for (String t : new String[]{"m", "x", "y"}) { TLRPC.TL_photoSize z = new TLRPC.TL_photoSize(); float k = t.equals("m") ? .25f : t.equals("x") ? .62f : 1; z.type = t; z.w = (int) (w * k); z.h = (int) (h * k); z.size = 90000; z.location = new TLRPC.TL_fileLocationToBeDeprecated(); z.location.volume_id = -id; z.location.local_id = t.charAt(0); z.location.dc_id = 2; p.sizes.add(z); jpg(Bitmap.createScaledBitmap(b, z.w, z.h, true), -id + "_" + (int) t.charAt(0) + ".jpg"); }
        TLRPC.TL_messageMediaPhoto mm = new TLRPC.TL_messageMediaPhoto(); mm.photo = p; mm.flags = 1; m.media = mm; m.flags |= 512;
    }
    static void png(Bitmap b, String name) throws Exception { try (FileOutputStream x = new FileOutputStream(new File(out(), name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, x); } }
    static final java.util.concurrent.ConcurrentHashMap<String, String> GOT = new java.util.concurrent.ConcurrentHashMap<>();
    static View byClass(String n) throws Exception { ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); for (View v : o) if (v.getClass().getSimpleName().equals(n)) return v; return null; }
    static String word(Throwable e) { StringWriter w = new StringWriter(); e.printStackTrace(new PrintWriter(w)); return "ОШИБКА " + w.toString().substring(0, Math.min(700, w.toString().length())); }
    static ArrayList<TLRPC.Chat> chats() throws Exception {
        ArrayList<TLRPC.Chat> l = new ArrayList<>(); long[] id = {GROUP, GROUP2}; String[] n = {"Едем на море", "Кино по пятницам"}, w = {"a:sunset", "a:tokyo"};
        for (int i = 0; i < 2; i++) { TLRPC.TL_chat c = new TLRPC.TL_chat(); c.id = id[i]; c.title = n[i]; c.participants_count = 6; c.date = now(); c.version = 1; c.default_banned_rights = new TLRPC.TL_chatBannedRights(); c.flags = 1 << 18;
            TLRPC.TL_chatPhoto p = new TLRPC.TL_chatPhoto(); p.photo_id = id[i]; p.dc_id = 2; p.photo_small = new TLRPC.TL_fileLocationToBeDeprecated(); p.photo_small.volume_id = -id[i]; p.photo_small.local_id = 'a'; p.photo_big = new TLRPC.TL_fileLocationToBeDeprecated(); p.photo_big.volume_id = -id[i]; p.photo_big.local_id = 'c';
            Bitmap b = avatar(w[i]); jpg(b, -id[i] + "_97.jpg"); jpg(b, -id[i] + "_99.jpg"); c.photo = p; l.add(c); }
        return l;
    }
    static int now() { return (int) (System.currentTimeMillis() / 1000); }

    static int next() { android.content.SharedPreferences p = ApplicationLoader.applicationContext.getSharedPreferences("film", 0); int n = p.getInt("id", 1000) + 1; p.edit().putInt("id", n).commit(); return n; }
    /** dialog > 0 — человек, < 0 — группа. from 0 — я. */
    static TLRPC.TL_message msg(long dialog, long from, String text, int date) {
        TLRPC.TL_message m = new TLRPC.TL_message(); m.id = next(); m.message = text; m.date = date; m.out = from == 0; m.flags = 256 | (m.out ? 2 : 0);
        m.from_id = new TLRPC.TL_peerUser(); m.from_id.user_id = m.out ? ME : from; if (dialog > 0) { m.peer_id = new TLRPC.TL_peerUser(); m.peer_id.user_id = dialog; } else { m.peer_id = new TLRPC.TL_peerChat(); m.peer_id.chat_id = -dialog; }
        m.media = new TLRPC.TL_messageMediaEmpty(); m.dialog_id = dialog; m.unread = true; return m;
    }
    static void photo(TLRPC.TL_message m, String art, int w, int h, float top) throws Exception {
        long id = 5000000 + m.id; Bitmap s = art(art); Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); int sh = s.getWidth() * h / w, y = (int) ((s.getHeight() - sh) * top); new Canvas(b).drawBitmap(s, new Rect(0, y, s.getWidth(), y + sh), new Rect(0, 0, w, h), new Paint(3));
        TLRPC.TL_photo p = new TLRPC.TL_photo(); p.id = id; p.access_hash = id; p.file_reference = new byte[0]; p.date = m.date; p.dc_id = 2;
        for (String t : new String[]{"m", "x", "y"}) { TLRPC.TL_photoSize z = new TLRPC.TL_photoSize(); float k = t.equals("m") ? .25f : t.equals("x") ? .62f : 1; z.type = t; z.w = (int) (w * k); z.h = (int) (h * k); z.size = 90000; z.location = new TLRPC.TL_fileLocationToBeDeprecated(); z.location.volume_id = -id; z.location.local_id = t.charAt(0); z.location.dc_id = 2; p.sizes.add(z); jpg(Bitmap.createScaledBitmap(b, z.w, z.h, true), -id + "_" + (int) t.charAt(0) + ".jpg"); }
        TLRPC.TL_messageMediaPhoto mm = new TLRPC.TL_messageMediaPhoto(); mm.photo = p; mm.flags = 1; m.media = mm; m.flags |= 512;
    }
    static TLRPC.TL_document file(TLRPC.TL_message m, String mime, File from, int dir, String ext) throws Exception {
        TLRPC.TL_document d = new TLRPC.TL_document(); d.id = 6000000 + m.id; d.access_hash = d.id; d.file_reference = new byte[0]; d.date = m.date; d.mime_type = mime; d.size = from.length(); d.dc_id = 2;
        for (int k : new int[]{dir, FileLoader.MEDIA_DIR_DOCUMENT, FileLoader.MEDIA_DIR_CACHE}) { File to = new File(FileLoader.getDirectory(k), "2_" + d.id + ext); to.getParentFile().mkdirs(); AndroidUtilities.copyFile(from, to); }
        TLRPC.TL_messageMediaDocument mm = new TLRPC.TL_messageMediaDocument(); mm.document = d; mm.flags = 1; m.media = mm; m.flags |= 512; return d;
    }
    static void voice(TLRPC.TL_message m, int seconds) throws Exception {
        TLRPC.TL_document d = file(m, "audio/ogg", new File(out(), "voice.ogg"), FileLoader.MEDIA_DIR_AUDIO, ".ogg"); TLRPC.TL_documentAttributeAudio a = new TLRPC.TL_documentAttributeAudio(); a.voice = true; a.duration = seconds; a.flags = 1024 | 4;
        byte[] wave = new byte[63]; Random r = new Random(m.id); int bit = 0; for (int i = 0; i < 100; i++) { int v = (int) (31 * Math.min(1, Math.abs(Math.sin(i * .33) * Math.cos(i * .09)) * .85 + r.nextFloat() * .22)); int q = bit / 8, o = bit % 8; wave[q] |= (byte) (v << o); if (o > 3) wave[q + 1] |= (byte) (v >> (8 - o)); bit += 5; } a.waveform = wave; d.attributes.add(a); m.media.voice = true;
    }
    static void music(TLRPC.TL_message m, String title, String artist, int seconds) throws Exception {
        TLRPC.TL_document d = file(m, "audio/mpeg", new File(out(), "song.mp3"), FileLoader.MEDIA_DIR_DOCUMENT, ".mp3"); TLRPC.TL_documentAttributeAudio a = new TLRPC.TL_documentAttributeAudio(); a.title = title; a.performer = artist; a.duration = seconds; a.flags = 3; d.attributes.add(a);
        TLRPC.TL_documentAttributeFilename f = new TLRPC.TL_documentAttributeFilename(); f.file_name = title + ".mp3"; d.attributes.add(f);
    }
    static void push(ArrayList<TLRPC.Message> list) {
        ArrayList<TLRPC.Update> u = new ArrayList<>(); for (TLRPC.Message m : list) { TL_update.TL_updateNewMessage n = new TL_update.TL_updateNewMessage(); n.message = m; u.add(n); }
        MessagesController.getInstance(A).processUpdateArray(u, null, null, false, now());
    }
    static void push(TLRPC.Message m) { ArrayList<TLRPC.Message> l = new ArrayList<>(); l.add(m); push(l); }
    static void one(TLRPC.Update u) { ArrayList<TLRPC.Update> l = new ArrayList<>(); l.add(u); MessagesController.getInstance(A).processUpdateArray(l, null, null, false, now()); }
    static void readAll(long dialog, int max) {
        TL_update.TL_updateReadHistoryOutbox o = new TL_update.TL_updateReadHistoryOutbox(); TL_update.TL_updateReadHistoryInbox i = new TL_update.TL_updateReadHistoryInbox(); TLRPC.Peer p;
        if (dialog > 0) { p = new TLRPC.TL_peerUser(); p.user_id = dialog; } else { p = new TLRPC.TL_peerChat(); p.chat_id = -dialog; } o.peer = p; o.max_id = max; i.peer = p; i.max_id = max; one(o); one(i);
    }

    static final String[][] TALK = { // о чём говорит главный чат, ! — моё
        {"Привет", "!Привет-привет", "Как прошла неделя?", "!Быстро. Уже хочу отпуск", "Вот и я о том же", "!Куда на этот раз?", "Есть одна мысль", "!Слушаю", "Помнишь тот домик у озера?", "!Конечно помню", "Там освободились выходные", "!Да ладно", "Честно, проверила утром", "!Беру плед и чай", "А я камеру", "!И настолки не забудь", "Уже в сумке", "!Во сколько поезд?", "В 9:40, вагон 5", "!Отлично, успеваем"},
        {"Смотри, какой там закат", "!Вау, это правда оттуда?", "Да, вчера сняли", "!Всё, я собираю вещи"}};
    static void fill() throws Exception {
        int t = now() - 86400; long mar = (Long) PEOPLE[0][0]; ArrayList<TLRPC.Message> l = new ArrayList<>();
        for (int i = 0; i < 24; i++) { String s = TALK[0][i % TALK[0].length]; l.add(msg(mar, s.startsWith("!") ? 0 : mar, s.replace("!", ""), t + i * 60)); }
        int n = now() - 3000; TLRPC.TL_message p = msg(mar, mar, "Смотри, какой там закат", n); photo(p, "sunset", 1200, 860, .72f); l.add(p); l.add(msg(mar, 0, "Вау, это правда оттуда?", n + 60)); l.add(msg(mar, mar, "Да, вчера сняли", n + 120));
        TLRPC.TL_message v = msg(mar, mar, "", n + 180); voice(v, 14); l.add(v); l.add(msg(mar, 0, "Всё, я собираю вещи", n + 260)); push(l); readAll(mar, l.get(l.size() - 1).id);
        Object[][] last = {{1, "Скинь фотки с дачи", 0}, {2, "Го сегодня в игру?", 2}, {3, "Шарф не забудь", 0}, {4, "Билеты у меня", 1}, {5, "Какая же красивая тема", 0}, {6, "Я уже у входа", 3}, {7, "Рецепт прислать?", 0}};
        for (Object[] q : last) { long id = (Long) PEOPLE[(Integer) q[0]][0]; int c = (Integer) q[2], d = now() - 900 - 700 * (Integer) q[0]; l = new ArrayList<>(); TLRPC.TL_message a = msg(id, 0, "Договорились", d - 4000); l.add(a); push(l); readAll(id, a.id); l = new ArrayList<>(); for (int i = 1; i < c; i++) l.add(msg(id, id, "Смотри", d - 60 * (c - i))); l.add(msg(id, id, (String) q[1], d)); push(l); if (c == 0) readAll(id, l.get(l.size() - 1).id); }
        for (int g = 0; g < 2; g++) { long d = -(g == 0 ? GROUP : GROUP2); l = new ArrayList<>(); String[][] w = {{"Кто берёт машину?", "Я за рулём", "Тогда я беру плейлист"}, {"Что смотрим?", "Голосуем до вечера"}}; for (int i = 0; i < w[g].length; i++) l.add(msg(d, (Long) PEOPLE[1 + i + g][0], w[g][i], now() - 500 - g * 2500 + i * 40)); push(l); if (g == 1) readAll(d, l.get(l.size() - 1).id); }
        for (Object[] s : new Object[][]{{"Подожди меня", "Комната 12", 146}, {"Ночные огни", "Синий Кит", 146}, {"Солнечный ветер", "Тихий двор", 146}}) { TLRPC.TL_message m = msg(ME, 0, "", now() - 90000); music(m, (String) s[0], (String) s[1], (Integer) s[2]); m.out = true; push(m); }
    }

    static void touch(View v, long down, int what, float x, float y) { MotionEvent e = MotionEvent.obtain(down, android.os.SystemClock.uptimeMillis(), what, x, y, 0); e.setSource(InputDevice.SOURCE_TOUCHSCREEN); v.dispatchTouchEvent(e); e.recycle(); }
    static LaunchActivity act() { return LaunchActivity.instance; }
    static BaseFragment top() { return LaunchActivity.getLastFragment(); }
    static ChatActivity chat() { return (ChatActivity) top(); }
    static void walk(View v, ArrayList<View> o) { if (v == null || v.getVisibility() != View.VISIBLE) return; o.add(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), o); }
    static List<View> roots() throws Exception { Object g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null); return (List<View>) get(g, "mViews"); }
    static String rect(View v) { int[] p = new int[2]; v.getLocationOnScreen(p); return p[0] + "," + p[1] + "," + v.getWidth() + "," + v.getHeight(); }
    static CharSequence textOf(View v) { try { if (v instanceof TextView) return ((TextView) v).getText(); if (v instanceof SimpleTextView) return ((SimpleTextView) v).getText(); if (v instanceof AnimatedTextView) return ((AnimatedTextView) v).getText(); return v.getContentDescription(); } catch (Throwable e) { return null; } }

    static void redraw() throws Exception { ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); for (View v : o) if (v instanceof SladkiyCameraPicker.Row) ((SladkiyCameraPicker.Row) v).update(); }

    static BaseFragment screen(String n) throws Exception {
        if (n.startsWith("page")) return new SladkiySettingsActivity(Integer.parseInt(n.substring(4)));
        Class<?> c = Class.forName("org.telegram.ui." + n); for (Constructor<?> k : c.getConstructors()) { Class<?>[] t = k.getParameterTypes(); if (t.length == 0) return (BaseFragment) k.newInstance(); }
        for (Constructor<?> k : c.getConstructors()) if (k.getParameterCount() == 1 && k.getParameterTypes()[0] == long.class) return (BaseFragment) k.newInstance(0L); throw new Exception("нет конструктора " + n);
    }

    public static String run(String cmd, String arg) {
        try { String r = go(cmd, arg); return r == null ? "ok" : r; } catch (Throwable e) { StringWriter w = new StringWriter(); e.printStackTrace(new PrintWriter(w)); return "ОШИБКА " + w; }
    }
    static String go(String cmd, String arg) throws Throwable {
        ConnectionsManager cm = ConnectionsManager.getInstance(A);
        switch (cmd) {
            case "login": {
                ArrayList<TLRPC.User> u = users(); UserConfig c = UserConfig.getInstance(A); c.setCurrentUser(u.get(0)); c.setDialogsLoadOffset(0, Integer.MAX_VALUE, 0, 0, 0, 0, 0); c.setDialogsLoadOffset(1, Integer.MAX_VALUE, 0, 0, 0, 0, 0); c.contactsSavedCount = 0; c.saveConfig(true);
                MessagesController.getInstance(A).putUsers(u, false); MessagesController.getInstance(A).putChats(chats(), false); MessagesStorage.getInstance(A).putUsersAndChats(u, chats(), true, true); SerializedData d = new SerializedData(); u.get(0).serializeToStream(d); UserConfig.getInstance(A).getPreferences().edit().putString("user", android.util.Base64.encodeToString(d.toByteArray(), 0)).putInt("selectedAccount", 0).putBoolean("syncContacts", false).commit();
                MessagesController.getGlobalMainSettings().edit().putBoolean("intro_shown", true).commit(); MessagesController.getInstance(A).getMainSettings().edit().putBoolean("storyhint", false).commit(); return "вошли " + UserConfig.getInstance(A).isClientActivated();
            }
            case "prefs": { // чистый экран: без ночного режима по расписанию, все красоты включены
                Theme.selectedAutoNightType = Theme.AUTO_NIGHT_TYPE_NONE; Theme.saveAutoNightThemeConfig(); SharedConfig.overrideDevicePerformanceClass(SharedConfig.PERFORMANCE_CLASS_HIGH); LiteMode.setAllFlags(LiteMode.PRESET_HIGH);
                return LiteMode.getValue() + " " + SharedConfig.getDevicePerformanceClass();
            }
            case "langs": LocaleController.getInstance().loadRemoteLanguages(A, false); return "" + LocaleController.getInstance().remoteLanguages.size();
            case "ru": { for (LocaleController.LocaleInfo i : LocaleController.getInstance().remoteLanguages) if (i.shortName.equals("ru")) { LocaleController.getInstance().applyLanguage(i, true, false, false, true, A, null); return i.name; } return "нет русского"; }
            case "langis": { LocaleController.LocaleInfo i = LocaleController.getInstance().getCurrentLocaleInfo(); return (i == null ? "-" : i.getKey()) + " " + LocaleController.getServerString("Online") + " " + LocaleController.getServerString("TypeMessage"); }
            case "people": MessagesController.getInstance(A).putUsers(users(), false); MessagesController.getInstance(A).putChats(chats(), false);
                for (Object[] p : PEOPLE) { long id = (Long) p[0]; ContactsController c = ContactsController.getInstance(A); if (c.contactsDict.containsKey(id)) continue; TLRPC.TL_contact t = new TLRPC.TL_contact(); t.user_id = id; t.mutual = true; c.contacts.add(t); c.contactsDict.put(id, t); } return "контактов " + ContactsController.getInstance(A).contacts.size();
            // ---------- 13.0 ----------
            case "models": { // переводчик на телефоне: язык скачивается один раз, пока есть сеть
                for (String l : new String[]{"de", "fr"}) if (!GOT.containsKey("язык " + l)) { GOT.put("язык " + l, "жду"); SladkiyTranslate.onDevice(l.equals("de") ? "Guten Tag" : "Bonjour", l, "ru", t -> GOT.put("язык " + l, t == null ? "нет" : t)); } return GOT.toString(); }
            case "nohints": { for (HintsController.Hint h : HintsController.Hint.values()) for (int i = 0; i < 40 && h.show(); i++) h.increment(); SharedConfig.scheduledHintShows = SharedConfig.scheduledOrNoSoundHintShows = 9; SharedConfig.lockRecordAudioVideoHint = 3; return null; }
            case "motion": { String[] p = arg.split("="); SladkiyMotion.set(p[0], Integer.parseInt(p[1])); return null; }
            case "guard": { SladkiyFeatures.put("guard_seen_" + chat().getCurrentUser().id, false); SladkiyGuard.onChat(chat()); return "" + SladkiyGuard.impostor(A, chat().getCurrentUser()); }
            case "phototr": { ActionBarMenuItem m = (ActionBarMenuItem) get(PhotoViewer.getInstance(), "menuItem"); m.closeSubMenu(); call(PhotoViewer.getInstance(), PhotoViewer.class, "sgTranslatePhoto"); return null; }
            case "got": return GOT.toString();
            case "forget": GOT.clear(); return null;
            case "translate": { // тот же вызов, что и у кнопки «Перевести текст на фото»; картинку с переводом сохраняем
                GOT.put("перевод " + arg, "жду"); SladkiyPhotoText.translate(pic(arg).getPath(), null, (b, why) -> { try { if (b != null) png(b, "tr-" + arg); GOT.put("перевод " + arg, b == null ? "нет: " + why : "готово " + b.getWidth() + "x" + b.getHeight()); } catch (Throwable e) { GOT.put("перевод " + arg, word(e)); } }); return null; }
            case "cleanfile": { GOT.put("чисто " + arg, "жду"); new Thread(() -> { try { Bitmap b = BitmapFactory.decodeFile(pic(arg).getPath()); long t = System.currentTimeMillis(); ArrayList<SladkiyClean.Spot> l = SladkiyClean.find(b); png(SladkiyClean.clean(b, l), "clean-" + arg); GOT.put("чисто " + arg, "пятен " + l.size() + " " + SladkiyClean.names(l) + " за " + (System.currentTimeMillis() - t)); } catch (Throwable e) { GOT.put("чисто " + arg, word(e)); } }).start(); return null; }
            case "editor": { // тот же редактор, что открывается после выбора фото в галерее
                File f = pic(arg); BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.getPath(), o); MediaController.PhotoEntry e = new MediaController.PhotoEntry(0, 1, System.currentTimeMillis(), f.getPath(), 0, false, o.outWidth, o.outHeight, f.length()); ArrayList<Object> l = new ArrayList<>(); l.add(e);
                PhotoViewer.getInstance().setParentActivity(top()); return "" + PhotoViewer.getInstance().openPhotoForSelect(l, 0, 0, false, new PhotoViewer.EmptyPhotoViewerProvider() {}, chat()); }
            case "viewermenu": { call(get(PhotoViewer.getInstance(), "menuItem"), ActionBarMenuItem.class, "toggleSubMenu"); return null; }
            case "closephoto": PhotoViewer.getInstance().closePhoto(false, false); return null;
            case "photoat": { ArrayList<View> o = new ArrayList<>(); walk(chat().getChatListView(), o); String s = "нет фото"; for (View v : o) if (v instanceof ChatMessageCell && ((ChatMessageCell) v).getMessageObject().isPhoto()) { ImageReceiver i = ((ChatMessageCell) v).getPhotoImage(); int[] at = new int[2]; v.getLocationOnScreen(at); s = (int) (at[0] + i.getCenterX()) + "," + (int) (at[1] + i.getCenterY()) + "," + (int) i.getImageWidth() + "," + (int) i.getImageHeight(); } return s; }
            case "field": { String[] q = arg.split("\\|"); return rect((View) get(q[0].equals("PhotoViewer") ? PhotoViewer.getInstance() : chat(), q[1])); }
            case "link": org.telegram.messenger.browser.Browser.openUrl(act(), arg); return null;
            case "cap": { String[] p = arg.split("\\|", 3); View v = byClass("SladkiyCaptionsView"); if (v == null) return "нет плашки"; call(v, v.getClass(), "say", Long.parseLong(p[0]), p[2], p[1].equals("1")); return rect(v); }
            case "icons": SladkiyIconSheet.show(top(), null); return null;
            case "icon": LauncherIconController.setIcon(LauncherIconController.LauncherIcon.valueOf(arg)); return "" + LauncherIconController.current();
            case "say13": { // короткие чаты под каждую новую тему: рисунок виден целиком
                String[][] w = {{"park", "Мы уже в парке!", "!Займи очередь на горки", "Беги, тут салют"}, {"jungle", "Слышишь водопад?", "!И птиц тоже", "Звук темы, представь"}, {"cafe", "Твой кофе остывает", "!Две минуты!", "Печенье тоже ждёт"}, {"pixel", "Побил мой рекорд?", "!На двадцать конфет", "Реванш!"}, {"castle", "Куда едем летом?", "!Вот в такой замок", "Уже пакую чемодан"}};
                for (int i = 0; i < w.length; i++) if (w[i][0].equals(arg)) { long d = (Long) PEOPLE[1 + i][0]; int t = now() - 200; ArrayList<TLRPC.Message> l = new ArrayList<>(); for (int k = 1; k < w[i].length; k++) l.add(msg(d, w[i][k].startsWith("!") ? 0 : d, w[i][k].replaceFirst("!", ""), t + k * 20)); TLRPC.TL_message v = msg(d, 0, "", t + 90); voice(v, 9); l.add(v); push(l); readAll(d, l.get(l.size() - 1).id); return "" + d; } return "нет"; }
            case "fill": fill(); return null;
            case "online": set(cm, "connectionState", ConnectionsManager.ConnectionStateConnected); AccountInstance.getInstance(A).getNotificationCenter().postNotificationName(NotificationCenter.didUpdateConnectionState); return "" + cm.getConnectionState();
            case "theme": SladkiyThemes.apply(sweet(arg), null); return SladkiyThemes.currentName();
            case "plain": { Theme.ThemeInfo i = Theme.getTheme(arg); NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needSetDayNightTheme, i, false, null, -1); return i.name; }
            case "themes": { StringBuilder s = new StringBuilder(); for (SladkiyThemes.Sweet w : SladkiyThemes.ALL) s.append(w.art).append(' '); return s.toString(); }
            // ---------- ролик про все функции ----------
            case "stats": SladkiyExtras.showStats(A, Long.parseLong(arg)); return null;
            case "recap": SladkiySummary.showForChat(chat(), (ArrayList<MessageObject>) get(chat(), "messages"), 0, 0, 0); return null;
            case "profile": { Bundle b = new Bundle(); b.putLong("user_id", Long.parseLong(arg)); act().presentFragment(new ProfileActivity(b)); return null; }
            case "shotpic": { ArrayList<MessageObject> all = (ArrayList<MessageObject>) get(chat(), "messages"), l = new ArrayList<>(); for (MessageObject m : all) if (m.getId() > 0 && l.size() < Integer.parseInt(arg)) l.add(0, m); SladkiyShotActivity.open(chat(), l); return "" + l.size(); }
            case "callpanel": { Object p = get(get(VoIPFragment.class, "instance"), "sgPanel"); call(p, p.getClass(), "toggle"); return rect((View) p); }
            case "calltab": { Object p = get(get(VoIPFragment.class, "instance"), "sgPanel"); call(p, p.getClass(), "select", Integer.parseInt(arg)); return rect((View) p); }
            case "split": { java.lang.reflect.Method m = SladkiySplitActivity.class.getDeclaredMethod("start", android.app.Activity.class, ChatActivity.class, long.class); m.setAccessible(true); m.invoke(null, act(), chat(), Long.parseLong(arg)); return null; }
            case "pinall": { MessagesController mc = MessagesController.getInstance(A); int n = 0; for (TLRPC.Dialog d : new ArrayList<>(mc.getDialogs(0))) if (mc.pinDialog(d.id, true, null, -1)) n++; return "" + n; }
            case "blur": SladkiyFeatures.blur(act(), "1".equals(arg)); return null;
            case "open": act().presentFragment(screen(arg)); return null;
            case "chat": { Bundle b = new Bundle(); long id = Long.parseLong(arg); if (id > 0) b.putLong("user_id", id); else b.putLong("chat_id", -id); act().presentFragment(new ChatActivity(b)); return null; }
            case "back": if (act().getActionBarLayout().getFragmentStack().size() < 2 && !AndroidUtilities.isTablet()) return "некуда"; top().finishFragment(); return null;
            case "home": while (act().getActionBarLayout().getFragmentStack().size() > 1) act().getActionBarLayout().removeFragmentFromStack(act().getActionBarLayout().getFragmentStack().size() - 1); act().getActionBarLayout().rebuildAllFragmentViews(true, true); return null;
            case "in": case "out": { String[] p = arg.split("\\|", 2); long d = Long.parseLong(p[0]); TLRPC.TL_message m = msg(d, cmd.equals("in") ? (d > 0 ? d : (Long) PEOPLE[1][0]) : 0, p[1], now()); push(m); return "" + m.id; }
            case "photo": { String[] p = arg.split("\\|"); long d = Long.parseLong(p[0]); TLRPC.TL_message m = msg(d, d, p.length > 2 ? p[2] : "", now()); if (pic(p[1]).exists()) real(m, p[1]); else photo(m, p[1], 1200, 860, .7f); push(m); return "" + m.id; }
            case "voice": { long d = Long.parseLong(arg); TLRPC.TL_message m = msg(d, 0, "", now()); voice(m, 14); push(m); return "" + m.id; }
            case "typing": { TL_update.TL_updateUserTyping u = new TL_update.TL_updateUserTyping(); u.user_id = Long.parseLong(arg); u.action = new TLRPC.TL_sendMessageTypingAction(); one(u); return null; }
            case "delete": { TL_update.TL_updateDeleteMessages u = new TL_update.TL_updateDeleteMessages(); for (String s : arg.split(",")) u.messages.add(Integer.parseInt(s.trim())); one(u); return null; }
            case "edit": { String[] p = arg.split("\\|", 3); long d = Long.parseLong(p[0]); TLRPC.TL_message m = msg(d, d, p[2], now()); m.id = Integer.parseInt(p[1]); m.edit_date = now(); m.flags |= 32768; TL_update.TL_updateEditMessage u = new TL_update.TL_updateEditMessage(); u.message = m; one(u); return null; }
            case "read": readAll(Long.parseLong(arg), 100000000); return null;
            case "flag": { String[] p = arg.split("="); if (p[1].matches("-?\\d+")) SladkiyFeatures.put(p[0], Integer.parseInt(p[1])); else SladkiyFeatures.put(p[0], p[1].equals("true")); return null; }
            case "conf": { String[] p = arg.split("="); set(SladkiyConfig.class, p[0], p[1].equals("true")); SladkiyConfig.save(); return null; }
            case "swipe": { // палец по часам приложения: x1,y1,x2,y2,мс[,сколько подержать]. Касания от системы приходят с настоящим временем и в замедленном приложении копятся
                String[] p = arg.split(","); float x1 = Float.parseFloat(p[0]), y1 = Float.parseFloat(p[1]), x2 = Float.parseFloat(p[2]), y2 = Float.parseFloat(p[3]); long ms = Long.parseLong(p[4]), hold = p.length > 5 ? Long.parseLong(p[5]) : 0;
                View r = null; for (View v : roots()) if (v.isShown() && v.getWidth() > 0 && (v.hasWindowFocus() || r == null)) r = v; final View root = r; int[] at = new int[2]; root.getLocationOnScreen(at); final long down = android.os.SystemClock.uptimeMillis();
                touch(root, down, MotionEvent.ACTION_DOWN, x1 - at[0], y1 - at[1]);
                float[] last = {0}; Runnable[] go = {null}; go[0] = () -> { // не аниматором: на неподвижном экране в замедленном приложении он засыпает
                    long t = android.os.SystemClock.uptimeMillis() - down; root.invalidate(); if (t >= ms + hold) { touch(root, down, MotionEvent.ACTION_UP, x2 - at[0], y2 - at[1]); return; }
                    float k = Math.max(0, (t - hold) / (float) ms); k = k * k * (3 - 2 * k); if (k != last[0]) { last[0] = k; touch(root, down, MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * k - at[0], y1 + (y2 - y1) * k - at[1]); } AndroidUtilities.runOnUIThread(go[0], 6); };
                AndroidUtilities.runOnUIThread(go[0], 6); return root.getClass().getSimpleName(); }
            case "pump": { boolean was = pumping; pumping = !"0".equals(arg); if (pumping && !was) pump(); return null; }
            case "click": { // то же, что нажатие на строку списка
                ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); for (View v : o) { CharSequence t = textOf(v); if (t == null || !t.toString().contains(arg)) continue; View c = v; while (c != null && !(c.getParent() instanceof RecyclerListView)) c = c.getParent() instanceof View ? (View) c.getParent() : null; if (c == null) continue; RecyclerListView l = (RecyclerListView) c.getParent(); l.clickItem(c, l.getChildAdapterPosition(c)); return "нажато " + rect(c); } return "нет строки"; }
            case "find": { ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); StringBuilder s = new StringBuilder(); for (View v : o) { CharSequence t = textOf(v); if (t != null && t.toString().contains(arg)) s.append(rect(v)).append(' ').append(v.getClass().getSimpleName()).append(' ').append(t).append('\n'); } return s.toString(); }
            case "views": { ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); StringBuilder s = new StringBuilder(); for (View v : o) if (v.getClass().getSimpleName().contains(arg)) s.append(rect(v)).append(' ').append(v.getClass().getSimpleName()).append(' ').append(textOf(v)).append('\n'); return s.toString(); }
            case "text": { ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); StringBuilder s = new StringBuilder(top() + "\n"); for (View v : o) { CharSequence t = textOf(v); if (t != null && t.length() > 0) s.append(rect(v)).append(' ').append(t.toString().replace('\n', ' ')).append('\n'); } return s.toString(); }
            case "cells": { // каждый пузырь отдельной картинкой, как его рисует приложение
                ArrayList<View> o = new ArrayList<>(); walk(chat().getChatListView(), o); StringBuilder s = new StringBuilder(); int n = 0; for (View v : o) if (v instanceof ChatMessageCell) { ChatMessageCell c = (ChatMessageCell) v; float k = 2; Bitmap b = Bitmap.createBitmap((int) (v.getWidth() * k), (int) (v.getHeight() * k), Bitmap.Config.ARGB_8888); Canvas q = new Canvas(b); q.scale(k, k); v.draw(q); File f = new File(out(), arg + "-" + n++ + ".png"); try (FileOutputStream x = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, x); } s.append(f.getName()).append(' ').append(rect(v)).append(' ').append(c.getBackgroundDrawableLeft()).append(',').append(c.getBackgroundDrawableTop()).append(',').append(c.getBackgroundDrawableRight()).append(',').append(c.getBackgroundDrawableBottom()).append(' ').append(c.getMessageObject().messageText).append('\n'); } return s.toString(); }
            case "view": { // любая часть экрана отдельной картинкой: имя|Класс|номер
                String[] p = arg.split("\\|"); ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); int n = p.length > 2 ? Integer.parseInt(p[2]) : 0; for (View v : o) if (v.getClass().getSimpleName().equals(p[1]) && n-- == 0) { Bitmap b = Bitmap.createBitmap(v.getWidth() * 2, v.getHeight() * 2, Bitmap.Config.ARGB_8888); Canvas q = new Canvas(b); q.scale(2, 2); v.draw(q); try (FileOutputStream x = new FileOutputStream(new File(out(), p[0] + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, x); } return rect(v); } return "нет " + p[1]; }
            case "timeline": SladkiyTimeline.toggle(chat()); return null;
            case "tools": SladkiyChatTools.show(chat(), null); return null;
            case "play": { MessageObject pick = null; ArrayList<MessageObject> all = new ArrayList<>(); File song = new File(out(), "song.mp3"); String[][] w = {{"Подожди меня", "Комната 12"}, {"Ночные огни", "Синий Кит"}, {"Солнечный ветер", "Тихий двор"}}; for (String[] q : w) { TLRPC.TL_message m = msg(ME, 0, "", now()); music(m, q[0], q[1], 146); MessageObject x = new MessageObject(A, m, true, true); all.add(x); if (pick == null) pick = x; } MediaController.getInstance().setPlaylist(all, pick, 0, false, null); return "" + MediaController.getInstance().isPlayingMessage(pick); }
            case "stop": MediaController.getInstance().cleanupPlayer(true, true); return null;
            case "seek": MediaController.getInstance().seekToProgress(MediaController.getInstance().getPlayingMessageObject(), Float.parseFloat(arg)); return null;
            case "player": top().showDialog(SladkiyPlayerSheet.create(act(), null)); return null;
            case "eq": SladkiyEqualizerSheet.show(act(), null, () -> {}); return null;
            case "voiceplay": { ArrayList<View> o = new ArrayList<>(); walk(chat().getChatListView(), o); for (int i = o.size() - 1; i >= 0; i--) if (o.get(i) instanceof ChatMessageCell && ((ChatMessageCell) o.get(i)).getMessageObject().isVoice()) return "" + MediaController.getInstance().playMessage(((ChatMessageCell) o.get(i)).getMessageObject()); return "нет голосового"; }
            case "call": { Intent i = new Intent(act(), org.telegram.messenger.voip.VoIPService.class); i.putExtra("user_id", Long.parseLong(arg)); i.putExtra("is_outgoing", true); i.putExtra("start_outgoing_call", true); i.putExtra("video_call", false); i.putExtra("can_video_call", true); i.putExtra("account", A); act().startService(i); return null; }
            case "callshow": VoIPFragment.show(act(), A); return null;
            case "talk": { boolean was = talking; talking = !"0".equals(arg); if (talking && !was) talk(); return null; }
            case "callon": call(org.telegram.messenger.voip.VoIPService.getSharedInstance(), org.telegram.messenger.voip.VoIPService.class, "dispatchStateChanged", org.telegram.messenger.voip.VoIPService.STATE_ESTABLISHED); return null;
            case "vpnadd": { final String[] r = {"жду"}; SladkiyVpn.add(arg, (a, b) -> FileLog.d("sgfilm vpn add " + a + " " + b)); return null; }
            case "vpnon": SladkiyVpn.connect(true); return null;
            case "vpnoff": SladkiyVpn.disconnect(); return null;
            case "vpn": return SladkiyVpn.state() + " " + SladkiyVpn.title() + " | " + SladkiyVpn.note() + " | " + SladkiyVpn.serverName();
            case "year": { // год переписки: столько сообщений, чтобы итоги было что считать
                String[] w = {"Доброе утро ☀️", "Уже бегу 🍬", "Ахаха 😂", "Люблю такие вечера 🍬", "Договорились 👌", "Скоро буду", "Это лучший день 🍬", "Кто за пиццей? 🍕", "Спасибо тебе 💜", "Спокойной ночи 🌙"}; Random r = new Random(5); Calendar c = Calendar.getInstance(); int year = c.get(Calendar.YEAR); int[] per = {90, 120, 104, 150, 210, 260, 300, 280, 190, 170, 220, 240};
                ArrayList<TLRPC.Message> l = new ArrayList<>(); for (int m = 0; m < 12; m++) for (int i = 0; i < per[m]; i++) { c.set(year, m, 1 + r.nextInt(m == 11 ? 22 : 28), 9 + r.nextInt(13), r.nextInt(60)); long who = (Long) PEOPLE[r.nextInt(3) == 0 ? 6 : 7][0]; TLRPC.TL_message x = msg(who, 0, w[r.nextInt(w.length)], (int) (c.getTimeInMillis() / 1000)); x.unread = false; if (r.nextInt(14) == 0) voice(x, 8 + r.nextInt(50)); l.add(x); }
                MessagesStorage.getInstance(A).putMessages(l, true, true, true, 0, 0, 0); return "" + l.size(); }
            case "months": { // чат на целый год, с обеих сторон: для «Машины времени»
                String[] w = {"Доброе утро ☀️", "Уже бегу", "Ахаха 😂", "Люблю такие вечера", "Договорились 👌", "Скоро буду", "Это лучший день", "Кто за пиццей? 🍕", "Спасибо тебе 💜", "Спокойной ночи 🌙"}; Random r = new Random(9); Calendar c = Calendar.getInstance(); int year = c.get(Calendar.YEAR), last = c.get(Calendar.MONTH); int[] per = {40, 65, 52, 80, 120, 150, 185, 170, 95, 70, 110, 60}; long d = Long.parseLong(arg);
                ArrayList<TLRPC.Message> l = new ArrayList<>(); for (int m = 0; m <= last; m++) for (int i = 0; i < per[m]; i++) { c.set(year, m, 1 + r.nextInt(m == last ? 20 : 28), 9 + r.nextInt(13), r.nextInt(60)); TLRPC.TL_message x = msg(d, r.nextInt(2) == 0 ? 0 : d, w[r.nextInt(w.length)], (int) (c.getTimeInMillis() / 1000)); x.unread = false; l.add(x); }
                MessagesStorage.getInstance(A).putMessages(l, true, true, true, 0, 0, 0); return "" + l.size(); }
            case "rail": { ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); for (View v : o) if (v instanceof SladkiyTimeline) { RectF q = (RectF) get(v, "rail"); int[] at = new int[2]; v.getLocationOnScreen(at); return (int) (at[0] + q.left) + "," + (int) (at[1] + q.top) + "," + (int) q.width() + "," + (int) q.height() + " месяцев " + ((java.util.List<?>) get(v, "months")).size(); } return ""; }
            case "short": { // короткий чат для показа тем: рисунок виден целиком
                long d = (Long) PEOPLE[1][0]; int t = now() - 240; ArrayList<TLRPC.Message> l = new ArrayList<>(); String[] w = {"Это что за тема?", "!SladkiyGram", "Она ещё и двигается", "!Ага, всё живое"}; for (int i = 0; i < w.length; i++) l.add(msg(d, w[i].startsWith("!") ? 0 : d, w[i].replace("!", ""), t + i * 20)); TLRPC.TL_message v = msg(d, 0, "", t + 90); voice(v, 9); l.add(v); l.add(msg(d, d, "Хочу такую же", t + 120)); push(l); readAll(d, l.get(l.size() - 1).id); return null; }
            case "wipe": { ArrayList<Integer> ids = new ArrayList<>(); MessagesController.getInstance(A).deleteDialog(Long.parseLong(arg), 1); return null; }
            case "type": { ChatActivityEnterView e = (ChatActivityEnterView) get(chat(), "chatActivityEnterView"); e.setFieldText(arg); return rect(e.getSendButton()); }
            case "sent": { // отправленное без сети помечаем доставленным
                ArrayList<View> o = new ArrayList<>(); walk(chat().getChatListView(), o); int n = 0; for (View v : o) if (v instanceof ChatMessageCell && ((ChatMessageCell) v).getMessageObject().messageOwner.send_state != 0) { ((ChatMessageCell) v).getMessageObject().messageOwner.send_state = 0; v.invalidate(); n++; } return "" + n; }
            case "rec": { Object e = get(chat(), "chatActivityEnterView"); ((Runnable) get(e, "recordAudioVideoRunnable")).run(); return "видео " + ((ChatActivityEnterView) e).isInVideoMode(); }
            case "round": { SharedConfig.lockRecordAudioVideoHint = 3; ChatActivityEnterView e = (ChatActivityEnterView) get(chat(), "chatActivityEnterView"); ((ChatActivityEnterView.ChatActivityEnterViewDelegate) get(e, "delegate")).needStartRecordVideo(Integer.parseInt(arg), true, 0, 0, 0, 0, 0); return null; }
            case "long": { Object t = get(get(chat(), "chatActivityEnterView"), "recordTimerView"); set(t, "stoppedInternal", true); return "без минуты"; }
            case "gl": { String r = GL.toString(); GL.setLength(0); return r; }
            case "picker": { Object v = get(chat(), "instantCameraView"); ((SladkiyCameraPicker) get(v, "sgPicker")).toggle(); return v.getClass().getSimpleName(); }
            case "mask": SladkiyFeatures.put(SladkiyCamera.KEY_MASK, Integer.parseInt(arg)); redraw(); return SladkiyCamera.MASKS[Integer.parseInt(arg)];
            case "filter": SladkiyFeatures.put(SladkiyCamera.KEY_FILTER, Integer.parseInt(arg)); redraw(); return SladkiyCamera.FILTERS[Integer.parseInt(arg)];
            case "effect": SladkiyEffects.play(act(), Integer.parseInt(arg)); return null;
            case "burst": { ChatActivityEnterView e = (ChatActivityEnterView) get(chat(), "chatActivityEnterView"); SladkiyBurst.from(e.getSendButton(), SladkiyBurst.kind()); return null; }
            case "lock": SharedConfig.allowScreenCapture = true; act().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE); SharedConfig.passcodeType = SharedConfig.PASSCODE_TYPE_PIN; SharedConfig.passcodeHash = "00"; { boolean was = BuildVars.DEBUG_PRIVATE_VERSION; BuildVars.DEBUG_PRIVATE_VERSION = true; try { act().showPasscodeActivity(false, false, -1, -1, null, null); } finally { BuildVars.DEBUG_PRIVATE_VERSION = was; } } return null; // окно блокировки закрыто от снимков, для съёмки открываем
            case "rules": { String[][] w = {{"5", "", "", "loud"}, {"7", "", "", "copy"}, {"0", "аренда, счёт", "", "show"}}; long id = 1; for (String[] q : w) { SladkiyRules.Rule x = new SladkiyRules.Rule(); x.id += id++; x.type = Integer.parseInt(q[0]); x.words = q[1]; set(x, q[3], true); if (id == 2) x.chats.add((Long) PEOPLE[3][0]); SladkiyRules.save(A, x); }
                SladkiyRules.Rule n = new SladkiyRules.Rule(); n.id += 9; n.from = 23 * 60; n.to = 8 * 60; n.quiet = true; n.reply = "Сплю, отвечу утром"; SladkiyRules.save(A, n); return null; }
            case "tab": { ArrayList<View> o = new ArrayList<>(); for (View r : roots()) walk(r, o); StringBuilder s = new StringBuilder(); for (View v : o) if (v.getClass().getSimpleName().equals("GlassTabView")) s.append(rect(v)).append('\n'); return s.toString(); }
            case "stack": { StringBuilder s = new StringBuilder(); for (BaseFragment f : act().getActionBarLayout().getFragmentStack()) s.append(f.getClass().getSimpleName()).append(' '); return s.toString(); }
            case "hide": case "show": { // спрятать части чата, чтобы снять фон, шапку и строку ввода отдельно
                StringBuilder s = new StringBuilder(); for (String n : arg.split(",")) { View v = (View) (n.equals("actionBar") ? top().getActionBar() : get(chat(), n)); v.setAlpha(cmd.equals("hide") ? 0 : 1); s.append(n).append(' ').append(rect(v)).append('\n'); } return s.toString(); }
            case "part": { // часть чата отдельной картинкой: имя|поле
                String[] p = arg.split("\\|"); View v = (View) (p[1].equals("actionBar") ? top().getActionBar() : get(chat(), p[1])); Bitmap b = Bitmap.createBitmap(v.getWidth() * 2, v.getHeight() * 2, Bitmap.Config.ARGB_8888); Canvas q = new Canvas(b); q.scale(2, 2); v.draw(q); try (FileOutputStream x = new FileOutputStream(new File(out(), p[0] + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, x); } return rect(v); }
            case "vpnstate": { // движок VPN собран для ARM и на виртуальном x86-телефоне не работает: экран настоящий, состояние ставим сами
                int n = Integer.parseInt(arg); if (n == 2) { set(SladkiyVpn.class, "since", android.os.SystemClock.elapsedRealtime()); set(SladkiyVpn.class, "delay", 38); set(SladkiyVpn.class, "rx", 2_400_000L); set(SladkiyVpn.class, "tx", 310_000L); } if (n > 0) for (SladkiyVpn.Server v : SladkiyVpn.servers()) { set(SladkiyVpn.class, "serverId", v.id); set(SladkiyVpn.class, "serverName", v.name); break; } call(null, SladkiyVpn.class, "change", n, ""); return SladkiyVpn.title(); }
            case "splash": { Class<?> c = Class.forName("org.telegram.ui.SladkiySplash"); set(c, "shown", false); set(c, "current", null); call(null, c, "show", act()); return null; }
            case "splashfilm": { // заставка кадр за кадром: рисует сам SladkiySplash, время подаём ему по 1/60 секунды
                Class<?> c = Class.forName("org.telegram.ui.SladkiySplash"); Constructor<?> k = c.getDeclaredConstructor(android.app.Activity.class); k.setAccessible(true); View v = (View) k.newInstance(act()); int w = 1080, h = 2160;
                v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); set(v, "started", true);
                File dir = new File(act().getFilesDir(), "film/" + arg); dir.mkdirs(); Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); int n = 0;
                for (; n < 84; n++) { set(v, "ms", n * 1000f / 60f); set(v, "last", android.os.SystemClock.uptimeMillis()); v.draw(g); try (FileOutputStream o = new FileOutputStream(new File(dir, String.format(Locale.US, "%04d.jpg", n + 1)))) { b.compress(Bitmap.CompressFormat.JPEG, 94, o); } }
                return dir + " " + n; }
            case "sweep": MessagesStorage.getInstance(A).getStorageQueue().postRunnable(() -> {}); return null;
        }
        return "нет команды " + cmd;
    }

    // ---------- маска в виртуальном телефоне ----------
    // Его программный GLES отдаёт чёрный кадр из glCopyTexImage2D, поэтому кадр камеры берём через память. Рисует маску сам движок приложения.
    static final StringBuffer GL = new StringBuffer();
    static final HashMap<Long, java.nio.ByteBuffer> MEM = new HashMap<>();
    static int glCount, glAfter;

    static String dot(int w, int h) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocateDirect(4); android.opengl.GLES20.glReadPixels(w / 2, h / 2, 1, 1, android.opengl.GLES20.GL_RGBA, android.opengl.GLES20.GL_UNSIGNED_BYTE, b);
        return (b.get(0) & 255) + "," + (b.get(1) & 255) + "," + (b.get(2) & 255) + "," + (b.get(3) & 255);
    }

    @SuppressWarnings("unchecked")
    // Звук на виртуальном телефоне роняет сам телефон, поэтому плеер идёт молча: место в песне считаем по часам приложения
    private static final WeakHashMap<Object, long[]> TAPES = new WeakHashMap<>();
    private static synchronized long[] tapeOf(Object player) { long[] t = TAPES.get(player); if (t == null) TAPES.put(player, t = new long[]{0, -1}); return t; }
    public static void tape(Object player, boolean on) { long[] t = tapeOf(player); long at = where(player); t[0] = at; t[1] = on ? android.os.SystemClock.uptimeMillis() : -1; }
    public static long where(Object player) { long[] t = tapeOf(player); return t[1] < 0 ? t[0] : t[0] + android.os.SystemClock.uptimeMillis() - t[1]; }
    public static void rewind(Object player, long ms) { long[] t = tapeOf(player); t[0] = ms; if (t[1] >= 0) t[1] = android.os.SystemClock.uptimeMillis(); }
    public static boolean going(Object player) { return tapeOf(player)[1] >= 0; }
    private static long heardAt; private static double phase;
    /** Микрофон на съёмке: вместо комнаты сервера — ровный звук с громкостью как у речи. */
    public static int hear(java.nio.ByteBuffer b, int size, int rate) {
        int n = size / 2; long now = android.os.SystemClock.uptimeMillis(); if (heardAt < now - 400) heardAt = now; heardAt += n * 1000L / Math.max(8000, rate);
        while (android.os.SystemClock.uptimeMillis() < heardAt) try { Thread.sleep(2); } catch (InterruptedException e) { return 0; }
        double t = heardAt / 1000.0, loud = loud(t) * 15000; int p = b.position(); java.nio.ShortBuffer s = b.duplicate().order(java.nio.ByteOrder.nativeOrder()).asShortBuffer();
        for (int i = 0; i < n && i < s.remaining() + i; i++) { phase += 2 * Math.PI * 190 / Math.max(8000, rate); s.put((short) (loud * (.7 * Math.sin(phase) + .3 * Math.sin(phase * 3.1)))); }
        b.position(p); return n * 2; }
    static double loud(double t) { return Math.max(.08, Math.abs(Math.sin(t * 7.3)) * (.55 + .45 * Math.sin(t * 2.1)) * (Math.sin(t * 1.3) > -.75 ? 1 : .2)); }
    private static boolean pumping;
    static void pump() { if (!pumping) return; try { for (View v : roots()) v.invalidate(); } catch (Exception ignore) { } AndroidUtilities.runOnUIThread(Demo::pump, 8); }
    private static boolean talking;
    static void talk() { if (!talking) return; float a = (float) loud(android.os.SystemClock.uptimeMillis() / 1000.0);
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.webRtcSpeakerAmplitudeEvent, a); NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.webRtcMicAmplitudeEvent, a * .4f); AndroidUtilities.runOnUIThread(Demo::talk, 60); }

    private static java.net.Socket line; private static int asked;
    /** Лицо на кадре ищет компьютер (adb reverse): ML Kit на виртуальном телефоне молчит. Размеры и точки те же, что ждёт приложение. */
    public static synchronized ArrayList<float[]> mesh(Bitmap b) {
        ArrayList<float[]> out = new ArrayList<>();
        try {
            if (line == null) { line = new java.net.Socket("127.0.0.1", 9777); line.setSoTimeout(8000); }
            int w = b.getWidth(), h = b.getHeight(); java.nio.ByteBuffer d = java.nio.ByteBuffer.allocate(8 + w * h * 4); d.putInt(w).putInt(h); b.copyPixelsToBuffer(d);
            if (asked++ < 3) try (FileOutputStream f = new FileOutputStream(new File(out(), "small" + asked + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, f); }
            line.getOutputStream().write(d.array()); line.getOutputStream().flush(); DataInputStream in = new DataInputStream(line.getInputStream());
            for (int n = in.readInt(); n > 0; n--) { float[] p = new float[468 * 3]; for (int i = 0; i < p.length; i++) p[i] = in.readFloat(); out.add(p); }
        } catch (Throwable e) { if (asked++ < 20) GL.append(" | связь: ").append(e); try { if (line != null) line.close(); } catch (Exception ignore) { } line = null; }
        return out; }

    public static int copy(Object overlay, int w, int h) {
        try {
            int old = android.opengl.GLES20.glGetError(); boolean say = glCount++ % 25 < 2; ArrayList<int[]> frames = (ArrayList<int[]>) get(overlay, "frames"); int[] f = null; for (int[] one : frames) if (one[0] == w && one[1] == h) f = one;
            java.nio.ByteBuffer b = MEM.get(((long) w << 32) + h); if (b == null) MEM.put(((long) w << 32) + h, b = java.nio.ByteBuffer.allocateDirect(w * h * 4).order(java.nio.ByteOrder.nativeOrder()));
            b.position(0); android.opengl.GLES20.glReadPixels(0, 0, w, h, android.opengl.GLES20.GL_RGBA, android.opengl.GLES20.GL_UNSIGNED_BYTE, b); b.position(0); int e1 = android.opengl.GLES20.glGetError();
            android.opengl.GLES20.glActiveTexture(android.opengl.GLES20.GL_TEXTURE0);
            if (f == null) {
                int[] id = new int[1]; android.opengl.GLES20.glGenTextures(1, id, 0); android.opengl.GLES20.glBindTexture(android.opengl.GLES20.GL_TEXTURE_2D, id[0]);
                android.opengl.GLES20.glTexParameteri(3553, android.opengl.GLES20.GL_TEXTURE_MIN_FILTER, android.opengl.GLES20.GL_LINEAR); android.opengl.GLES20.glTexParameteri(3553, android.opengl.GLES20.GL_TEXTURE_MAG_FILTER, android.opengl.GLES20.GL_LINEAR);
                android.opengl.GLES20.glTexParameteri(3553, android.opengl.GLES20.GL_TEXTURE_WRAP_S, android.opengl.GLES20.GL_CLAMP_TO_EDGE); android.opengl.GLES20.glTexParameteri(3553, android.opengl.GLES20.GL_TEXTURE_WRAP_T, android.opengl.GLES20.GL_CLAMP_TO_EDGE);
                android.opengl.GLES20.glTexImage2D(3553, 0, android.opengl.GLES20.GL_RGBA, w, h, 0, android.opengl.GLES20.GL_RGBA, android.opengl.GLES20.GL_UNSIGNED_BYTE, b); frames.add(f = new int[]{w, h, id[0]});
            } else { android.opengl.GLES20.glBindTexture(android.opengl.GLES20.GL_TEXTURE_2D, f[2]); android.opengl.GLES20.glTexSubImage2D(3553, 0, 0, 0, w, h, android.opengl.GLES20.GL_RGBA, android.opengl.GLES20.GL_UNSIGNED_BYTE, b); }
            if (say) GL.append(" | кадр ").append(w).append("x").append(h).append(" точка ").append(dot(w, h)).append(" ошибки ").append(old).append("/").append(e1).append("/").append(android.opengl.GLES20.glGetError());
            return f[2];
        } catch (Throwable e) { GL.append(" | копия: ").append(e); return 0; }
    }

    public static void after(Object engine, int w, int h) {
        if (glAfter++ % 25 >= 2) return;
        try {
            int err = android.opengl.GLES20.glGetError(); String shown = dot(w, h); android.opengl.GLES20.glBindFramebuffer(android.opengl.GLES20.GL_FRAMEBUFFER, (Integer) get(engine, "canvasFrame")); String canvas = dot(w, h); android.opengl.GLES20.glBindFramebuffer(android.opengl.GLES20.GL_FRAMEBUFFER, 0);
            GL.append(" | маска: экран ").append(shown).append(" холст ").append(canvas).append(" лиц ").append(((java.util.List<?>) get(engine, "faces")).size()).append(" ошибка ").append(err);
        } catch (Throwable e) { GL.append(" | после: ").append(e); }
    }
}

package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.text.TextUtils;
import android.util.SparseIntArray;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LaunchActivity;

import java.security.MessageDigest;
import java.util.ArrayList;
import org.telegram.tgnet.ConnectionsManager;
import java.util.HashSet;
import java.util.Set;

/**
 * SladkiyGram 6.0: новые функции. Каждая включается и настраивается в «Настройки → SladkiyGram».
 * Безопасность (паника, размытие, PIN на чат), сообщения (стили, свайп, предупреждения, счётчик),
 * медиа, профиль, интерфейс (нижняя панель, стекло, вибрация, аватарки, компактный список, анимации),
 * фан (эффекты на слова, питомец) и конструктор темы.
 */
public class SladkiyFeatures {

    /** Меню чата: быстро выбрать эффект войсченджера. */
    public static void chooseVoice(BaseFragment fragment) {
        if (fragment == null || fragment.getParentActivity() == null) return;
        CharSequence[] names = new CharSequence[SladkiyVoice.NAMES.length];
        int cur = SladkiyVoice.effect();
        for (int i = 0; i < names.length; i++) names[i] = (i == cur ? "✓ " : "") + SladkiyVoice.NAMES[i];
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle("🎙 Войсченджер")
                .setItems(names, (d, which) -> {
                    put(SladkiyVoice.EFFECT, which);
                    toast(which == 0 ? "Голос обычный" : "Голос: " + SladkiyVoice.NAMES[which]);
                })
                .create());
    }

    private static SharedPreferences prefs;

    public static SharedPreferences prefs() {
        if (prefs == null) {
            prefs = ApplicationLoader.applicationContext.getSharedPreferences("sladkiy_features", Context.MODE_PRIVATE);
        }
        return prefs;
    }

    private static boolean ready() {
        return ApplicationLoader.applicationContext != null;
    }

    public static boolean bool(String key, boolean def) {
        return ready() ? prefs().getBoolean(key, def) : def;
    }

    public static int integer(String key, int def) {
        return ready() ? prefs().getInt(key, def) : def;
    }

    public static void put(String key, boolean v) {
        prefs().edit().putBoolean(key, v).apply();
        version++;
    }

    public static void put(String key, int v) {
        prefs().edit().putInt(key, v).apply();
        version++;
    }

    /** Меняется при любой правке — по нему кэши понимают, что пора пересчитать. */
    public static volatile int version;

    // ===================== ключи и значения по умолчанию =====================

    public static final String PANIC = "panic";
    public static final String BLUR_RECENTS = "blurRecents";
    public static final String IDLE_BLUR = "idleBlur";           // индекс IDLE_NAMES
    public static final String CHAT_PIN = "chatPin";
    public static final String TEXT_STYLE = "textStyle";         // индекс STYLE_NAMES
    public static final String SWIPE_REPEAT = "swipeRepeat";
    public static final String WARN_LONG = "warnLong";           // индекс LONG_NAMES
    public static final String WARN_WRONG = "warnWrong";
    public static final String CHAR_COUNTER = "charCounter";
    public static final String VOICE_3X = "voice3x";
    public static final String PHOTO_HQ = "photoHq";
    public static final String GIF_VIDEO = "gifVideo";
    public static final String FIRST_MSG = "firstMsg";
    public static final String COMMON_GROUPS = "commonGroups";
    public static final String BOTTOM_BAR = "bottomBar";
    public static final String GLASS = "glass";
    public static final String VIBRO_SEND = "vibroSend";
    public static final String VIBRO_RECEIVE = "vibroReceive";
    public static final String VIBRO_POWER = "vibroPower";       // индекс VIBRO_NAMES
    public static final String WORD_FX = "wordFx";
    public static final String PET = "pet";
    public static final String PET_KIND = "petKind";
    public static final String AVATAR_SHAPE = "avatarShape";     // индекс SHAPE_NAMES
    public static final String COMPACT = "compact";
    public static final String MSG_ANIM = "msgAnim";             // индекс ANIM_NAMES
    public static final String CUSTOM_THEME = "customTheme";

    public static boolean panic() { return bool(PANIC, false); }
    public static boolean blurRecents() { return bool(BLUR_RECENTS, true); }
    public static boolean chatPinEnabled() { return bool(CHAT_PIN, true); }
    public static boolean swipeRepeat() { return bool(SWIPE_REPEAT, false); }
    public static boolean warnWrong() { return bool(WARN_WRONG, false); }
    public static boolean charCounter() { return bool(CHAR_COUNTER, true); }
    public static boolean voice3x() { return bool(VOICE_3X, true); }
    public static boolean photoHq() { return bool(PHOTO_HQ, false); }
    public static boolean gifVideo() { return bool(GIF_VIDEO, true); }
    public static boolean firstMsg() { return bool(FIRST_MSG, true); }
    public static boolean commonGroups() { return bool(COMMON_GROUPS, true); }
    public static boolean bottomBar() { return bool(BOTTOM_BAR, false); }
    public static boolean glass() { return bool(GLASS, false); }
    public static boolean wordFx() { return bool(WORD_FX, true); }
    public static boolean pet() { return bool(PET, false); }
    public static boolean compact() { return bool(COMPACT, false); }
    public static final String CASCADE = "cascade", PRESS = "pressBounce", SPINNER = "candySpinner";
    public static boolean candySpinner() { return bool(SPINNER, true); }
    public static boolean cascade() { return bool(CASCADE, true); }
    public static boolean pressBounce() { return bool(PRESS, true); }

    // ===================== пункты плагинов (меню чата, профиля) =====================

    public static void showPluginActions(BaseFragment fragment, String kind, long dialogId) {
        if (fragment == null || fragment.getParentActivity() == null) return;
        ArrayList<String[]> items = SladkiyPlugins.menuItems(kind);
        if (items.isEmpty()) {
            fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity())
                    .setTitle("Плагины")
                    .setMessage("Включённые плагины не добавили сюда действий.")
                    .setPositiveButton("OK", null)
                    .create());
            return;
        }
        CharSequence[] names = new CharSequence[items.size()];
        int[] icons = new int[items.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = items.get(i)[2];
            icons[i] = SladkiyPlugins.icon(items.get(i)[3]);
        }
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle("Плагины")
                .setItems(names, icons, (d, which) -> {
                    String[] it = items.get(which);
                    SladkiyPlugins.clickExtera(it[0], it[1], UserConfig.selectedAccount, dialogId, null);
                })
                .create());
    }

    // ===================== 🕵️ паника =====================

    private static final long[] volumePresses = new long[3];
    private static int volumeIndex;

    /** Нажата кнопка громкости. Три нажатия за 1,5 секунды — паника. */
    public static void onVolumeKey(Activity activity, KeyEvent event) {
        if (event == null || event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0) return;
        int code = event.getKeyCode();
        if (code != KeyEvent.KEYCODE_VOLUME_DOWN && code != KeyEvent.KEYCODE_VOLUME_UP) return;
        if (!panic()) return;
        long now = System.currentTimeMillis();
        volumePresses[volumeIndex % 3] = now;
        volumeIndex++;
        long oldest = Long.MAX_VALUE;
        for (long t : volumePresses) oldest = Math.min(oldest, t);
        if (volumeIndex >= 3 && now - oldest < 1500) {
            volumeIndex = 0;
            volumePresses[0] = volumePresses[1] = volumePresses[2] = 0;
            panicNow(activity);
        }
    }

    public static void panicNow(Activity activity) {
        SladkiyExtras.unlocked = false;
        unlockedChats.clear();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) {
                NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.dialogsNeedReload);
            }
        }
        if (activity != null) {
            try {
                activity.finishAndRemoveTask();
            } catch (Exception e) {
                activity.finish();
            }
        }
    }

    // ===================== 🙈 размытие при сворачивании и бездействии =====================

    public static final String[] IDLE_NAMES = {"Выключено", "Через 15 секунд", "Через 30 секунд", "Через минуту", "Через 2 минуты"};
    private static final int[] IDLE_SECONDS = {0, 15, 30, 60, 120};
    private static View blurCover;
    private static boolean blurred;

    public static int idleBlurIndex() {
        return Math.max(0, Math.min(IDLE_NAMES.length - 1, integer(IDLE_BLUR, 0)));
    }

    private static View root(Activity activity) {
        if (activity == null || activity.getWindow() == null) return null;
        View decor = activity.getWindow().getDecorView();
        return decor instanceof ViewGroup ? decor : null;
    }

    /** Размыть всё окно (чаты, переписку, превью в «Недавних»). */
    public static void blur(Activity activity, boolean on) {
        View decor = root(activity);
        if (decor == null || blurred == on) return;
        blurred = on;
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (Build.VERSION.SDK_INT >= 31 && content != null) {
            content.setRenderEffect(on ? RenderEffect.createBlurEffect(AndroidUtilities.dp(28), AndroidUtilities.dp(28), Shader.TileMode.CLAMP) : null);
        }
        if (on) {
            if (blurCover == null || blurCover.getParent() == null) {
                blurCover = new View(activity);
                int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
                // поверх размытия — лёгкая вуаль; без Android 12 — плотная, чтобы текст не читался
                blurCover.setBackgroundColor(Build.VERSION.SDK_INT >= 31 ? (bg & 0x00FFFFFF) | 0x66000000 : bg);
                blurCover.setClickable(true);
                blurCover.setOnClickListener(v -> blur(activity, false));
                ((ViewGroup) decor).addView(blurCover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        } else if (blurCover != null) {
            if (blurCover.getParent() instanceof ViewGroup) ((ViewGroup) blurCover.getParent()).removeView(blurCover);
            blurCover = null;
        }
    }

    public static void onActivityPause(Activity activity) {
        AndroidUtilities.cancelRunOnUIThread(idleRunnable);
        idleActivity = null;
        if (!blurRecents()) return;
        if (Build.VERSION.SDK_INT >= 24 && activity.isInMultiWindowMode()) return;
        blur(activity, true);
    }

    public static void onActivityResume(Activity activity) {
        if (Build.VERSION.SDK_INT >= 33) {
            // Android 13+: система не делает снимок экрана для «Недавних» — надёжнее размытия
            try {
                activity.setRecentsScreenshotEnabled(!blurRecents());
            } catch (Throwable ignore) {
            }
        }
        if (blurred && blurCover != null && idleTriggered) {
            // размыто по бездействию — ждём касания
        } else {
            blur(activity, false);
        }
        onUserActivity(activity);
    }

    private static boolean idleTriggered;
    private static Activity idleActivity;
    private static final Runnable idleRunnable = () -> {
        if (idleActivity != null && !idleActivity.isFinishing()) {
            idleTriggered = true;
            blur(idleActivity, true);
        }
    };

    /** Любое касание: перезапустить таймер размытия по бездействию. */
    public static void onUserActivity(Activity activity) {
        int sec = IDLE_SECONDS[idleBlurIndex()];
        if (idleActivity != null) AndroidUtilities.cancelRunOnUIThread(idleRunnable);
        if (sec <= 0) {
            idleActivity = null;
            if (idleTriggered && blurred) blur(activity, false);
            idleTriggered = false;
            return;
        }
        idleActivity = activity;
        if (idleTriggered && blurred) {
            idleTriggered = false;
            blur(activity, false);
        }
        AndroidUtilities.runOnUIThread(idleRunnable, sec * 1000L);
    }

    // ===================== 🔐 PIN на чат =====================

    private static final Set<String> unlockedChats = new HashSet<>();

    private static String pinKey(int account, long dialogId) {
        return "pin_" + account + "_" + dialogId;
    }

    private static String hash(String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(("sladkiy-chat:" + pin).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(Integer.toHexString((b & 0xFF) | 0x100).substring(1));
            return sb.toString();
        } catch (Exception e) {
            return pin;
        }
    }

    public static boolean isChatLocked(int account, long dialogId) {
        return prefs().contains(pinKey(account, dialogId));
    }

    public static boolean needsUnlock(int account, long dialogId) {
        return isChatLocked(account, dialogId) && !unlockedChats.contains(pinKey(account, dialogId));
    }

    public static ArrayList<Long> lockedChats(int account) {
        ArrayList<Long> out = new ArrayList<>();
        String prefix = "pin_" + account + "_";
        for (String k : prefs().getAll().keySet()) {
            if (k.startsWith(prefix)) {
                try {
                    out.add(Long.parseLong(k.substring(prefix.length())));
                } catch (Exception ignore) {
                }
            }
        }
        return out;
    }

    public static void setChatPin(int account, long dialogId, String pin) {
        if (pin == null) {
            prefs().edit().remove(pinKey(account, dialogId)).apply();
            unlockedChats.remove(pinKey(account, dialogId));
        } else {
            prefs().edit().putString(pinKey(account, dialogId), hash(pin)).apply();
            unlockedChats.remove(pinKey(account, dialogId));
        }
        version++;
    }

    public static boolean checkChatPin(int account, long dialogId, String pin) {
        return hash(pin).equals(prefs().getString(pinKey(account, dialogId), ""));
    }

    // Each fragment owns its lock. Keep content covered until validation succeeds.
    private static final java.util.WeakHashMap<BaseFragment, Boolean> pendingLocks = new java.util.WeakHashMap<>();

    public static void requestChatUnlock(BaseFragment chat, long dialogId) {
        int account = chat.getCurrentAccount();
        View view = chat.getFragmentView();
        if (view == null) return;
        if (!needsUnlock(account, dialogId)) {
            if (pendingLocks.remove(chat) != null) view.setVisibility(View.VISIBLE);
            return;
        }
        // Hide the content only. Telegram uses render effects on this view for transitions.
        view.setVisibility(View.INVISIBLE);
        if (pendingLocks.put(chat, true) != null) return;
        AndroidUtilities.runOnUIThread(() -> showChatLock(chat, account, dialogId, 0));
    }

    private static void showChatLock(BaseFragment chat, int account, long id, int attempt) {
        if (!pendingLocks.containsKey(chat)) return;
        View view = chat.getFragmentView();
        if (chat.isRemovingFromStack() || chat.getParentActivity() == null || chat.isPaused() || view == null) {
            pendingLocks.remove(chat);
            return;
        }
        if (!needsUnlock(account, id)) {
            pendingLocks.remove(chat);
            view.setVisibility(View.VISIBLE);
            return;
        }
        boolean shown = askPin(chat, "Чат под PIN", "Введи PIN этого чата", pin -> {
            pendingLocks.remove(chat);
            if (checkChatPin(account, id, pin)) {
                unlockedChats.add(pinKey(account, id));
                if (chat.getFragmentView() != null) chat.getFragmentView().setVisibility(View.VISIBLE);
            } else {
                toast("Неверный PIN");
                chat.finishFragment();
            }
        }, () -> {
            pendingLocks.remove(chat);
            if (!chat.isPaused() && !chat.isRemovingFromStack()) chat.finishFragment();
        });
        if (!shown) {
            if (attempt < 50) AndroidUtilities.runOnUIThread(() -> showChatLock(chat, account, id, attempt + 1), 100);
            else {
                pendingLocks.remove(chat);
                chat.finishFragment();
            }
        }
    }

    /** Меню чата: поставить или снять PIN. */
    public static void toggleChatPin(BaseFragment chat, long dialogId) {
        int account = chat.getCurrentAccount();
        if (prefs().contains(pinKey(account, dialogId))) {
            askPin(chat, "Снять PIN с чата", "Текущий PIN", pin -> {
                if (checkChatPin(account, dialogId, pin)) {
                    setChatPin(account, dialogId, null);
                    toast("🔓 PIN снят");
                } else {
                    toast("Неверный PIN");
                }
            }, null);
        } else {
            askPin(chat, "🔐 PIN на этот чат", "Новый PIN (4–8 цифр)", pin -> {
                if (pin.length() < 4) {
                    toast("PIN должен быть от 4 цифр");
                    return;
                }
                askPin(chat, "Повтори PIN", "Ещё раз", pin2 -> {
                    if (!pin.equals(pin2)) {
                        toast("PIN не совпал");
                        return;
                    }
                    setChatPin(account, dialogId, pin);
                    unlockedChats.add(pinKey(account, dialogId));
                    toast("🔐 Чат закрыт PIN-кодом. Паника и перезапуск снова его закроют.");
                }, null);
            }, null);
        }
    }

    public static boolean askPin(BaseFragment fragment, String title, String hint, Utilities.Callback<String> ok, Runnable cancel) {
        Context ctx = fragment.getParentActivity();
        if (ctx == null) return false;
        EditTextBoldCursor edit = new EditTextBoldCursor(ctx);
        edit.setHint(hint);
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
        edit.setGravity(Gravity.CENTER);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setHintTextColor(Theme.getColor(Theme.key_dialogTextGray3));
        edit.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack));
        edit.setBackground(null);
        edit.setLineColors(Theme.getColor(Theme.key_dialogInputField), Theme.getColor(Theme.key_dialogInputFieldActivated), Theme.getColor(Theme.key_text_RedBold));
        FrameLayout box = new FrameLayout(ctx);
        box.addView(edit, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.TOP, 24, 6, 24, 0));
        boolean[] done = {false};
        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("Готово", (d, w) -> {
                    done[0] = true;
                    String value = edit.getText().toString();
                    AndroidUtilities.runOnUIThread(() -> ok.run(value));
                })
                .setNegativeButton("Отмена", (d, w) -> {
                    done[0] = true;
                    if (cancel != null) cancel.run();
                })
                .create();
        if (cancel != null) {
            dialog.setCanceledOnTouchOutside(false);
            dialog.setOnCancelListener(d -> {
                if (!done[0]) { done[0] = true; cancel.run(); }
            });
        }
        if (fragment.showDialog(dialog, d -> {
            if (!done[0] && cancel != null) { done[0] = true; cancel.run(); }
        }) == null) return false;
        dialog.setCanceledOnTouchOutside(cancel == null);
        AndroidUtilities.runOnUIThread(() -> {
            if (!dialog.isShowing()) return;
            edit.requestFocus();
            AndroidUtilities.showKeyboard(edit);
        }, 200);
        return true;
    }

    // ===================== ✍️ стили текста =====================

    public static final String[] STYLE_NAMES = {"Обычный", "𝓴𝓻𝓪𝓼𝓲𝓿𝓸 — каллиграфия", "ᴍᴀʟᴇɴᴋɪᴍɪ — капитель",
            "з̶а̶ч̶ё̶р̶к̶н̶у̶т̶о̶", "п̲о̲д̲ч̲ё̲р̲к̲н̲у̲т̲о̲", "ⓟⓤⓩⓨⓡⓘ — пузыри", "ｓｈｉｒｏｋｏ — широкий", "ɐнʞоɓ ɯıнɯǝʚǝdǝʚ"};

    public static int textStyle() {
        return Math.max(0, Math.min(STYLE_NAMES.length - 1, integer(TEXT_STYLE, 0)));
    }

    private static final String[][] TRANSLIT = {
            {"а", "a"}, {"б", "b"}, {"в", "v"}, {"г", "g"}, {"д", "d"}, {"е", "e"}, {"ё", "yo"}, {"ж", "zh"}, {"з", "z"},
            {"и", "i"}, {"й", "y"}, {"к", "k"}, {"л", "l"}, {"м", "m"}, {"н", "n"}, {"о", "o"}, {"п", "p"}, {"р", "r"},
            {"с", "s"}, {"т", "t"}, {"у", "u"}, {"ф", "f"}, {"х", "h"}, {"ц", "ts"}, {"ч", "ch"}, {"ш", "sh"}, {"щ", "sch"},
            {"ъ", ""}, {"ы", "y"}, {"ь", ""}, {"э", "e"}, {"ю", "yu"}, {"я", "ya"}, {"і", "i"}, {"ї", "yi"}, {"є", "ye"}, {"ґ", "g"}};

    public static String translit(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            char low = Character.toLowerCase(c);
            String rep = null;
            for (String[] t : TRANSLIT) {
                if (t[0].charAt(0) == low) {
                    rep = t[1];
                    break;
                }
            }
            if (rep == null) {
                sb.append(c);
            } else if (Character.isUpperCase(c) && !rep.isEmpty()) {
                sb.append(Character.toUpperCase(rep.charAt(0))).append(rep.substring(1));
            } else {
                sb.append(rep);
            }
        }
        return sb.toString();
    }

    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";
    private static final String UPSIDE_FROM = "abcdefghijklmnopqrstuvwxyzабвгдеёжзийклмнопрстуфхцчшщъыьэюя.,!?";
    private static final String UPSIDE_TO = "ɐqɔpǝɟƃɥᴉɾʞlɯuodbɹsʇnʌʍxʎzɐƍʚɹɓǝǝжεиņʞvwноudɔɯʎфxǹҺmmqıqєoʁ˙'¡¿";

    public static String applyStyle(String text, int style) {
        if (text == null || text.isEmpty() || style <= 0) return text;
        StringBuilder sb = new StringBuilder();
        switch (style) {
            case 1: { // каллиграфия: 𝓐 U+1D4D0, 𝓪 U+1D4EA
                for (char c : translit(text).toCharArray()) {
                    if (c >= 'A' && c <= 'Z') sb.appendCodePoint(0x1D4D0 + (c - 'A'));
                    else if (c >= 'a' && c <= 'z') sb.appendCodePoint(0x1D4EA + (c - 'a'));
                    else sb.append(c);
                }
                return sb.toString();
            }
            case 2: {
                for (char c : translit(text).toCharArray()) {
                    char l = Character.toLowerCase(c);
                    sb.append(l >= 'a' && l <= 'z' ? SMALL_CAPS.charAt(l - 'a') : c);
                }
                return sb.toString();
            }
            case 3:
            case 4: {
                char mark = style == 3 ? '\u0336' : '\u0332';
                for (int i = 0; i < text.length(); ) {
                    int cp = text.codePointAt(i);
                    sb.appendCodePoint(cp);
                    if (!Character.isWhitespace(cp)) sb.append(mark);
                    i += Character.charCount(cp);
                }
                return sb.toString();
            }
            case 5: { // ⓐ U+24D0, Ⓐ U+24B6
                for (char c : translit(text).toCharArray()) {
                    if (c >= 'a' && c <= 'z') sb.append((char) (0x24D0 + (c - 'a')));
                    else if (c >= 'A' && c <= 'Z') sb.append((char) (0x24B6 + (c - 'A')));
                    else if (c >= '1' && c <= '9') sb.append((char) (0x2460 + (c - '1')));
                    else sb.append(c);
                }
                return sb.toString();
            }
            case 6: { // полноширинные
                for (char c : translit(text).toCharArray()) {
                    if (c >= '!' && c <= '~') sb.append((char) (c - '!' + 0xFF01));
                    else if (c == ' ') sb.append('\u3000');
                    else sb.append(c);
                }
                return sb.toString();
            }
            case 7: {
                String l = text.toLowerCase();
                for (int i = l.length() - 1; i >= 0; i--) {
                    char c = l.charAt(i);
                    int k = UPSIDE_FROM.indexOf(c);
                    sb.append(k >= 0 && k < UPSIDE_TO.length() ? UPSIDE_TO.charAt(k) : c);
                }
                return sb.toString();
            }
        }
        return text;
    }

    /** Применить выбранный стиль к исходящему тексту (команды и ссылки не трогаем). */
    public static String styleOutgoing(String text) {
        int st = textStyle();
        if (st == 0 || text == null) return text;
        String t = text.trim();
        if (t.startsWith(".") || t.startsWith("/") || t.contains("://")) return text;
        return applyStyle(text, st);
    }

    public static void chooseTextStyle(BaseFragment fragment) {
        if (fragment == null || fragment.getParentActivity() == null) return;
        CharSequence[] names = new CharSequence[STYLE_NAMES.length];
        int cur = textStyle();
        for (int i = 0; i < names.length; i++) names[i] = (i == cur ? "✓ " : "") + STYLE_NAMES[i];
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle("✍️ Стиль текста")
                .setItems(names, (d, which) -> {
                    put(TEXT_STYLE, which);
                    toast(which == 0 ? "Стиль выключен" : "Новые сообщения будут в стиле: " + STYLE_NAMES[which]);
                })
                .create());
    }

    // ===================== 📏 предупреждение перед отправкой =====================

    public static final String[] LONG_NAMES = {"Не спрашивать", "Длиннее 500 символов", "Длиннее 1000 символов", "Длиннее 2000 символов"};
    private static final int[] LONG_LIMITS = {0, 500, 1000, 2000};

    public static int warnLongIndex() {
        return Math.max(0, Math.min(LONG_NAMES.length - 1, integer(WARN_LONG, 2)));
    }

    /**
     * Перед отправкой текста: длинное сообщение или «не тот чат».
     * @return true — показан вопрос, отправка отложена до «Отправить».
     */
    public static boolean confirmSend(BaseFragment fragment, long dialogId, CharSequence text, Runnable send) {
        if (fragment == null || fragment.getParentActivity() == null || text == null) return false;
        int limit = LONG_LIMITS[warnLongIndex()];
        String reason = null;
        if (limit > 0 && text.length() > limit) {
            reason = "Сообщение длинное — " + text.length() + " символов. Точно отправить?";
        } else if (warnWrong()) {
            reason = wrongChatReason(fragment.getCurrentAccount(), dialogId);
        }
        if (reason == null) return false;
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle("📏 Проверка перед отправкой")
                .setMessage(reason)
                .setPositiveButton("Отправить", (d, w) -> send.run())
                .setNegativeButton("Отмена", null)
                .create());
        return true;
    }

    /** «Не тот чат»: канал/большая группа или чат, где ты давно не писал. */
    private static String wrongChatReason(int account, long dialogId) {
        MessagesController mc = MessagesController.getInstance(account);
        String name;
        if (dialogId < 0) {
            TLRPC.Chat chat = mc.getChat(-dialogId);
            if (chat == null) return null;
            name = chat.title;
            if (ChatObject.isChannelAndNotMegaGroup(chat)) {
                return "Это канал «" + name + "» — сообщение увидят все подписчики (" + Math.max(chat.participants_count, 0) + "). Отправить?";
            }
            if (chat.participants_count >= 50) {
                return "Это большая группа «" + name + "»: " + chat.participants_count + " участников. Точно сюда?";
            }
        } else {
            TLRPC.User u = mc.getUser(dialogId);
            name = u == null ? "этот чат" : UserObject.getUserName(u);
        }
        TLRPC.Dialog d = mc.dialogs_dict.get(dialogId);
        int now = ConnectionsManager.getInstance(account).getCurrentTime();
        if (d != null && d.last_message_date > 0 && now - d.last_message_date > 30 * 24 * 3600) {
            return "В «" + name + "» больше месяца не было сообщений. Точно сюда?";
        }
        return null;
    }

    // ===================== 🎵 скорость голосовых =====================

    public static float maxVoiceSpeed() {
        return voice3x() ? 3.0f : 2.0f;
    }

    // ===================== 📳 вибрация =====================

    public static final String[] VIBRO_NAMES = {"Лёгкая", "Средняя", "Сильная"};

    public static int vibroPower() {
        return Math.max(0, Math.min(2, integer(VIBRO_POWER, 1)));
    }

    public static void vibrate(boolean send) {
        if (!bool(send ? VIBRO_SEND : VIBRO_RECEIVE, false)) return;
        try {
            Vibrator v = (Vibrator) ApplicationLoader.applicationContext.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            int p = vibroPower();
            long ms = new long[]{12, 28, 55}[p];
            int amp = new int[]{60, 150, 255}[p];
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms, v.hasAmplitudeControl() ? amp : VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(ms);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static long lastReceiveVibro;

    /** Новые входящие в открытом чате. */
    public static void onIncomingInOpenChat(ArrayList<MessageObject> arr) {
        if (arr == null || arr.isEmpty()) return;
        boolean incoming = false;
        for (MessageObject m : arr) {
            if (m != null && !m.isOut() && m.messageOwner != null && m.messageOwner.date > 0
                    && Math.abs(ConnectionsManager.getInstance(m.currentAccount).getCurrentTime() - m.messageOwner.date) < 60) {
                incoming = true;
                break;
            }
        }
        if (incoming) {
            long now = System.currentTimeMillis();
            if (now - lastReceiveVibro > 700) {
                lastReceiveVibro = now;
                vibrate(false);
            }
        }
        maybeWordEffect(arr);
        SladkiyPet.onMessage(!incoming);
    }

    // ===================== 🎆 эффекты на слова =====================

    private static long lastFx;

    public static int effectFor(String text) {
        if (text == null) return 0;
        String t = text.toLowerCase();
        if (t.contains("с днём рождения") || t.contains("с днем рождения") || t.contains("с др") && t.length() < 40
                || t.contains("happy birthday") || t.contains("с новым годом") || t.contains("ура!")) return SladkiyEffects.FIREWORKS;
        if (t.contains("люблю") || t.contains("love you") || t.contains("❤") || t.contains("обожаю")) return SladkiyEffects.HEARTS;
        if (t.contains("поздравляю") || t.contains("congrats")) return SladkiyEffects.CONFETTI;
        if (t.contains("снег") || t.contains("❄")) return SladkiyEffects.SNOW;
        return 0;
    }

    public static void maybeWordEffect(ArrayList<MessageObject> arr) {
        if (!wordFx() || arr == null) return;
        for (MessageObject m : arr) {
            if (m == null || m.messageOwner == null) continue;
            int fx = effectFor(m.messageOwner.message);
            if (fx != 0) {
                playEffect(fx);
                return;
            }
        }
    }

    public static void onSendText(String text) {
        vibrate(true);
        SladkiyPet.onMessage(true);
        if (!wordFx()) return;
        int fx = effectFor(text);
        if (fx != 0) playEffect(fx);
    }

    public static void playEffect(int fx) {
        long now = System.currentTimeMillis();
        if (now - lastFx < 2500) return;
        lastFx = now;
        AndroidUtilities.runOnUIThread(() -> {
            Activity a = LaunchActivity.instance;
            if (a != null) SladkiyEffects.play(a, fx);
        });
    }

    // ===================== 🟣 форма аватарок =====================

    public static final String[] SHAPE_NAMES = {"Круг", "Скруглённый квадрат", "Капля", "Квадрат"};
    private static int shapeCache = -1, shapeVersion = -1;

    public static int avatarShape() {
        if (shapeVersion != version) {
            shapeVersion = version;
            shapeCache = Math.max(0, Math.min(SHAPE_NAMES.length - 1, integer(AVATAR_SHAPE, 0)));
        }
        return shapeCache;
    }

    /** Радиусы углов аватарки размера size: [tl, tr, br, bl] или null — оставить как есть (круг). */
    public static int[] avatarRadii(int size) {
        int s = avatarShape();
        if (s == 0 || size <= 0) return null;
        int half = size / 2;
        switch (s) {
            case 1: { int r = (int) (size * 0.3f); return new int[]{r, r, r, r}; }
            case 2: return new int[]{half, half, (int) (size * 0.12f), half};
            case 3: { int r = Math.max(1, (int) (size * 0.08f)); return new int[]{r, r, r, r}; }
        }
        return null;
    }

    private static final android.graphics.Path shapePath = new android.graphics.Path();
    private static int shapePathSize = -1, shapePathKind = -1;

    /** Контур аватарки-заглушки (буквы) или null — круг. */
    public static android.graphics.Path avatarPath(int size) {
        int[] r = avatarRadii(size);
        if (r == null) return null;
        int kind = avatarShape();
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.graphics.Path p = new android.graphics.Path();
            p.addRoundRect(0, 0, size, size, new float[]{r[0], r[0], r[1], r[1], r[2], r[2], r[3], r[3]}, android.graphics.Path.Direction.CW);
            return p;
        }
        if (shapePathSize != size || shapePathKind != kind) {
            shapePathSize = size;
            shapePathKind = kind;
            shapePath.rewind();
            float[] radii = {r[0], r[0], r[1], r[1], r[2], r[2], r[3], r[3]};
            shapePath.addRoundRect(0, 0, size, size, radii, android.graphics.Path.Direction.CW);
        }
        return shapePath;
    }

    // ===================== 🔢 компактный список =====================

    public static float compactScale() {
        return compact() ? 0.86f : 1f;
    }

    // ===================== ✨ анимация новых сообщений =====================

    public static final String[] ANIM_NAMES = {"Как в Telegram", "Выезд сбоку", "Пружинка", "Появление",
            "Из хвостика", "Качели", "Желе", "Каждый раз новая"};
    private static final int ANIM_RANDOM = 7;

    public static int msgAnim() {
        return Math.max(0, Math.min(ANIM_NAMES.length - 1, integer(MSG_ANIM, 0)));
    }

    /** Какую анимацию показать сейчас: 0 — обычная, «каждый раз новая» превращается в случайную. */
    public static int appearStyle() {
        int a = msgAnim();
        return a == ANIM_RANDOM ? 1 + Utilities.fastRandom.nextInt(ANIM_RANDOM - 1) : a;
    }

    /** Начальное состояние ячейки перед появлением. */
    public static void prepareAppear(View v, int style, boolean out) {
        int side = out ? 1 : -1;
        if (style == 1) {
            v.setTranslationX(side * AndroidUtilities.dp(120));
            v.setAlpha(0f);
        } else if (style == 3) {
            v.setAlpha(0f);
        } else if (style != 0) {
            // остальные растут из своего нижнего угла
            v.setPivotX(out ? v.getMeasuredWidth() : 0);
            v.setPivotY(v.getMeasuredHeight());
            if (style == 2) {
                v.setScaleX(0.6f);
                v.setScaleY(0.6f);
            } else if (style == 4) {
                v.setScaleX(0.15f);
                v.setScaleY(0.15f);
                v.setAlpha(0f);
            } else if (style == 5) {
                v.setRotation(side * 14f);
                v.setAlpha(0f);
            } else {
                v.setScaleX(1.12f);
                v.setScaleY(0.55f);
                v.setAlpha(0f);
            }
        }
    }

    /** К чему прийти в конце. */
    public static android.view.ViewPropertyAnimator runAppear(android.view.ViewPropertyAnimator a, int style) {
        switch (style) {
            case 1: return a.translationX(0).alpha(1f);
            case 2: return a.scaleX(1f).scaleY(1f);
            case 3: return a.alpha(1f);
            case 4: return a.scaleX(1f).scaleY(1f).alpha(1f);
            case 5: return a.rotation(0f).alpha(1f);
            case 6: return a.scaleX(1f).scaleY(1f).alpha(1f);
        }
        return a;
    }

    public static android.animation.TimeInterpolator appearInterpolator(int style, android.animation.TimeInterpolator def) {
        switch (style) {
            case 2: return new android.view.animation.OvershootInterpolator(1.8f);
            case 4: return org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_QUINT;
            case 5: return new android.view.animation.OvershootInterpolator(2.6f);
            case 6: return new android.view.animation.OvershootInterpolator(3.4f);
        }
        return def;
    }

    public static long appearDuration(int style) {
        return style >= 4 ? 420 : 320;
    }

    /** Вернуть ячейку в обычный вид: её переиспользует список. */
    public static void resetAppear(View v) {
        v.setTranslationX(0);
        v.setTranslationY(0);
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setRotation(0f);
        v.setAlpha(1f);
        if (Build.VERSION.SDK_INT >= 28) v.resetPivot();
    }

    // ===================== 🎨 конструктор темы =====================

    public static final int THEME_DAY_ID = 71, THEME_NIGHT_ID = 72;
    public static final String[] COLOR_KEYS = {"ctOut", "ctIn", "ctBg", "ctHeader", "ctAccent"};
    public static final String[] COLOR_TITLES = {"Мои пузыри", "Пузыри собеседника", "Фон чата", "Шапка", "Акцент"};
    public static final int[] PALETTE = {
            0xFFFF7EB3, 0xFFFF4FA3, 0xFFE53935, 0xFFFF7043, 0xFFFFB347, 0xFFFFD452,
            0xFF8BC34A, 0xFF1FBF8F, 0xFF26C6DA, 0xFF4A9BFF, 0xFF3F51B5, 0xFF7C3AED,
            0xFFB57BFF, 0xFFD946EF, 0xFF795548, 0xFF9E9E9E, 0xFF263238, 0xFF0F0C29,
            0xFFFFFFFF, 0xFFF5F0FF, 0xFFFFE4F1, 0xFFE3FBF3, 0xFF1E1E2E, 0xFF000000};

    public static int customColor(int index, boolean dark) {
        int def;
        switch (index) {
            case 0: def = dark ? 0xFF7C3AED : 0xFFE9D5FF; break;
            case 1: def = dark ? 0xFF1E1E2E : 0xFFFFFFFF; break;
            case 2: def = dark ? 0xFF0F0C29 : 0xFFF5F0FF; break;
            case 3: def = dark ? 0xFF1A1440 : 0xFF8B5CF6; break;
            default: def = 0xFFB57BFF; break;
        }
        return integer(COLOR_KEYS[index] + (dark ? "N" : "D"), def);
    }

    public static boolean customThemeDark() {
        return bool("ctDark", true);
    }

    /** Добавить «Свою» тему к встроенным Day/Night (вызывается из SladkiyThemes.addTo). */
    public static void addCustomAccent(Theme.ThemeInfo info, boolean night) {
        int out = customColor(0, night);
        int bg = customColor(2, night);
        info.addSladkiyAccent(night ? THEME_NIGHT_ID : THEME_DAY_ID, customColor(4, night), out, out, out, out,
                bg, shade(bg, 0.08f, night), shade(bg, 0.04f, night), shade(bg, 0.1f, night));
    }

    private static int shade(int c, float k, boolean dark) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        if (dark) {
            r = Math.min(255, (int) (r + 255 * k)); g = Math.min(255, (int) (g + 255 * k)); b = Math.min(255, (int) (b + 255 * k));
        } else {
            r = (int) (r * (1 - k)); g = (int) (g * (1 - k)); b = (int) (b * (1 - k));
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static boolean isLight(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000 > 150;
    }

    /** Вызывается из Theme.ThemeAccent.fillAccentColors: свои цвета шапки и входящих пузырей. */
    public static void applyThemeOverrides(int accentId, SparseIntArray colors) {
        if (accentId != THEME_DAY_ID && accentId != THEME_NIGHT_ID || !ready()) return;
        boolean night = accentId == THEME_NIGHT_ID;
        int header = customColor(3, night);
        int in = customColor(1, night);
        int out = customColor(0, night);
        int headerText = isLight(header) ? 0xFF1B1B1F : 0xFFFFFFFF;
        colors.put(Theme.key_actionBarDefault, header);
        colors.put(Theme.key_actionBarDefaultIcon, headerText);
        colors.put(Theme.key_actionBarDefaultTitle, headerText);
        colors.put(Theme.key_actionBarDefaultSubtitle, (headerText & 0x00FFFFFF) | 0xB0000000);
        colors.put(Theme.key_chat_inBubble, in);
        colors.put(Theme.key_chat_inBubbleSelected, shade(in, 0.08f, !isLight(in)));
        int inText = isLight(in) ? 0xFF1B1B1F : 0xFFFFFFFF;
        colors.put(Theme.key_chat_messageTextIn, inText);
        int outText = isLight(out) ? 0xFF1B1B1F : 0xFFFFFFFF;
        colors.put(Theme.key_chat_messageTextOut, outText);
    }

    /** Применить «Свою» тему (после правки цветов). */
    public static void applyCustomTheme(View from) {
        boolean night = customThemeDark();
        Theme.ThemeInfo info = Theme.getTheme(night ? "Night" : "Day");
        if (info == null) return;
        Theme.ThemeAccent a = info.themeAccentsMap.get(night ? THEME_NIGHT_ID : THEME_DAY_ID);
        if (a != null) {
            int out = customColor(0, night);
            int bg = customColor(2, night);
            a.accentColor = customColor(4, night);
            a.myMessagesAccentColor = out;
            a.myMessagesGradientAccentColor1 = out;
            a.myMessagesGradientAccentColor2 = out;
            a.myMessagesGradientAccentColor3 = out;
            a.backgroundOverrideColor = bg;
            a.backgroundGradientOverrideColor1 = shade(bg, 0.08f, night);
            a.backgroundGradientOverrideColor2 = shade(bg, 0.04f, night);
            a.backgroundGradientOverrideColor3 = shade(bg, 0.1f, night);
        }
        info.setCurrentAccentId(night ? THEME_NIGHT_ID : THEME_DAY_ID);
        Theme.saveThemeAccents(info, true, false, true, false);
        Theme.switchThemeWithReveal(info, false, night ? THEME_NIGHT_ID : THEME_DAY_ID, from);
        MessagesController.getGlobalMainSettings().edit().putInt("sladkiy_theme", night ? THEME_NIGHT_ID : THEME_DAY_ID).apply();
    }

    // ===================== мелочи =====================

    public static void toast(String text) {
        AndroidUtilities.runOnUIThread(() -> {
            try {
                android.widget.Toast.makeText(ApplicationLoader.applicationContext, text, android.widget.Toast.LENGTH_SHORT).show();
            } catch (Exception ignore) {
            }
        });
    }

    public static String count(CharSequence s) {
        return s == null ? "0" : String.valueOf(s.length());
    }

    public static boolean isEmpty(CharSequence s) {
        return TextUtils.isEmpty(s);
    }
}

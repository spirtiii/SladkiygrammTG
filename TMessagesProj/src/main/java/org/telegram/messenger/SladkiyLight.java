package org.telegram.messenger;

import java.util.Calendar;

/**
 * SladkiyGram 12.0: лёгкий режим. Темы, цвета и значки остаются, а всё, что постоянно двигается и греет телефон, замирает:
 * живые фоны, стекло и размытие, снег, автозапуск видео, звук темы. Сами настройки не меняются и вернутся вместе с выключением.
 * Работает через энергосбережение Telegram ({@link LiteMode#getValue}): его и так спрашивает каждый эффект.
 */
public final class SladkiyLight {

    public static final String KEY = "light", KEY_LEVEL = "lightLevel";
    private static final String KEY_TOLD = "lightTold";
    public static final int[] LEVELS = {0, 10, 20, 30, 50};
    public static final String[] LEVEL_NAMES = {"Не включать", "10%", "20%", "30%", "50%"};

    private static volatile int read = -1, level;
    private static volatile boolean hand;

    private static void read() {
        int now = SladkiyFeatures.version;
        if (read == now || ApplicationLoader.applicationContext == null) return;
        hand = SladkiyFeatures.bool(KEY, false);
        level = LEVELS[levelIndex()];
        read = now;
    }

    /** Включён сам или из-за заряда. */
    static boolean on(int battery) {
        read();
        return hand || low(battery);
    }

    private static boolean low(int battery) {
        return level > 0 && battery >= 0 && battery <= level;
    }

    public static boolean byHand() {
        read();
        return hand;
    }

    /** Сейчас работает только потому, что садится батарея. */
    public static boolean byBattery() {
        read();
        return !hand && low(LiteMode.getBatteryLevel());
    }

    public static void set(boolean on) {
        SladkiyFeatures.put(KEY, on);
        LiteMode.isPowerSaverApplied(); // сразу скажет всем, кто слушает
    }

    /** Место в {@link #LEVELS}. */
    public static int levelIndex() {
        return Math.max(0, Math.min(LEVELS.length - 1, SladkiyFeatures.integer(KEY_LEVEL, 2)));
    }

    public static void setLevelIndex(int i) {
        SladkiyFeatures.put(KEY_LEVEL, i);
        LiteMode.isPowerSaverApplied();
    }

    /** Режим включился. Если сам, раз в день говорим об этом, иначе кажется, что живой фон сломался. */
    static void onApplied() {
        if (!byBattery()) return;
        int today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        if (SladkiyFeatures.integer(KEY_TOLD, 0) == today) return;
        SladkiyFeatures.put(KEY_TOLD, today);
        SladkiyFeatures.toast("Батарея садится, включился лёгкий режим");
    }
}

package org.telegram.messenger;

import android.os.SystemClock;

/**
 * SladkiyGram: ритм музыки, которая играет в плеере. По нему живёт фон темы. Громкость даёт {@link SladkiyEqualizer#level},
 * она уже привязана к моменту, когда звук доходит до уха. Близнец в вебе — beat.ts.
 */
public final class SladkiyBeat {

    public static final String KEY = "beatBg";

    public static boolean enabled() {
        return SladkiyFeatures.bool(KEY, true);
    }

    /** on — музыка играет (плавно 0…1), hit — удар и его затухание, loud — громкость, dance — на сколько секунд фон убежал вперёд. */
    public static float on, hit, loud;
    public static double dance;
    /** Сколько ударов было: по нему огоньки загораются по очереди. */
    public static int count;

    private static float average;
    private static long last, struck;

    /** Можно звать из каждого вида, который рисует фон: за один кадр посчитается один раз. */
    public static void step() {
        long now = SystemClock.elapsedRealtime();
        if (now == last) return;
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        boolean wanted = enabled() && SladkiyBurst.allowed();
        float bass = wanted ? SladkiyEqualizer.level(true) : 0, all = wanted ? SladkiyEqualizer.level(false) : 0;
        on += ((all > 0.015f ? 1 : 0) - on) * Math.min(1, dt * 3.2f);
        if (on < 0.004f) on = 0;
        loud += (all - loud) * Math.min(1, dt * 7);
        average += (bass - average) * Math.min(1, dt * 2.4f);
        hit *= (float) Math.exp(-5.5 * dt);
        if (bass > 0.05f && bass > average * 1.28f + 0.02f && now - struck > 190) {
            struck = now;
            count++;
            hit = Math.min(1, 0.62f + (bass - average) * 1.6f);
        }
        dance += dt * on * loud * 1.8;
    }

    private SladkiyBeat() {
    }
}

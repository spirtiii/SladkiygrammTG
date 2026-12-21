package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.SladkiyBurst;
import org.telegram.messenger.SladkiyCandy;

/** SladkiyGram: живая конфета на экране входа вместо самолётика. Качается, время от времени прыгает, прыгает от нажатия. */
public class SladkiyIntroCandy extends View {

    private static final int REST = 2400, HIDE = 180;
    private static final int ASSEMBLE = 0, SWAY = 1, JUMP = 2, HIDING = 3, HIDDEN = 4;

    private final SladkiyCandy candy = new SladkiyCandy();
    private int state = ASSEMBLE;
    private long since;

    public SladkiyIntroCandy(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void go(int next) {
        state = next;
        since = SystemClock.uptimeMillis();
        invalidate();
    }

    public void restart() {
        if (state != HIDING && state != HIDDEN) go(ASSEMBLE);
    }

    /** Конфета есть только на первой странице. */
    public void setPage(int page) {
        boolean hidden = state == HIDING || state == HIDDEN;
        if (page == 0 && hidden) go(ASSEMBLE);
        else if (page != 0 && !hidden) go(HIDING);
    }

    /** @param x, y — точка в окне. */
    public boolean poke(float x, float y) {
        if (state != SWAY) return false;
        int[] at = new int[2];
        getLocationInWindow(at);
        if (Math.hypot(x - at[0] - getWidth() / 2f, y - at[1] - getHeight() / 2f) > getHeight() / 2f) return false;
        go(JUMP);
        SladkiyBurst.from(this, SladkiyBurst.CANDY);
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (state == HIDDEN) return;
        long now = SystemClock.uptimeMillis();
        if (since == 0) since = now;
        float ms = now - since, cx = getWidth() / 2f, cy = getHeight() / 2f, r = dp(32);
        canvas.save();
        switch (state) {
            case ASSEMBLE:
                candy.assemble(ms);
                if (ms >= SladkiyCandy.ASSEMBLE) go(JUMP);
                break;
            case JUMP:
                candy.jump(ms);
                if (ms >= SladkiyCandy.JUMP) go(SWAY);
                break;
            case SWAY:
                // размах плавно растёт и затухает, чтобы прыжок начинался из покоя
                candy.sway(ms / 1000f * Math.PI, (float) Math.sin(Math.PI * SladkiyCandy.part(ms, 0, REST)));
                if (ms >= REST) go(JUMP);
                break;
            case HIDING: {
                float p = SladkiyCandy.part(ms, 0, HIDE);
                candy.rest();
                canvas.translate(dp(60) * p * p, -dp(50) * p * p);
                canvas.rotate(200 * p * p, cx, cy);
                canvas.scale(1f - p, 1f - p, cx, cy);
                if (p >= 1f) state = HIDDEN;
                break;
            }
        }
        candy.draw(canvas, cx, cy, r, dp(10)); // в прыжке не выходит за круг
        canvas.restore();
        postInvalidateOnAnimation();
    }
}

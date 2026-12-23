package org.telegram.messenger;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;

/**
 * SladkiyGram 12.0: дорога от телефона до сервера на экране VPN. Выключен — посередине разрыв, включается — концы сходятся,
 * работает — по трубе в обе стороны едут конфеты, и тем быстрее, чем больше идёт данных.
 */
public class SladkiyVpnRoad extends View {

    private static final float LANE = 4.5f, STEP = 26, GAP = 34;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), pipe = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path road = new Path(), part = new Path();
    private final PathMeasure measure = new PathMeasure();
    private final float[] at = new float[2], tan = new float[2];
    private final SladkiyLive live = new SladkiyLive();
    private final Drawable globe;
    private Drawable picture;
    private SladkiyThemes.Sweet theme, loading;

    private int state;
    private float join, flow, speed = 1, wantSpeed = 1, shift;
    private long last;

    public SladkiyVpnRoad(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        pipe.setStyle(Paint.Style.STROKE);
        pipe.setStrokeCap(Paint.Cap.ROUND);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeCap(Paint.Cap.ROUND);
        globe = ContextCompat.getDrawable(context, R.drawable.msg_language).mutate();
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(12));
            }
        });
    }

    /** @param bytes сколько пришло и ушло за последнюю секунду */
    public void set(int state, long bytes, boolean animated) {
        this.state = state;
        wantSpeed = 1 + (float) Math.min(2.4, Math.log10(1 + bytes / 20_000d));
        if (!animated || !moves()) {
            join = joined();
            flow = state == SladkiyVpn.ON ? 1 : 0;
        }
        invalidate();
    }

    private static boolean moves() {
        return SladkiyBurst.allowed();
    }

    private float joined() {
        return state == SladkiyVpn.ON ? 1 : state == SladkiyVpn.CONNECTING || state == SladkiyVpn.WAITING ? 0.55f : 0;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0 : Math.min(0.05f, (now - last) / 1000f);
        last = now;
        boolean moves = moves();
        float to = joined(), flows = state == SladkiyVpn.ON ? 1 : 0;
        if (moves) {
            join += (to - join) * Math.min(1, dt * 7);
            flow += (flows - flow) * Math.min(1, dt * 3);
            speed += (wantSpeed - speed) * Math.min(1, dt * 2);
            shift += dt * 34 * speed;
            if (Math.abs(join - to) < 0.004f) join = to;
        } else {
            join = to;
            flow = flows;
        }

        int w = getWidth(), h = getHeight();
        int surface = Theme.getColor(Theme.key_windowBackgroundWhite), accent = Theme.getColor(Theme.key_featuredStickers_addButton);
        int text = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText);
        boolean art = prepare();
        if (art) {
            int pw = picture.getIntrinsicWidth(), ph = picture.getIntrinsicHeight(), nh = Math.round(ph * (w / (float) pw));
            int top = Math.max(h - nh, -Math.round(nh * SladkiyProfileArt.window(theme.art)));
            picture.setBounds(0, top, w, top + nh);
            picture.draw(canvas);
            live.drawBehind(this, canvas, picture, 0);
            canvas.drawColor(ColorUtils.setAlphaComponent(surface, 70));
        } else {
            canvas.drawColor(ColorUtils.blendARGB(surface, accent, 0.12f));
        }

        float r = dp(27), left = dp(24) + r, right = w - dp(24) - r, mid = h / 2f;
        road.rewind();
        road.moveTo(left, mid);
        road.cubicTo(left + (right - left) * 0.42f, mid - dp(34), right - (right - left) * 0.42f, mid + dp(34), right, mid);
        measure.setPath(road, false);
        float length = measure.getLength(), gap = dp(GAP) * (1 - join) / 2;
        pipe.setColor(surface);
        pipe.setStrokeWidth(dp(24));
        edge.setColor(ColorUtils.setAlphaComponent(text, 46));
        edge.setStrokeWidth(dp(24) + dpf2(1.5f));
        for (int side = 0; side < 2; side++) {
            part.rewind();
            if (gap <= 0) {
                if (side == 1) break;
                part.addPath(road);
            } else measure.getSegment(side == 0 ? 0 : length / 2 + gap + dp(12), side == 0 ? length / 2 - gap - dp(12) : length, part, true);
            canvas.drawPath(part, edge);
            canvas.drawPath(part, pipe);
        }

        int busy = ColorUtils.blendARGB(surface, accent, 0.45f);
        if (state == SladkiyVpn.CONNECTING || flow > 0.01f) {
            float step = dp(STEP);
            // туда — ярче, обратно — светлее, у каждого своя полоса
            for (int lane = 0; lane < 2; lane++) {
                if (lane == 1 && flow <= 0.01f) break;
                fill.setColor(lane == 0 ? accent : busy);
                float move = dpf2(shift) % step;
                for (float d = r + move - step; d < length - r + step; d += step) {
                    float pos = lane == 0 ? d : length - d;
                    if (pos < 0 || pos > length) continue;
                    float alpha = Math.min(1, Math.min(pos - r * 0.8f, length - r * 0.8f - pos) / dp(14));
                    float near = Math.abs(pos - length / 2) - gap - dp(14);
                    if (flow < 1 && gap > 0) alpha *= pos < length / 2 ? Math.max(0, Math.min(1, near / dp(20))) : flow; // пока не соединилось, дальше разрыва не едут
                    if (alpha <= 0 || !measure.getPosTan(pos, at, tan)) continue;
                    float side = lane == 0 ? -dp(LANE) : dp(LANE);
                    fill.setAlpha((int) (255 * alpha));
                    float turn = (float) Math.toDegrees(Math.atan2(tan[1], tan[0])) + (lane == 0 ? 0 : 180);
                    SladkiyCandy.drawFlat(canvas, at[0] - tan[1] * side, at[1] + tan[0] * side, dpf2(3.6f), turn, fill);
                }
            }
        }

        end(canvas, left, mid, r, surface, text, 1);
        fill.setColor(accent);
        SladkiyCandy.drawFlat(canvas, left, mid, dp(11), 0, fill);
        end(canvas, right, mid, r, surface, text, 1);
        globe.setColorFilter(new PorterDuffColorFilter(ColorUtils.blendARGB(text, accent, Math.max(flow, 0)), PorterDuff.Mode.SRC_IN));
        int half = dp(14);
        globe.setBounds((int) right - half, (int) mid - half, (int) right + half, (int) mid + half);
        globe.draw(canvas);

        if (moves && isShown() && (join != to || state == SladkiyVpn.CONNECTING || flow > 0.01f)) postInvalidateOnAnimation();
        else last = 0;
    }

    private void end(Canvas canvas, float x, float y, float r, int surface, int line, float alpha) {
        fill.setColor(ColorUtils.setAlphaComponent(line, 46));
        canvas.drawCircle(x, y, r + dpf2(0.75f), fill);
        fill.setColor(surface);
        canvas.drawCircle(x, y, r, fill);
    }

    private boolean prepare() {
        SladkiyThemes.Sweet now = SladkiyThemes.current();
        if (now == null) {
            picture = null;
            theme = loading = null;
            return false;
        }
        if (now == theme && picture != null) return true;
        if (now != loading) {
            loading = now;
            Utilities.globalQueue.postRunnable(() -> {
                Drawable d = SladkiyThemes.picture(now);
                AndroidUtilities.runOnUIThread(() -> {
                    if (loading != now || d == null) return;
                    picture = d;
                    theme = now;
                    invalidate();
                });
            });
        }
        return false;
    }
}

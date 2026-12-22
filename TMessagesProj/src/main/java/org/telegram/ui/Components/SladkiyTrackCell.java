package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyMusic;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.List;

/** SladkiyGram: строка плеера — песня, исполнитель или плейлист. */
public class SladkiyTrackCell extends FrameLayout {

    private static final int HEIGHT = 64;

    private final Theme.ResourcesProvider provider;
    private final SladkiyCover[] covers = new SladkiyCover[4];
    private final TextPaint title = new TextPaint(Paint.ANTI_ALIAS_FLAG), info = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF(), part = new RectF();
    private final ImageView more;
    private MessageObject song;
    private String name = "", sub = "";
    private CharSequence nameLine, subLine;
    private int lineWidth, shown;
    private boolean round, divider;

    public SladkiyTrackCell(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setWillNotDraw(false);
        for (int i = 0; i < covers.length; i++) covers[i] = new SladkiyCover(this, provider);
        title.setTextSize(dp(16));
        title.setTypeface(AndroidUtilities.bold());
        info.setTextSize(dp(13.5f));
        more = new ImageView(context);
        more.setScaleType(ImageView.ScaleType.CENTER);
        more.setImageResource(R.drawable.ic_ab_other);
        more.setContentDescription("Ещё");
        addView(more, LayoutHelper.createFrame(48, 48, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 4, 0));
    }

    public static String time(int seconds) {
        return AndroidUtilities.formatShortDuration(seconds);
    }

    void song(MessageObject m, Utilities.Callback<View> onMore) {
        song = m;
        round = false;
        covers[0].set(m, false);
        shown = 1;
        text(m.getMusicTitle(), m.getMusicAuthor() + " · " + time((int) m.getDuration()), onMore);
    }

    void group(String name, String sub, List<SladkiyMusic.Song> songs, boolean round, Utilities.Callback<View> onMore) {
        song = null;
        this.round = round;
        shown = songs.size() >= 4 && !round ? 4 : 1;
        for (int i = 0; i < shown; i++) covers[i].set(i < songs.size() ? songs.get(i).object() : null, false);
        text(name, sub, onMore);
    }

    private void text(String name, String sub, Utilities.Callback<View> onMore) {
        this.name = name;
        this.sub = sub;
        lineWidth = 0;
        more.setVisibility(onMore == null ? GONE : VISIBLE);
        more.setOnClickListener(onMore == null ? null : onMore::run);
        more.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
        more.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, provider), 1));
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(HEIGHT), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        for (SladkiyCover c : covers) c.attach();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        for (SladkiyCover c : covers) c.detach();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        boolean now = song != null && MediaController.getInstance().isPlayingMessage(song), playing = now && !MediaController.getInstance().isMessagePaused();
        float r = round ? dp(24) : dp(12);
        rect.set(dp(16), dp(8), dp(64), dp(56));
        if (shown == 4) {
            for (int i = 0; i < 4; i++) {
                float x = rect.left + i % 2 * dp(25), y = rect.top + i / 2 * dp(25);
                part.set(x, y, x + dp(23), y + dp(23));
                covers[i].draw(canvas, part, dp(6), 1);
            }
        } else {
            covers[0].draw(canvas, rect, r, 1);
        }
        if (now) SladkiyCover.bars(canvas, rect, r, paint, playing, SystemClock.uptimeMillis());

        int left = dp(76), width = getWidth() - left - (more.getVisibility() == VISIBLE ? dp(52) : dp(16));
        if (lineWidth != width) {
            lineWidth = width;
            nameLine = TextUtils.ellipsize(name, title, width, TextUtils.TruncateAt.END);
            subLine = TextUtils.ellipsize(sub, info, width, TextUtils.TruncateAt.END);
        }
        title.setColor(Theme.getColor(now ? Theme.key_windowBackgroundWhiteBlueIcon : Theme.key_windowBackgroundWhiteBlackText, provider));
        info.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
        canvas.drawText(nameLine, 0, nameLine.length(), left, dp(28), title);
        canvas.drawText(subLine, 0, subLine.length(), left, dp(48), info);
        if (divider) canvas.drawLine(left, getHeight() - 1, getWidth(), getHeight() - 1, Theme.dividerPaint);
        if (playing && !LiteMode.isPowerSaverApplied()) postInvalidateDelayed(33);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo node) {
        super.onInitializeAccessibilityNodeInfo(node);
        node.setText(name + ", " + sub);
        node.setClassName("android.widget.Button");
    }

    private static class Group {
        String name, sub;
        List<SladkiyMusic.Song> songs;
        boolean round;
    }

    public static class Factory extends UItem.UItemFactory<SladkiyTrackCell> {
        static { setup(new Factory()); }

        @Override
        public SladkiyTrackCell createView(Context context, RecyclerListView listView, int account, int classGuid, Theme.ResourcesProvider provider) {
            return new SladkiyTrackCell(context, provider);
        }

        @SuppressWarnings("unchecked")
        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            SladkiyTrackCell cell = (SladkiyTrackCell) view;
            cell.divider = divider;
            Utilities.Callback<View> more = (Utilities.Callback<View>) item.object2;
            if (item.object instanceof SladkiyMusic.Song) cell.song(((SladkiyMusic.Song) item.object).object(), more);
            else if (item.object instanceof MessageObject) cell.song((MessageObject) item.object, more);
            else {
                Group g = (Group) item.object;
                cell.group(g.name, g.sub, g.songs, g.round, more);
            }
        }

        /** Песня: SladkiyMusic.Song или сообщение. */
        public static UItem song(int id, Object song, Utilities.Callback<View> more) {
            UItem item = UItem.ofFactory(Factory.class);
            item.id = id;
            item.object = song;
            item.object2 = more;
            return item;
        }

        public static UItem group(int id, String name, String sub, List<SladkiyMusic.Song> songs, boolean round, Utilities.Callback<View> more) {
            UItem item = UItem.ofFactory(Factory.class);
            Group g = new Group();
            g.name = name;
            g.sub = sub;
            g.songs = songs;
            g.round = round;
            item.id = id;
            item.object = g;
            item.object2 = more;
            return item;
        }

        @Override
        public boolean equals(UItem a, UItem b) {
            return a.id == b.id && (a.object instanceof Group ? b.object instanceof Group && ((Group) a.object).name.equals(((Group) b.object).name) : a.object.equals(b.object));
        }

        @Override
        public boolean contentsEquals(UItem a, UItem b) {
            if (!(a.object instanceof Group) || !(b.object instanceof Group)) return a.object == b.object;
            Group x = (Group) a.object, y = (Group) b.object;
            return x.sub.equals(y.sub) && x.songs.equals(y.songs);
        }
    }
}

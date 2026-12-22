package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SladkiyBurst;
import org.telegram.messenger.SladkiyEqualizer;
import org.telegram.messenger.SladkiyHome;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiyLyrics;
import org.telegram.messenger.SladkiyMusic;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.SladkiyMusicActivity;

import java.util.ArrayList;

/**
 * SladkiyGram: плеер на весь экран. Большая обложка дышит вместе с басом, сзади живой рисунок темы.
 * Обложку листают вбок, чтобы сменить песню, нажатие ставит на паузу.
 */
public class SladkiyPlayerSheet extends BottomSheet implements NotificationCenter.NotificationCenterDelegate {

    private static final int[] EVENTS = {NotificationCenter.messagePlayingDidStart, NotificationCenter.messagePlayingPlayStateChanged,
            NotificationCenter.messagePlayingDidReset, NotificationCenter.messagePlayingProgressDidChanged};

    /** Плеер вместо обычного, если его не выключили. */
    public static android.app.Dialog create(Context context, Theme.ResourcesProvider provider) {
        MessageObject m = MediaController.getInstance().getPlayingMessageObject();
        return SladkiyMusic.own() && m != null && m.isMusic() ? new SladkiyPlayerSheet(context) : new AudioPlayerAlert(context, provider);
    }

    private final Screen screen;

    public SladkiyPlayerSheet(Context context) {
        super(context, false, null);
        fixNavigationBar(Theme.getColor(Theme.key_windowBackgroundWhite));
        setBackgroundColor(0); // свои скруглённые углы рисует Screen
        setApplyTopPadding(false);
        setApplyBottomPadding(false);
        screen = new Screen(context, this);
        setCustomView(screen);
    }

    @Override
    public void show() {
        super.show();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) for (int e : EVENTS) NotificationCenter.getInstance(a).addObserver(this, e);
    }

    @Override
    public void dismiss() {
        super.dismiss();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) for (int e : EVENTS) NotificationCenter.getInstance(a).removeObserver(this, e);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.messagePlayingDidReset && MediaController.getInstance().getPlayingMessageObject() == null) {
            dismiss();
            return;
        }
        if (id == NotificationCenter.messagePlayingProgressDidChanged) screen.seek.invalidate();
        else screen.update(true);
    }

    // ===================== экран =====================

    /** Сам экран плеера. */
    public static class Screen extends FrameLayout {
        private final BottomSheet sheet;
        private final Stage stage;
        private final SladkiyLyricsView lyrics;
        private boolean words;
        final Seek seek;
        private final TextView title, artist, sleepLabel;
        private final ImageView like, shuffle, repeat;
        private final Play play;
        private final View wordsTool, eqTool, sleepTool;
        private final Runnable minute = this::tools;

        public Screen(Context context, BottomSheet sheet) {
            super(context);
            this.sheet = sheet;
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight() + dp(24), dp(24));
                }
            });
            setClipToOutline(true);
            addView(new SladkiyHome(context, true), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

            LinearLayout column = new LinearLayout(context);
            column.setOrientation(LinearLayout.VERTICAL);
            addView(column, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

            FrameLayout top = new FrameLayout(context);
            ImageView close = icon(context, R.drawable.msg_go_down, "Свернуть");
            close.setOnClickListener(v -> sheet.dismiss());
            top.addView(close, LayoutHelper.createFrame(48, 48, Gravity.LEFT | Gravity.CENTER_VERTICAL, 8, 0, 0, 0));
            TextView head = text(context, 15, true, Theme.key_windowBackgroundWhiteGrayText);
            head.setText("Сейчас играет");
            top.addView(head, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));
            ImageView more = icon(context, R.drawable.ic_ab_other, "Ещё");
            more.setOnClickListener(this::more);
            top.addView(more, LayoutHelper.createFrame(48, 48, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 8, 0));
            column.addView(top, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 56, 0, 4, 0, 0));

            stage = new Stage(context);
            lyrics = new SladkiyLyricsView(context);
            FrameLayout middle = new FrameLayout(context);
            middle.addView(stage, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            middle.addView(lyrics, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            column.addView(middle, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

            LinearLayout names = new LinearLayout(context);
            names.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout lines = new LinearLayout(context);
            lines.setOrientation(LinearLayout.VERTICAL);
            title = text(context, 22, true, Theme.key_windowBackgroundWhiteBlackText);
            title.setEllipsize(TextUtils.TruncateAt.MARQUEE);
            title.setMarqueeRepeatLimit(-1);
            title.setSelected(true);
            lines.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            artist = text(context, 16, false, Theme.key_windowBackgroundWhiteBlueIcon);
            artist.setEllipsize(TextUtils.TruncateAt.END);
            artist.setOnClickListener(v -> openArtist());
            lines.addView(artist, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));
            names.addView(lines, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
            like = icon(context, R.drawable.media_like, "В любимое");
            like.setOnClickListener(v -> like());
            ScaleStateListAnimator.apply(like, 0.15f, 2f);
            names.addView(like, LayoutHelper.createLinear(48, 48));
            column.addView(names, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 28, 8, 16, 0));

            seek = new Seek(context);
            column.addView(seek, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 56, 0, 4, 0, 0));

            LinearLayout buttons = new LinearLayout(context);
            buttons.setGravity(Gravity.CENTER);
            shuffle = icon(context, R.drawable.player_new_shuffle, "Перемешать");
            shuffle.setOnClickListener(v -> {
                MediaController.getInstance().setPlaybackOrderType(SharedConfig.shuffleMusic ? 0 : 2);
                tick(v);
                update(true);
            });
            Skip prev = new Skip(context, false), next = new Skip(context, true);
            prev.setOnClickListener(v -> stage.turn(false));
            next.setOnClickListener(v -> stage.turn(true));
            play = new Play(context);
            play.setOnClickListener(v -> toggle());
            repeat = icon(context, R.drawable.player_new_repeatall, "Повтор");
            repeat.setOnClickListener(v -> {
                SharedConfig.setRepeatMode((SharedConfig.repeatMode + 1) % 3);
                tick(v);
                update(true);
            });
            buttons.addView(shuffle, LayoutHelper.createLinear(48, 48));
            buttons.addView(prev, LayoutHelper.createLinear(64, 64, 10, 0, 10, 0));
            buttons.addView(play, LayoutHelper.createLinear(76, 76));
            buttons.addView(next, LayoutHelper.createLinear(64, 64, 10, 0, 10, 0));
            buttons.addView(repeat, LayoutHelper.createLinear(48, 48));
            column.addView(buttons, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 84, 0, 0, 0, 4));

            LinearLayout tools = new LinearLayout(context);
            TextView[] label = new TextView[1];
            wordsTool = tool(context, tools, R.drawable.msg_photo_text_regular, "Текст", null, v -> {
                tick(v);
                words(!words, true);
            });
            eqTool = tool(context, tools, R.drawable.msg_customize, "Эквалайзер", null, v -> SladkiyEqualizerSheet.show(context, null, this::tools));
            sleepTool = tool(context, tools, R.drawable.msg_stories_timer, "Таймер сна", label, v -> sleepSheet());
            sleepLabel = label[0];
            tool(context, tools, R.drawable.msg_addfolder, "В плейлист", null, v -> {
                long song = SladkiyMusic.id(stage.message());
                if (song != 0) addSheet(context, stage.message().currentAccount, song);
            });
            tool(context, tools, R.drawable.msg_list, "Дальше", null, v -> queueSheet());
            column.addView(tools, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 64, 8, 4, 8, 12));
            words(SladkiyFeatures.bool(SladkiyLyrics.KEY_OPEN, false), false);
            update(false);
        }

        /** Вместо обложки — текст песни. Плеер запомнит выбор. */
        private void words(boolean on, boolean animated) {
            words = on;
            if (animated) SladkiyFeatures.put(SladkiyLyrics.KEY_OPEN, on);
            if (on) lyrics.set(MediaController.getInstance().getPlayingMessageObject());
            setKeepScreenOn(on); // текст читают, а не трогают
            paintTool(wordsTool, on);
            wordsTool.setSelected(on);
            swap(lyrics, on, animated);
            swap(stage, !on, animated);
        }

        private static void swap(View v, boolean show, boolean animated) {
            v.animate().cancel();
            if (!animated) {
                v.setAlpha(show ? 1 : 0);
                v.setVisibility(show ? VISIBLE : INVISIBLE);
                return;
            }
            if (show) v.setVisibility(VISIBLE);
            v.animate().alpha(show ? 1 : 0).scaleX(show ? 1 : 0.94f).scaleY(show ? 1 : 0.94f).setDuration(260).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                    .withEndAction(show ? null : () -> v.setVisibility(INVISIBLE)).start();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightSpec), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            removeCallbacks(minute);
        }

        private static TextView text(Context context, int size, boolean bold, int key) {
            TextView t = new TextView(context);
            t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            t.setTextColor(Theme.getColor(key));
            t.setSingleLine(true);
            if (bold) t.setTypeface(AndroidUtilities.bold());
            return t;
        }

        private static ImageView icon(Context context, int res, String name) {
            ImageView v = new ImageView(context);
            v.setScaleType(ImageView.ScaleType.CENTER);
            v.setImageResource(res);
            v.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            v.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 1));
            v.setContentDescription(name);
            return v;
        }

        private static View tool(Context context, LinearLayout row, int res, String name, TextView[] label, View.OnClickListener click) {
            LinearLayout box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            ImageView i = new ImageView(context);
            i.setImageResource(res);
            i.setScaleType(ImageView.ScaleType.CENTER);
            box.addView(i, LayoutHelper.createLinear(28, 28));
            TextView t = text(context, 12, false, Theme.key_windowBackgroundWhiteGrayText);
            t.setText(name);
            t.setGravity(Gravity.CENTER);
            box.addView(t, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));
            if (label != null) label[0] = t;
            box.setBackground(Theme.createRadSelectorDrawable(Theme.getColor(Theme.key_listSelector), 16, 16));
            box.setOnClickListener(click);
            box.setContentDescription(name);
            row.addView(box, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
            paintTool(box, false);
            return box;
        }

        private static void paintTool(View box, boolean on) {
            int color = Theme.getColor(on ? Theme.key_windowBackgroundWhiteBlueIcon : Theme.key_windowBackgroundWhiteGrayText);
            ((ImageView) ((LinearLayout) box).getChildAt(0)).setColorFilter(color);
            ((TextView) ((LinearLayout) box).getChildAt(1)).setTextColor(color);
        }

        private static void tick(View v) {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }

        void update(boolean animated) {
            MessageObject m = MediaController.getInstance().getPlayingMessageObject();
            if (m == null || !m.isMusic()) return;
            stage.set(m);
            if (words) {
                lyrics.set(m);
                lyrics.invalidate();
            }
            String name = m.getMusicTitle(), by = m.getMusicAuthor();
            if (!TextUtils.equals(title.getText(), name)) title.setText(name);
            artist.setText(by);
            play.set(!MediaController.getInstance().isMessagePaused(), animated);
            paintLike(SladkiyMusic.liked(m.currentAccount, SladkiyMusic.id(m)));
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon), gray = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText);
            shuffle.setColorFilter(SharedConfig.shuffleMusic ? accent : gray);
            repeat.setImageResource(SharedConfig.repeatMode == 2 ? R.drawable.player_new_repeatone : R.drawable.player_new_repeatall);
            repeat.setColorFilter(SharedConfig.repeatMode != 0 ? accent : gray);
            repeat.setContentDescription(SharedConfig.repeatMode == 2 ? "Повтор песни" : SharedConfig.repeatMode == 1 ? "Повтор списка" : "Повтор выключен");
            seek.invalidate();
            tools();
        }

        private void tools() {
            removeCallbacks(minute);
            paintTool(eqTool, SladkiyEqualizer.on());
            long left = SladkiyMusic.sleepLeft();
            paintTool(sleepTool, left != 0);
            sleepLabel.setText(left == 0 ? "Таймер сна" : left < 0 ? "до конца" : "ещё " + (left + 59999) / 60000 + " мин");
            if (left > 0) postDelayed(minute, 10000);
        }

        private void toggle() {
            MediaController c = MediaController.getInstance();
            MessageObject m = c.getPlayingMessageObject();
            if (m == null) return;
            tick(play);
            if (c.isMessagePaused()) c.playMessage(m);
            else c.pauseMessage(m);
        }

        private void paintLike(boolean on) {
            like.setImageResource(on ? R.drawable.media_like_active : R.drawable.media_like);
            like.setColorFilter(on ? 0xFFFF3B5C : Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            like.setContentDescription(on ? "Убрать из любимого" : "В любимое");
        }

        private void like() {
            MessageObject m = stage.message();
            long id = SladkiyMusic.id(m);
            if (id == 0) return;
            boolean on = SladkiyMusic.toggle(m.currentAccount, SladkiyMusic.playlists(m.currentAccount).get(0), id);
            tick(like);
            paintLike(on);
            if (on && SladkiyBurst.allowed()) SladkiyBurst.from(like, SladkiyBurst.HEARTS);
        }

        private void openArtist() {
            MessageObject m = stage.message();
            BaseFragment last = LaunchActivity.getSafeLastFragment();
            if (m == null || last == null || TextUtils.isEmpty(m.getMusicAuthor(false))) return;
            sheet.dismiss();
            last.presentFragment(SladkiyMusicActivity.artist(m.getMusicAuthor(false)));
        }

        private void more(View v) {
            MessageObject m = stage.message();
            if (m == null) return;
            ViewGroup root = sheet.getContainer();
            ItemOptions o = ItemOptions.makeOptions(root, null, v);
            o.add(R.drawable.msg_openin, "Открыть в чате", () -> openChat(sheet, m));
            o.add(R.drawable.msg_filled_data_music, "Вся музыка", () -> {
                BaseFragment last = LaunchActivity.getSafeLastFragment();
                sheet.dismiss();
                if (last != null && !(last instanceof SladkiyMusicActivity)) last.presentFragment(new SladkiyMusicActivity());
            });
            for (float speed : new float[]{1f, 1.25f, 1.5f, 2f}) {
                if (m.getDuration() < 600) break; // Telegram меняет скорость только у длинных записей
                o.addChecked(Math.abs(MediaController.getInstance().getPlaybackSpeed(true) - speed) < 0.05f, "Скорость " + (speed == 1 ? "обычная" : (speed + "x").replace(".0", "").replace('.', ',')),
                        () -> MediaController.getInstance().setPlaybackSpeed(true, speed));
            }
            o.add(R.drawable.msg_openin, "Обычный плеер", () -> {
                Activity activity = AndroidUtilities.findActivity(getContext());
                sheet.dismiss();
                new AudioPlayerAlert(activity == null ? getContext() : activity, null).show();
            });
            o.setGravity(Gravity.RIGHT).show();
        }

        private void sleepSheet() {
            int[] minutes = {15, 30, 45, 60, 90};
            ArrayList<CharSequence> names = new ArrayList<>();
            for (int m : minutes) names.add(m == 60 ? "Час" : m == 90 ? "Полтора часа" : m + " минут");
            names.add("Когда доиграет песня");
            if (SladkiyMusic.sleepLeft() != 0) names.add("Выключить таймер");
            new BottomSheet.Builder(getContext()).setTitle("Выключить музыку через").setItems(names.toArray(new CharSequence[0]), (d, i) -> {
                if (i < minutes.length) SladkiyMusic.sleep(minutes[i]);
                else if (i == minutes.length) SladkiyMusic.sleepAfterSong();
                else SladkiyMusic.sleep(0);
                tools();
            }).show();
        }

        private void queueSheet() {
            Context context = getContext();
            ArrayList<MessageObject> queue = MediaController.getInstance().sgQueue(300);
            BottomSheet next = new BottomSheet(context, false, null);
            next.fixNavigationBar(Theme.getColor(Theme.key_dialogBackground));
            LinearLayout column = new LinearLayout(context);
            column.setOrientation(LinearLayout.VERTICAL);
            TextView head = text(context, 20, true, Theme.key_dialogTextBlack);
            head.setText("Дальше играет");
            column.addView(head, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 20, 14, 20, 8));
            UniversalRecyclerView list = new UniversalRecyclerView(context, UserConfig.selectedAccount, 0, true, (items, adapter) -> {
                for (int i = 0; i < queue.size(); i++) items.add(SladkiyTrackCell.Factory.song(i, queue.get(i), null));
            }, (item, view, position, x, y) -> {
                MediaController.getInstance().sgPlayAt((MessageObject) item.object);
                next.dismiss();
            }, null, null);
            list.adapter.setApplyBackground(false);
            column.addView(list, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, Math.min(520, queue.size() * 64 + 8)));
            next.setCustomView(column);
            next.show();
        }
    }

    static void openChat(BottomSheet sheet, MessageObject m) {
        BaseFragment last = LaunchActivity.getSafeLastFragment();
        if (last == null) return;
        if (sheet != null) sheet.dismiss();
        openChat(last, m.getDialogId(), m.getId());
    }

    public static void openChat(BaseFragment from, long did, int mid) {
        Bundle args = new Bundle();
        if (did > 0) args.putLong("user_id", did);
        else args.putLong("chat_id", -did);
        args.putInt("message_id", mid);
        if (from.getMessagesController().checkCanOpenChat(args, from)) from.presentFragment(new ChatActivity(args));
    }

    /** В какие плейлисты положить песню. Можно отметить несколько. */
    public static void addSheet(Context context, int account, long song) {
        BottomSheet.Builder b = new BottomSheet.Builder(context);
        b.setTitle("В какой плейлист", true);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        b.setCustomView(list);
        BottomSheet sheet = b.create();
        for (SladkiyMusic.Playlist p : SladkiyMusic.playlists(account)) {
            org.telegram.ui.Cells.CheckBoxCell cell = new org.telegram.ui.Cells.CheckBoxCell(context, 1, 21, null);
            cell.setText(p.name, null, p.songs.contains(song), false);
            cell.setBackground(Theme.getSelectorDrawable(false));
            cell.setOnClickListener(v -> cell.setChecked(SladkiyMusic.toggle(account, p, song), true));
            list.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
        }
        TextView add = Screen.text(context, 16, true, Theme.key_dialogTextBlue2);
        add.setText("Новый плейлист");
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setPadding(dp(21), 0, dp(21), 0);
        add.setBackground(Theme.getSelectorDrawable(false));
        add.setOnClickListener(v -> {
            BaseFragment last = LaunchActivity.getSafeLastFragment();
            if (last == null) return;
            sheet.dismiss();
            SladkiyInput.ask(last, "Новый плейлист", "", "Название", 40, false, name -> {
                if (name.trim().isEmpty()) return;
                SladkiyMusic.toggle(account, SladkiyMusic.create(account, name.trim()), song);
            });
        });
        list.addView(add, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
        sheet.show();
    }

    // ===================== обложка =====================

    /** Большая обложка и волны вокруг неё. */
    private static class Stage extends View {
        private static final int POINTS = 72;
        private final SladkiyCover[] covers = new SladkiyCover[3]; // предыдущая, эта, следующая
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wave = new Path();
        private final RectF rect = new RectF();
        private MessageObject message;
        private float bass, all, size = 0.88f, drag;
        private double phase;
        private long last;
        private boolean dragging;
        private float downX, downY;
        private VelocityTracker velocity;

        Stage(Context context) {
            super(context);
            for (int i = 0; i < 3; i++) covers[i] = new SladkiyCover(this, null);
            setContentDescription("Обложка. Нажми, чтобы поставить на паузу");
        }

        MessageObject message() {
            return message;
        }

        void set(MessageObject m) {
            message = m;
            MediaController c = MediaController.getInstance();
            covers[0].set(c.sgNeighbour(false), true);
            covers[1].set(m, true);
            covers[2].set(c.sgNeighbour(true), true);
            invalidate();
        }

        /** Сменить песню: обложка уезжает, следующая приезжает на её место. */
        void turn(boolean next) {
            MediaController c = MediaController.getInstance();
            boolean restart = !next && message != null && message.audioProgressSec > 10;
            if (!restart) {
                float step = side() + dp(20);
                // новая обложка уже стоит в центре, поэтому начинаем с того места, где она была
                drag += next ? step : -step;
                last = 0;
            }
            if (next) c.playNextMessage();
            else c.playPreviousMessage();
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            invalidate();
        }

        private float side() {
            return Math.min(getWidth() - dp(88), getHeight() - dp(64));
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
            long now = SystemClock.uptimeMillis();
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1000f);
            last = now;
            boolean playing = !MediaController.getInstance().isMessagePaused() && MediaController.getInstance().getPlayingMessageObject() != null;
            boolean calm = LiteMode.isPowerSaverApplied();
            float wantBass = playing && !calm ? SladkiyEqualizer.level(true) : 0, wantAll = playing && !calm ? SladkiyEqualizer.level(false) : 0;
            bass += (wantBass - bass) * Math.min(1, dt * (wantBass > bass ? 24 : 7));
            all += (wantAll - all) * Math.min(1, dt * (wantAll > all ? 18 : 5));
            float want = playing ? 1 : 0.88f;
            size += (want - size) * Math.min(1, dt * 9);
            if (!dragging) drag += -drag * Math.min(1, dt * 11);
            if (Math.abs(drag) < 0.5f && !dragging) drag = 0;
            phase += dt * (0.5 + all * 2.2);

            float side = side(), cx = getWidth() / 2f, cy = getHeight() / 2f, step = side + dp(20), near = 1 - Math.min(1, Math.abs(drag) / step);
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon);
            float half = side / 2 * size * (1 + bass * 0.03f);
            if (near > 0) {
                paint.setColor(Theme.multAlpha(accent, 0.14f * near));
                waves(canvas, cx + drag, cy, half + dp(4) + (dp(26) * all), dp(5) + dp(13) * all, -phase * 0.8, 5);
                paint.setColor(Theme.multAlpha(accent, 0.24f * near));
                waves(canvas, cx + drag, cy, half + dp(2) + (dp(15) * bass), dp(3) + dp(9) * bass, phase, 4);
            }
            for (int i = 0; i < 3; i++) {
                if (covers[i].message() == null) continue;
                float x = cx + drag + (i - 1) * step, close = Math.max(0, 1 - Math.abs(x - cx) / step);
                if (x + side / 2 < 0 || x - side / 2 > getWidth()) continue;
                float h = side / 2 * (0.88f + (size - 0.88f) * close) * (1 + bass * 0.03f * close);
                rect.set(x - h, cy - h, x + h, cy + h);
                covers[i].draw(canvas, rect, dp(28) * h * 2 / side, 0.35f + 0.65f * close);
            }
            boolean still = !playing && drag == 0 && Math.abs(want - size) < 0.002f && bass < 0.004f && all < 0.004f;
            if (!still && !(calm && drag == 0 && Math.abs(want - size) < 0.002f)) postInvalidateOnAnimation();
            else last = 0;
        }

        /** Мягкая волна вдоль скруглённого квадрата. */
        private void waves(Canvas canvas, float cx, float cy, float half, float swing, double turn, int lobes) {
            wave.rewind();
            float px = 0, py = 0, fx = 0, fy = 0;
            for (int i = 0; i <= POINTS + 1; i++) {
                double a = Math.PI * 2 * i / POINTS, c = Math.cos(a), s = Math.sin(a);
                double square = Math.pow(Math.pow(Math.abs(c), 5) + Math.pow(Math.abs(s), 5), -1 / 5.0);
                double r = half * square + swing * (0.5 + 0.3 * Math.sin(a * lobes + turn * 2) + 0.2 * Math.sin(a * (lobes + 3) - turn * 3));
                float x = cx + (float) (c * r), y = cy + (float) (s * r);
                if (i == 1) wave.moveTo(fx = (px + x) / 2, fy = (py + y) / 2);
                else if (i > 1) wave.quadTo(px, py, (px + x) / 2, (py + y) / 2);
                px = x;
                py = y;
            }
            wave.close();
            canvas.drawPath(wave, paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (velocity == null) velocity = VelocityTracker.obtain();
            velocity.addMovement(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getX() - downX;
                    if (!dragging && Math.abs(dx) > ViewConfiguration.get(getContext()).getScaledTouchSlop() && Math.abs(dx) > Math.abs(e.getY() - downY)) {
                        dragging = true;
                        downX = e.getX() - drag;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging) {
                        drag = e.getX() - downX;
                        SladkiyCover to = covers[drag < 0 ? 2 : 0];
                        if (to.message() == null) drag *= 0.3f; // дальше песен нет
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) {
                        velocity.computeCurrentVelocity(1000);
                        float v = velocity.getXVelocity();
                        dragging = false;
                        boolean next = drag < 0;
                        if (covers[next ? 2 : 0].message() != null && (Math.abs(drag) > side() * 0.3f || Math.abs(v) > dp(700) && v < 0 == next)) swipe(next);
                    } else if (Math.hypot(e.getX() - downX, e.getY() - downY) < dp(12)) {
                        performClick();
                    }
                    end();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    end();
                    return true;
            }
            return true;
        }

        /** Смахнули — значит, песню меняем точно, а не возвращаем в начало. */
        private void swipe(boolean next) {
            if (!next && message != null) message.audioProgressSec = 0;
            turn(next);
        }

        private void end() {
            if (velocity != null) velocity.recycle();
            velocity = null;
            invalidate();
        }

        @Override
        public boolean performClick() {
            super.performClick();
            MediaController c = MediaController.getInstance();
            if (message == null) return true;
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (c.isMessagePaused()) c.playMessage(message);
            else c.pauseMessage(message);
            return true;
        }
    }

    // ===================== перемотка и кнопки =====================

    static class Seek extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.text.TextPaint text = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
        private float held = -1, knob;

        Seek(Context context) {
            super(context);
            text.setTextSize(dp(12.5f));
            setContentDescription("Перемотка");
        }

        @Override
        protected void onDraw(Canvas canvas) {
            MessageObject m = MediaController.getInstance().getPlayingMessageObject();
            if (m == null) return;
            float l = dp(28), r = getWidth() - dp(28), y = dp(18), p = held >= 0 ? held : Math.max(0, Math.min(1, m.audioProgress));
            float want = held >= 0 ? 1 : 0;
            knob += (want - knob) * 0.3f;
            float h = dpf2(2.5f) + dpf2(1.5f) * knob;
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon), black = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
            paint.setColor(Theme.multAlpha(black, 0.12f));
            canvas.drawRoundRect(l, y - h, r, y + h, h, h, paint);
            if (m.bufferedProgress > 0) {
                paint.setColor(Theme.multAlpha(accent, 0.25f));
                canvas.drawRoundRect(l, y - h, l + (r - l) * Math.min(1, m.bufferedProgress), y + h, h, h, paint);
            }
            paint.setColor(accent);
            canvas.drawRoundRect(l, y - h, l + (r - l) * p, y + h, h, h, paint);
            canvas.drawCircle(l + (r - l) * p, y, dpf2(7) + dpf2(3) * knob, paint);
            int total = (int) m.getDuration();
            text.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            text.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(SladkiyTrackCell.time(held >= 0 ? (int) (total * held) : m.audioProgressSec), l, dp(44), text);
            text.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(SladkiyTrackCell.time(total), r, dp(44), text);
            if (Math.abs(want - knob) > 0.01f) postInvalidateOnAnimation();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                case MotionEvent.ACTION_MOVE:
                    held = Math.max(0, Math.min(1, (e.getX() - dp(28)) / (getWidth() - dp(56))));
                    break;
                case MotionEvent.ACTION_UP:
                    MessageObject m = MediaController.getInstance().getPlayingMessageObject();
                    if (m != null && held >= 0) MediaController.getInstance().seekToProgress(m, held);
                    held = -1;
                    break;
                case MotionEvent.ACTION_CANCEL:
                    held = -1;
                    break;
            }
            invalidate();
            return true;
        }
    }

    /** Главная кнопка: круг в цвет темы. */
    private static class Play extends FrameLayout {
        private final PlayPauseDrawable icon = new PlayPauseDrawable(28);

        Play(Context context) {
            super(context);
            int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(accent);
            setBackground(d);
            icon.setColor(onAccent(accent));
            ImageView v = new ImageView(context);
            v.setScaleType(ImageView.ScaleType.CENTER);
            v.setImageDrawable(icon);
            addView(v, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            icon.setParent(v);
            ScaleStateListAnimator.apply(this, 0.07f, 1.5f);
        }

        void set(boolean playing, boolean animated) {
            icon.setPause(playing, animated);
            setContentDescription(playing ? "Пауза" : "Играть");
        }
    }

    /** Белое или тёмное, смотря что виднее на цвете темы. */
    public static int onAccent(int accent) {
        double white = androidx.core.graphics.ColorUtils.calculateContrast(0xFFFFFFFF, accent | 0xFF000000);
        return white >= 2.4 ? 0xFFFFFFFF : 0xFF1A1522;
    }

    /** Следующая и предыдущая: два треугольника со скруглёнными углами. */
    static class Skip extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final boolean next;

        Skip(Context context, boolean next) {
            super(context);
            this.next = next;
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(dpf2(3));
            setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 1));
            setContentDescription(next ? "Следующая" : "Предыдущая");
            ScaleStateListAnimator.apply(this, 0.1f, 1.5f);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            paint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            if (!next) canvas.scale(-1, 1);
            float a = dpf2(7.5f);
            path.rewind();
            for (int i = 0; i < 2; i++) {
                float x = -dpf2(10.5f) + i * dpf2(10);
                path.moveTo(x, -a);
                path.lineTo(x + dpf2(9), 0);
                path.lineTo(x, a);
                path.close();
            }
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    // ===================== маленький плеер =====================

    /** Плашка снизу в библиотеке: что играет, пауза и следующая. */
    public static class Mini extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {
        private final SladkiyCover cover;
        private final TextView title, artist;
        private final PlayPauseDrawable icon = new PlayPauseDrawable(14);
        private final ImageView play;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Runnable changed;
        private MessageObject message;

        public Mini(Context context, Runnable open, Runnable changed) {
            super(context);
            this.changed = changed;
            setWillNotDraw(false);
            cover = new SladkiyCover(this, null);
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(20));
            d.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            setBackground(d);
            setClipToOutline(true);
            setElevation(dp(6));
            title = Screen.text(context, 15, true, Theme.key_windowBackgroundWhiteBlackText);
            title.setEllipsize(TextUtils.TruncateAt.END);
            artist = Screen.text(context, 13, false, Theme.key_windowBackgroundWhiteGrayText);
            artist.setEllipsize(TextUtils.TruncateAt.END);
            addView(title, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 68, 12, 108, 0));
            addView(artist, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 68, 33, 108, 0));
            play = new ImageView(context);
            play.setScaleType(ImageView.ScaleType.CENTER);
            icon.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon));
            play.setImageDrawable(icon);
            icon.setParent(play);
            play.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 1));
            play.setOnClickListener(v -> {
                MediaController c = MediaController.getInstance();
                if (message == null) return;
                if (c.isMessagePaused()) c.playMessage(message);
                else c.pauseMessage(message);
            });
            addView(play, LayoutHelper.createFrame(48, 48, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 54, 0));
            Skip next = new Skip(context, true);
            next.setScaleX(0.8f);
            next.setScaleY(0.8f);
            next.setStateListAnimator(null);
            next.setOnClickListener(v -> MediaController.getInstance().playNextMessage());
            addView(next, LayoutHelper.createFrame(48, 48, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 6, 0));
            setOnClickListener(v -> open.run());
            update(false);
        }

        public void update(boolean animated) {
            MessageObject m = MediaController.getInstance().getPlayingMessageObject();
            message = m != null && m.isMusic() ? m : null;
            setVisibility(message == null ? GONE : VISIBLE);
            if (message == null) return;
            cover.set(message, false);
            title.setText(message.getMusicTitle());
            artist.setText(message.getMusicAuthor());
            boolean playing = !MediaController.getInstance().isMessagePaused();
            icon.setPause(playing, animated);
            play.setContentDescription(playing ? "Пауза" : "Играть");
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            rect.set(dp(10), dp(10), dp(54), dp(54));
            cover.draw(canvas, rect, dp(12), 1);
            if (message == null) return;
            paint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueIcon));
            canvas.drawRect(0, getHeight() - dp(2), getWidth() * Math.max(0, Math.min(1, message.audioProgress)), getHeight(), paint);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            cover.attach();
            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) for (int e : EVENTS) NotificationCenter.getInstance(a).addObserver(this, e);
            update(false);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            cover.detach();
            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) for (int e : EVENTS) NotificationCenter.getInstance(a).removeObserver(this, e);
        }

        @Override
        public void didReceivedNotification(int id, int account, Object... args) {
            if (id == NotificationCenter.messagePlayingProgressDidChanged) {
                invalidate();
                return;
            }
            update(true);
            if (changed != null) changed.run();
        }
    }
}

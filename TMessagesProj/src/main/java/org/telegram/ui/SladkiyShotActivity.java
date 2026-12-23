package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.CharacterStyle;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiyFind;
import org.telegram.messenger.SladkiyShot;
import org.telegram.messenger.SladkiyThemes;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.TypefaceSpan;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * SladkiyGram: «Картинка из переписки» — выделенные сообщения на фоне сладкой темы. Рисует {@link SladkiyShot}.
 * Исчезающее, секретное, спрятанное и то, что запретили копировать, сюда не попадает: см. {@link #forbidden} и {@link #allowed}.
 */
public class SladkiyShotActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private static final String KEY_NAMES = "shotNames", KEY_TIME = "shotTime";
    private static final String HIDDEN = "•••";

    private final ArrayList<ImageReceiver> receivers = new ArrayList<>();
    private final ArrayList<ThemeCard> cards = new ArrayList<>();
    private final long dialogId;
    private final int skipped;
    private ArrayList<MessageObject> messages;

    private SladkiyShot shot;
    private SladkiyThemes.Sweet theme;
    private SladkiyShot.Look look;
    private boolean names, time, busy;
    private int loading;
    private Preview preview;
    private TextView note;

    /** Почему из этого чата картинку сделать нельзя, или null. */
    public static String forbidden(int account, long dialogId) {
        if (SladkiyFind.closed(account, dialogId)) return "Из скрытых и защищённых чатов картинку не сделать";
        if (MessagesController.getInstance(account).isPeerNoForwards(dialogId)) return "В этом чате запретили копировать сообщения";
        return null;
    }

    public static boolean allowed(MessageObject m) {
        if (m == null || m.messageOwner == null || m.isSponsored() || m.isDateObject || m.getId() == 0) return false;
        TLRPC.Message o = m.messageOwner;
        if (o.action != null && !(o.action instanceof TLRPC.TL_messageActionEmpty)) return false;
        return !o.noforwards && o.ttl == 0 && o.ttl_period == 0 && (o.media == null || o.media.ttl_seconds == 0) && !m.isVoiceOnce() && !m.isRoundOnce();
    }

    /** Открыть для этих сообщений. Порядок — как в чате. */
    public static void open(ChatActivity chat, List<MessageObject> from) {
        String why = chat.getCurrentEncryptedChat() != null ? "Из секретного чата картинку не сделать" : forbidden(chat.getCurrentAccount(), chat.getDialogId());
        ArrayList<MessageObject> good = new ArrayList<>();
        for (MessageObject m : from) if (allowed(m)) good.add(m);
        if (why == null && good.isEmpty()) why = from.isEmpty() ? "Здесь пока нет сообщений" : "Такие сообщения на картинку не попадают";
        if (why != null) {
            BulletinFactory.of(chat).createSimpleBulletin(R.raw.error, why).show();
            return;
        }
        chat.presentFragment(new SladkiyShotActivity(chat.getDialogId(), good, from.size() - good.size()));
    }

    private SladkiyShotActivity(long dialogId, ArrayList<MessageObject> messages, int skipped) {
        this.dialogId = dialogId;
        this.messages = messages;
        this.skipped = skipped;
    }

    @Override
    public boolean onFragmentCreate() {
        names = SladkiyFeatures.prefs().getBoolean(KEY_NAMES, true);
        time = SladkiyFeatures.prefs().getBoolean(KEY_TIME, true);
        theme = SladkiyShot.startTheme();
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.emojiLoaded);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiLoaded);
        for (ImageReceiver r : receivers) r.onDetachedFromWindow();
        receivers.clear();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (preview != null) preview.invalidate();
    }

    // ---------- сообщения ----------

    private ImageReceiver receiver() {
        ImageReceiver r = new ImageReceiver(preview);
        r.setAllowStartAnimation(false);
        r.setAllowStartLottieAnimation(false);
        r.setCrossfadeDuration(1);
        r.setDelegate((receiver, set, thumb, memCache) -> {
            if (preview != null) preview.invalidate();
        });
        r.onAttachedToWindow();
        receivers.add(r);
        return r;
    }

    private ImageReceiver avatar(TLObject who) {
        ImageReceiver r = receiver();
        AvatarDrawable letters = new AvatarDrawable();
        letters.setInfo(currentAccount, who);
        r.setForUserOrChat(who, letters);
        return r;
    }

    private String nameOf(TLObject who) {
        if (who instanceof TLRPC.User) return UserObject.getUserName((TLRPC.User) who);
        return who instanceof TLRPC.Chat ? ((TLRPC.Chat) who).title : "";
    }

    private void build() {
        TLRPC.Chat chat = dialogId < 0 ? getMessagesController().getChat(-dialogId) : null;
        boolean group = chat != null && (!ChatObject.isChannel(chat) || chat.megagroup);
        TLObject peer = getMessagesController().getUserOrChat(dialogId);
        boolean self = dialogId == getUserConfig().getClientUserId();
        ArrayList<SladkiyShot.Item> items = new ArrayList<>();
        HashMap<Long, ImageReceiver> avatars = new HashMap<>();
        for (MessageObject m : messages) {
            if (items.size() == SladkiyShot.MOST) break;
            SladkiyShot.Item i = item(m);
            if (group && !i.out) {
                TLObject who = getMessagesController().getUserOrChat(i.author);
                i.name = nameOf(who);
                if (who != null) {
                    i.avatar = avatars.get(i.author);
                    if (i.avatar == null) avatars.put(i.author, i.avatar = avatar(who));
                }
            }
            items.add(i);
        }
        shot = new SladkiyShot(items, group, self || peer == null ? null : nameOf(peer), group || self || peer == null ? null : avatar(peer));
    }

    private SladkiyShot.Item item(MessageObject m) {
        SladkiyShot.Item i = new SladkiyShot.Item();
        TLRPC.Message o = m.messageOwner;
        TLRPC.MessageMedia media = MessageObject.getMedia(o);
        i.out = m.isOutOwner();
        i.author = m.getFromChatId();
        i.time = LocaleController.getInstance().getFormatterDay().format(o.date * 1000L);
        i.day = LocaleController.formatDateChat(o.date, true);
        i.text = styled(o.message, o.entities, false);
        i.masked = styled(o.message, o.entities, true);
        boolean plain = false;
        if (m.isDice()) {
            i.text = i.masked = styled(m.getDiceEmoji(), null, false);
        } else if (m.isSticker() || m.isAnimatedSticker() || m.isVideoSticker()) {
            i.kind = SladkiyShot.STICKER;
            i.text = i.masked = null;
            sticker(i, m, m.getDocument());
        } else if (m.isRoundVideo()) {
            i.kind = SladkiyShot.ROUND;
            i.text = i.masked = null;
            i.image = photo(m);
        } else if (m.isVoice()) {
            i.kind = SladkiyShot.VOICE;
            i.info = AndroidUtilities.formatShortDuration((int) m.getDuration());
            i.wave = wave(m.getWaveform());
        } else if (m.isMusic()) {
            i.kind = SladkiyShot.FILE;
            i.song = true;
            i.title = m.getMusicTitle();
            i.note = m.getMusicAuthor();
        } else if (media instanceof TLRPC.TL_messageMediaPhoto || m.isVideo() || m.isGif() || m.isNewGif()) {
            i.kind = SladkiyShot.PICTURE;
            i.ratio = ratio(m);
            boolean video = !(media instanceof TLRPC.TL_messageMediaPhoto);
            if (m.hasMediaSpoilers()) i.title = video ? "Видео скрыто" : "Фото скрыто"; // спойлер остаётся спойлером
            else i.image = photo(m);
            if (video) i.info = "";
        } else if (media instanceof TLRPC.TL_messageMediaDocument && m.getDocument() != null) {
            i.kind = SladkiyShot.FILE;
            i.title = m.getDocumentName();
            if (TextUtils.isEmpty(i.title)) i.title = "Файл";
            i.note = AndroidUtilities.formatFileSize(m.getDocument().size);
        } else if (media instanceof TLRPC.TL_messageMediaPoll) {
            i.kind = SladkiyShot.FILE;
            i.title = "Опрос";
            TLRPC.Poll poll = ((TLRPC.TL_messageMediaPoll) media).poll;
            if (poll != null && poll.question != null && TextUtils.isEmpty(o.message)) {
                i.text = styled(poll.question.text, poll.question.entities, false);
                i.masked = styled(poll.question.text, poll.question.entities, true);
            }
        } else {
            plain = true;
        }
        if (plain && TextUtils.isEmpty(o.message)) {
            i.kind = SladkiyShot.FILE;
            i.title = media instanceof TLRPC.TL_messageMediaContact ? "Контакт"
                    : m.isLocation() ? "Геопозиция"
                    : media instanceof TLRPC.TL_messageMediaStory ? "История"
                    : media instanceof TLRPC.TL_messageMediaPaidMedia ? "Платное медиа" : "Сообщение";
        }
        if (o.fwd_from != null && dialogId != getUserConfig().getClientUserId()) {
            i.forwarded = true;
            i.from = m.getForwardedName();
        }
        MessageObject r = m.replyMessageObject;
        if (allowed(r) && o.reply_to != null && !(r.isTopicMainMessage)) {
            i.reply = true;
            i.replyAuthor = r.getFromChatId();
            i.replyName = nameOf(getMessagesController().getUserOrChat(i.replyAuthor));
            boolean words = !TextUtils.isEmpty(r.messageOwner.message);
            i.replyText = words ? styled(oneLine(r.messageOwner.message), r.messageOwner.entities, false) : r.messageText;
            i.replyMasked = words ? styled(oneLine(r.messageOwner.message), r.messageOwner.entities, true) : r.messageText;
        }
        return i;
    }

    /** Длина не меняется: на этот же текст ссылаются entities. */
    private static String oneLine(String s) {
        return s.replace('\n', ' ');
    }

    private static final class LinkStyle extends CharacterStyle {
        @Override
        public void updateDrawState(TextPaint p) {
            p.setColor(p.linkColor);
        }
    }

    /** Текст с оформлением. {@code mask} прячет ники, номера, почту и ссылки на людей. Спойлеры спрятаны всегда. */
    static CharSequence styled(String said, ArrayList<TLRPC.MessageEntity> entities, boolean mask) {
        if (TextUtils.isEmpty(said)) return "";
        SpannableStringBuilder s = new SpannableStringBuilder(said);
        ArrayList<int[]> closed = new ArrayList<>(); // что заменить: начало, конец, вид
        if (entities != null) {
            for (TLRPC.MessageEntity e : entities) {
                int from = Math.max(0, e.offset), to = Math.min(said.length(), e.offset + e.length);
                if (from >= to) continue;
                Object span = null;
                if (e instanceof TLRPC.TL_messageEntityBold) span = new TypefaceSpan(AndroidUtilities.bold());
                else if (e instanceof TLRPC.TL_messageEntityItalic) span = new StyleSpan(Typeface.ITALIC);
                else if (e instanceof TLRPC.TL_messageEntityUnderline) span = new UnderlineSpan();
                else if (e instanceof TLRPC.TL_messageEntityStrike) span = new StrikethroughSpan();
                else if (e instanceof TLRPC.TL_messageEntityCode || e instanceof TLRPC.TL_messageEntityPre) span = new TypefaceSpan(Typeface.MONOSPACE);
                else if (e instanceof TLRPC.TL_messageEntitySpoiler) closed.add(new int[]{from, to, 0});
                else if (e instanceof TLRPC.TL_messageEntityMention || e instanceof TLRPC.TL_messageEntityMentionName || e instanceof TLRPC.TL_inputMessageEntityMentionName) {
                    span = new LinkStyle();
                    if (mask) closed.add(new int[]{from, to, 1});
                } else if (e instanceof TLRPC.TL_messageEntityPhone || e instanceof TLRPC.TL_messageEntityEmail || e instanceof TLRPC.TL_messageEntityBankCard) {
                    span = new LinkStyle();
                    if (mask) closed.add(new int[]{from, to, 2});
                } else if (e instanceof TLRPC.TL_messageEntityUrl || e instanceof TLRPC.TL_messageEntityTextUrl) {
                    span = new LinkStyle();
                    String url = said.substring(from, to).toLowerCase();
                    if (mask && (url.contains("t.me/") || url.contains("telegram.me/") || url.startsWith("tg:"))) closed.add(new int[]{from, to, 2});
                } else if (e instanceof TLRPC.TL_messageEntityHashtag || e instanceof TLRPC.TL_messageEntityBotCommand) {
                    span = new LinkStyle();
                }
                if (span != null) s.setSpan(span, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        closed.sort((a, b) -> b[0] - a[0]);
        int edge = said.length();
        for (int[] c : closed) {
            if (c[1] > edge) c[1] = edge; // куски могут перекрываться
            if (c[0] >= c[1]) continue;
            s.replace(c[0], c[1], c[2] == 1 ? "@" + HIDDEN : HIDDEN);
            edge = c[0];
        }
        CharSequence ready = Emoji.replaceEmoji(s, SladkiyShot.textPaint().getFontMetricsInt(), false);
        return ready == null ? s : ready;
    }

    /** Полоска голосового: числа по пять бит подряд. */
    static float[] wave(byte[] packed) {
        if (packed == null || packed.length == 0) return null;
        int n = packed.length * 8 / 5;
        float[] w = new float[n];
        float top = 0.01f;
        for (int i = 0; i < n; i++) {
            int bit = i * 5, at = bit / 8, shift = bit % 8;
            int two = (packed[at] & 0xFF) | (at + 1 < packed.length ? (packed[at + 1] & 0xFF) << 8 : 0);
            w[i] = (two >> shift) & 31;
            top = Math.max(top, w[i]);
        }
        for (int i = 0; i < n; i++) w[i] /= top;
        return w;
    }

    private static String filter(float ratio) {
        float side = 870 / AndroidUtilities.density;
        int w = Math.max(1, Math.round(side)), h = Math.max(1, Math.round(side / ratio));
        return w + "_" + h;
    }

    private static float ratio(MessageObject m) {
        TLRPC.PhotoSize size = m.photoThumbs == null ? null : FileLoader.getClosestPhotoSizeWithSize(m.photoThumbs, AndroidUtilities.getPhotoSize());
        if (size != null && size.w > 0 && size.h > 0) return size.w / (float) size.h;
        return m.getDocument() == null ? 1 : ratio(m.getDocument());
    }

    private static float ratio(TLRPC.Document d) {
        for (TLRPC.DocumentAttribute a : d.attributes) if (a.w > 0 && a.h > 0) return a.w / (float) a.h;
        return 1;
    }

    private ImageReceiver photo(MessageObject m) {
        ImageReceiver r = receiver();
        if (m.photoThumbs == null || m.photoThumbs.isEmpty()) return r;
        TLRPC.PhotoSize big = FileLoader.getClosestPhotoSizeWithSize(m.photoThumbs, AndroidUtilities.getPhotoSize());
        TLRPC.PhotoSize small = FileLoader.getClosestPhotoSizeWithSize(m.photoThumbs, 40);
        r.setImage(ImageLocation.getForObject(big, m.photoThumbsObject), filter(ratio(m)),
                small == big ? null : ImageLocation.getForObject(small, m.photoThumbsObject), "40_40_b", m.strippedThumb, big == null ? 0 : big.size, "jpg", m, 0);
        return r;
    }

    private void sticker(SladkiyShot.Item i, MessageObject m, TLRPC.Document d) {
        if (d == null) return;
        i.ratio = ratio(d);
        i.image = receiver();
        int side = Math.round(460 / AndroidUtilities.density);
        TLRPC.PhotoSize thumb = FileLoader.getClosestPhotoSizeWithSize(d.thumbs, 320);
        boolean moves = m.isAnimatedSticker() || m.isVideoSticker();
        i.image.setImage(ImageLocation.getForDocument(d), side + "_" + side + (moves ? "_firstframe" : ""),
                ImageLocation.getForDocument(thumb, d), side + "_" + side, null, d.size, m.isAnimatedSticker() ? "tgs" : "webp", m, 1);
    }

    // ---------- экран ----------

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Картинка из переписки");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray));
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        preview = new Preview(context);
        scroll.addView(preview, LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 12, 0, 12));
        column.addView(scroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f, 0, 24, 0, 24, 0));

        HorizontalScrollView strip = new HorizontalScrollView(context);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setClipToPadding(false);
        strip.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout row = new LinearLayout(context);
        strip.addView(row);
        cards.clear();
        for (SladkiyThemes.Sweet s : SladkiyThemes.ALL) {
            ThemeCard card = new ThemeCard(context, s);
            cards.add(card);
            row.addView(card, LayoutHelper.createLinear(56, 72, 4, 4, 4, 4));
        }
        column.addView(strip, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 80, 0f, 0, 0, 0, 0, 8));
        strip.post(() -> {
            for (ThemeCard c : cards) if (c.theme == theme) strip.scrollTo(Math.max(0, c.getLeft() - (strip.getWidth() - c.getWidth()) / 2), 0);
        });

        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Theme.createRoundRectDrawable(dp(16), getThemedColor(Theme.key_windowBackgroundWhite)));
        panel.addView(toggle(context, "Имена и аватарки", names, true, on -> {
            names = on;
            SladkiyFeatures.prefs().edit().putBoolean(KEY_NAMES, on).apply();
        }), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
        panel.addView(toggle(context, "Время и дата", time, false, on -> {
            time = on;
            SladkiyFeatures.prefs().edit().putBoolean(KEY_TIME, on).apply();
        }), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
        column.addView(panel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0, 16, 0, 16, 0));

        note = new TextView(context);
        note.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        note.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        column.addView(note, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0, 32, 8, 32, 0));

        LinearLayout buttons = new LinearLayout(context);
        ButtonWithCounterView save = new ButtonWithCounterView(context, false, getResourceProvider()).setRound();
        save.setText("В галерею", false);
        save.setOnClickListener(v -> give(true));
        buttons.addView(save, LayoutHelper.createLinear(0, 48, 1f, 0, 0, 8, 0));
        ButtonWithCounterView share = new ButtonWithCounterView(context, getResourceProvider()).setRound();
        share.setText("Поделиться", false);
        share.setOnClickListener(v -> give(false));
        buttons.addView(share, LayoutHelper.createLinear(0, 48, 1f));
        column.addView(buttons, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0f, 0, 16, 12, 16, 12));

        for (ImageReceiver r : receivers) r.onDetachedFromWindow(); // экран пересобрали
        receivers.clear();
        build();
        load();
        fragmentView = root;
        return fragmentView;
    }

    private TextCheckCell toggle(Context context, String title, boolean on, boolean divider, Utilities.Callback<Boolean> done) {
        TextCheckCell cell = new TextCheckCell(context, getResourceProvider());
        cell.setTextAndCheck(title, on, divider);
        cell.setBackground(Theme.getSelectorDrawable(false));
        cell.setOnClickListener(v -> {
            cell.setChecked(!cell.isChecked());
            done.run(cell.isChecked());
            show();
        });
        return cell;
    }

    /** Рисунок темы читается с диска, поэтому в стороне. */
    private void load() {
        int turn = ++loading;
        SladkiyThemes.Sweet wanted = theme;
        SladkiyShot current = shot;
        Utilities.globalQueue.postRunnable(() -> {
            SladkiyShot.Look fresh = new SladkiyShot.Look(wanted, current);
            AndroidUtilities.runOnUIThread(() -> {
                if (turn != loading || shot != current) return;
                look = fresh;
                show();
            });
        });
    }

    private void show() {
        if (look == null || shot == null || preview == null) return;
        shot.set(look, names, time);
        preview.requestLayout();
        preview.invalidate();
        String text = names ? "" : "Имена, написанные в самих сообщениях, останутся";
        if (shot.shown() < messages.size()) text = "Поместились первые " + shot.shown() + " из " + messages.size() + (text.isEmpty() ? "" : ". " + text);
        else if (skipped > 0) text = "Исчезающие и защищённые сообщения пропущены" + (text.isEmpty() ? "" : ". " + text);
        note.setText(text);
        note.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void give(boolean toGallery) {
        if (busy || look == null || getParentActivity() == null) return;
        busy = true;
        Bitmap picture;
        try {
            picture = shot.render();
        } catch (Throwable e) { // длинной картинке могло не хватить памяти
            FileLog.e(e);
            busy = false;
            failed();
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            File file = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), "SladkiyGram-" + System.currentTimeMillis() + ".jpg");
            boolean saved = false;
            try (FileOutputStream out = new FileOutputStream(file)) {
                saved = picture.compress(Bitmap.CompressFormat.JPEG, 93, out);
            } catch (Exception e) {
                FileLog.e(e);
            }
            picture.recycle();
            boolean ok = saved;
            AndroidUtilities.runOnUIThread(() -> {
                busy = false;
                if (getParentActivity() == null) return;
                if (!ok) failed();
                else if (toGallery) MediaController.saveFile(file.getAbsolutePath(), getParentActivity(), 0, null, null, uri -> BulletinFactory.createSaveToGalleryBulletin(this, false, getResourceProvider()).show());
                else share(file);
            });
        });
    }

    private void share(File file) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("image/jpeg");
            intent.putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(getParentActivity(), ApplicationLoader.getApplicationId() + ".provider", file));
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(Intent.createChooser(intent, "Картинка из переписки"), 500);
        } catch (Exception e) {
            FileLog.e(e);
            failed();
        }
    }

    private void failed() {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не получилось сделать картинку").show();
    }

    /** Та же картинка, уменьшенная под ширину экрана. */
    private class Preview extends View {
        Preview(Context context) {
            super(context);
            setContentDescription("Как будет выглядеть картинка");
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
                }
            });
            setClipToOutline(true);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            setMeasuredDimension(w, look == null ? w : Math.round(shot.height() * (w / (float) SladkiyShot.W)));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (look == null) return;
            float k = getWidth() / (float) SladkiyShot.W;
            canvas.save();
            canvas.scale(k, k);
            shot.draw(canvas);
            canvas.restore();
        }
    }

    private class ThemeCard extends View {
        final SladkiyThemes.Sweet theme;
        private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private Bitmap bitmap;

        ThemeCard(Context context, SladkiyThemes.Sweet theme) {
            super(context);
            this.theme = theme;
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(dp(2));
            setContentDescription("Тема «" + theme.name + "»");
            setOnClickListener(v -> {
                if (SladkiyShotActivity.this.theme == theme) return;
                SladkiyShotActivity.this.theme = theme;
                for (ThemeCard c : cards) c.invalidate();
                load();
            });
            Utilities.globalQueue.postRunnable(() -> {
                Bitmap b = SladkiyThemes.card(theme);
                AndroidUtilities.runOnUIThread(() -> {
                    bitmap = b;
                    invalidate();
                });
            });
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean on = SladkiyShotActivity.this.theme == theme;
            float in = on ? dp(4) : 0;
            rect.set(in, in, getWidth() - in, getHeight() - in);
            if (bitmap != null) {
                BitmapShader shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                Matrix m = new Matrix();
                float k = Math.max(rect.width() / bitmap.getWidth(), rect.height() / bitmap.getHeight());
                m.setScale(k, k);
                m.postTranslate(rect.centerX() - bitmap.getWidth() * k / 2, rect.centerY() - bitmap.getHeight() * k / 2);
                shader.setLocalMatrix(m);
                art.setShader(shader);
                canvas.drawRoundRect(rect, dp(12) - in, dp(12) - in, art);
            }
            if (!on) return;
            ring.setColor(getThemedColor(Theme.key_featuredStickers_addButton));
            rect.set(dp(1), dp(1), getWidth() - dp(1), getHeight() - dp(1));
            canvas.drawRoundRect(rect, dp(11), dp(11), ring);
        }
    }
}

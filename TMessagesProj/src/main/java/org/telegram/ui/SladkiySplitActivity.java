package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.DragEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;

/**
 * SladkiyGram 7.0: «Два чата сразу» — второй чат в нижней половине экрана. Делит экран сам Android, поэтому границу
 * можно двигать, а клавиатура и окна в обеих половинах работают как обычно. Сообщение после удержания тащится
 * в другую половину и встаёт там в пересылку: уйдёт, когда нажмёшь «отправить».
 */
public class SladkiySplitActivity extends BubbleActivity {

    private static SladkiySplitActivity current;

    /** Открыт ли второй чат рядом: тогда удержание сообщения начинает перетаскивание. */
    public static boolean active() {
        return current != null && !current.isFinishing() && split(current);
    }

    private static boolean split(Activity activity) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInMultiWindowMode();
    }

    /** Чат открыли, пока рядом второй: пусть принимает перетащенное. */
    public static void attach(ChatActivity chat) {
        if (current != null && !chat.isInPreviewMode()) addDrop(chat);
    }

    // ===================== открыть =====================

    public static void open(ChatActivity chat) {
        Activity activity = chat.getParentActivity();
        if (activity == null) return;
        if (activity instanceof SladkiySplitActivity) {
            activity.finish(); // во второй половине эта кнопка убирает её
            return;
        }
        // раньше Android 12L приложение не может само разделить экран
        if (Build.VERSION.SDK_INT < 32 && !split(activity)) {
            chat.showDialog(new AlertDialog.Builder(activity, chat.getResourceProvider())
                    .setTitle("Два чата сразу")
                    .setMessage("На этом Android экран делится вручную: открой «Недавние», нажми на значок приложения и выбери «Разделить экран». Потом вернись сюда и нажми ещё раз.")
                    .setPositiveButton("Понятно", null)
                    .create());
            return;
        }
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("checkCanWrite", false);
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_DEFAULT);
        DialogsActivity picker = new DialogsActivity(args);
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topics) -> {
            long did = dids.get(0).dialogId;
            if (did == chat.getDialogId()) {
                SladkiyFeatures.toast("Этот чат уже открыт, выбери другой");
                return false;
            }
            if (DialogObject.isEncryptedDialog(did) || SladkiyFeatures.needsUnlock(chat.getCurrentAccount(), did)) {
                SladkiyFeatures.toast("Секретные чаты и чаты под PIN рядом не открываются");
                return false;
            }
            fragment.finishFragment();
            AndroidUtilities.runOnUIThread(() -> start(activity, chat, did), 350);
            return true;
        });
        chat.presentFragment(picker);
    }

    private static void start(Activity activity, ChatActivity chat, long did) {
        Intent intent = new Intent(activity, SladkiySplitActivity.class);
        intent.setAction("com.tmessages.openchat.split" + did);
        intent.putExtra(did > 0 ? "userId" : "chatId", Math.abs(did));
        intent.putExtra("currentAccount", chat.getCurrentAccount());
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        try {
            if (current != null) current.finish();
            activity.startActivity(intent);
            addDrop(chat);
        } catch (Exception e) {
            FileLog.e(e);
            SladkiyFeatures.toast("Телефон не дал открыть второй чат");
        }
    }

    /** Закрыть второе окно. */
    public static void sgClose() {
        if (current != null) current.finish();
    }

    // ===================== окно =====================

    @Override
    protected void onCreate(Bundle state) {
        current = this;
        super.onCreate(state);
        AndroidUtilities.enableEdgeToEdge(this);
        View content = findViewById(android.R.id.content);
        content.setBackgroundColor(Theme.getColor(Theme.key_actionBarDefault));
        // вверху экрана или без разделения шапка чата не должна заезжать под часы
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets top = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(0, top.top, 0, 0);
            return insets.inset(0, top.top, 0, 0);
        });
        AndroidUtilities.runOnUIThread(() -> {
            if (!isFinishing() && !split(this)) {
                SladkiyFeatures.toast("Телефон открыл чат на весь экран. Раздели вручную: «Недавние» → значок приложения → «Разделить экран»");
            }
        }, 1500);
    }

    private boolean wasSplit;

    @Override
    protected void onResume() {
        super.onResume();
        wasSplit |= split(this);
    }

    /** Границу довели до края — вторая половина закрыта и не висит в «Недавних». */
    @Override
    protected void onStop() {
        super.onStop();
        if (wasSplit && !split(this)) finish();
    }

    @Override
    protected void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    // ===================== перетаскивание =====================

    private static final String TYPE = "application/x-sladkiygram-message";

    private static final class Dragged {
        long dialogId;
        int account;
        final ArrayList<MessageObject> messages = new ArrayList<>();
        Runnable select; // отпустили на том же месте — обычное выделение
        float x = -1, y;
        boolean moved;
    }

    private static Dragged dragged;

    /** select — что было бы без перетаскивания. */
    public static boolean drag(ChatActivity chat, View view, Runnable select) {
        if (!active() || Build.VERSION.SDK_INT < Build.VERSION_CODES.N || !(view instanceof ChatMessageCell)) return false;
        MessageObject message = ((ChatMessageCell) view).getMessageObject();
        if (message == null || message.getId() <= 0 || !message.canForwardMessage() || message.messageOwner.noforwards || chat.isPeerNoForwards()
                || message.messageOwner.ttl != 0 || message.needDrawBluredPreview()) return false;
        Dragged d = new Dragged();
        d.dialogId = chat.getDialogId();
        d.account = chat.getCurrentAccount();
        d.messages.addAll(chat.sgWithGroup(message));
        d.select = select;
        addDrop(chat);
        try {
            // своего содержимого не отдаём: другие приложения получат пустоту
            ClipData data = new ClipData("SladkiyGram", new String[]{TYPE}, new ClipData.Item(""));
            dragged = d;
            if (view.startDragAndDrop(data, new Shadow((ChatMessageCell) view, d.messages.size()), null, View.DRAG_FLAG_GLOBAL)) return true;
        } catch (Exception e) {
            FileLog.e(e);
        }
        dragged = null;
        return false;
    }

    private static final class Shadow extends View.DragShadowBuilder {
        private final Bitmap photo;
        private final String text;
        private final int count;
        private final Theme.ResourcesProvider provider;
        private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        Shadow(ChatMessageCell cell, int count) {
            super(cell);
            this.count = count;
            provider = cell.getResourcesProvider();
            MessageObject m = cell.getMessageObject();
            ImageReceiver image = cell.getPhotoImage();
            photo = m.isPhoto() || m.isVideo() || m.isGif() || m.isRoundVideo() ? image.getBitmap() : null;
            CharSequence s = !TextUtils.isEmpty(m.caption) ? m.caption : m.messageText;
            text = s == null ? "Сообщение" : s.toString().replace('\n', ' ');
            paint.setTextSize(dp(15));
        }

        @Override
        public void onProvideShadowMetrics(Point size, Point touch) {
            size.set(dp(220), dp(76));
            touch.set(size.x / 2, size.y);
        }

        @Override
        public void onDrawShadow(Canvas canvas) {
            RectF r = new RectF(dp(10), dp(8), dp(210), dp(64));
            fill.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, provider));
            fill.setShadowLayer(dp(6), 0, dp(2), 0x40000000);
            canvas.drawRoundRect(r, dp(16), dp(16), fill);
            fill.clearShadowLayer();
            float x = r.left + dp(14);
            if (photo != null && !photo.isRecycled()) {
                RectF to = new RectF(r.left + dp(6), r.top + dp(6), r.left + dp(50), r.bottom - dp(6));
                android.graphics.BitmapShader shader = new android.graphics.BitmapShader(photo, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
                float scale = Math.max(to.width() / photo.getWidth(), to.height() / photo.getHeight());
                android.graphics.Matrix matrix = new android.graphics.Matrix();
                matrix.setScale(scale, scale);
                matrix.postTranslate(to.centerX() - photo.getWidth() * scale / 2, to.centerY() - photo.getHeight() * scale / 2);
                shader.setLocalMatrix(matrix);
                fill.setShader(shader);
                canvas.drawRoundRect(to, dp(11), dp(11), fill);
                fill.setShader(null);
                x = to.right + dp(10);
            }
            paint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider));
            String label = count > 1 ? "Альбом, " + count + " шт." : text;
            canvas.drawText(TextUtils.ellipsize(label, paint, r.right - dp(12) - x, TextUtils.TruncateAt.END).toString(), x, r.centerY() + dp(5), paint);
        }
    }

    /** Невидимый слой поверх чата: ловит перетащенное и подсвечивает, куда оно упадёт. */
    private static void addDrop(ChatActivity chat) {
        if (!(chat.getFragmentView() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) chat.getFragmentView();
        for (int i = 0; i < parent.getChildCount(); i++) if (parent.getChildAt(i) instanceof Drop) return;
        parent.addView(new Drop(chat), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
    }

    private static final class Drop extends View {
        private final ChatActivity chat;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean over;
        private float shown;

        Drop(ChatActivity chat) {
            super(chat.getParentActivity());
            this.chat = chat;
            text.setTextSize(dp(16));
            text.setTypeface(AndroidUtilities.bold());
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private boolean own() {
            return dragged.dialogId == chat.getDialogId() && dragged.account == chat.getCurrentAccount();
        }

        @Override
        public boolean onDragEvent(DragEvent e) {
            if (dragged == null) return false;
            switch (e.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return e.getClipDescription() != null && e.getClipDescription().hasMimeType(TYPE) && (own() || dragged.account == chat.getCurrentAccount());
                case DragEvent.ACTION_DRAG_ENTERED:
                    over = !own();
                    if (over) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                    invalidate();
                    return true;
                case DragEvent.ACTION_DRAG_LOCATION:
                    if (own()) {
                        if (dragged.x < 0) {
                            dragged.x = e.getX();
                            dragged.y = e.getY();
                        } else if (Math.hypot(e.getX() - dragged.x, e.getY() - dragged.y) > dp(24)) dragged.moved = true;
                    }
                    return true;
                case DragEvent.ACTION_DRAG_EXITED:
                    if (own()) dragged.moved = true;
                    over = false;
                    invalidate();
                    return true;
                case DragEvent.ACTION_DROP: {
                    boolean mine = own();
                    over = false;
                    invalidate();
                    if (mine) return false;
                    ArrayList<MessageObject> messages = new ArrayList<>(dragged.messages);
                    AndroidUtilities.runOnUIThread(() -> chat.sgForwardHere(messages));
                    return true;
                }
                case DragEvent.ACTION_DRAG_ENDED: {
                    over = false;
                    invalidate();
                    Dragged d = dragged;
                    if (own()) {
                        AndroidUtilities.runOnUIThread(() -> {
                            if (dragged == d) dragged = null;
                        });
                        if (!e.getResult() && !d.moved && d.select != null) d.select.run();
                    }
                    return true;
                }
            }
            return super.onDragEvent(e);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            shown += ((over ? 1 : 0) - shown) * .25f;
            if (Math.abs((over ? 1 : 0) - shown) < .01f) shown = over ? 1 : 0;
            else postInvalidateOnAnimation();
            if (shown == 0) return;
            int accent = Theme.getColor(Theme.key_featuredStickers_addButton, chat.getResourceProvider());
            float inset = dp(10) + (1 - shown) * dp(10);
            rect.set(inset, chat.chatListViewPaddingTop + dp(4), getWidth() - inset, getHeight() - inset);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(Theme.multAlpha(accent, .18f * shown));
            canvas.drawRoundRect(rect, dp(22), dp(22), fill);
            fill.setStyle(Paint.Style.STROKE);
            fill.setStrokeWidth(dp(2));
            fill.setColor(Theme.multAlpha(accent, shown));
            canvas.drawRoundRect(rect, dp(22), dp(22), fill);
            String s = "Отпусти, чтобы переслать";
            float w = text.measureText(s), cx = rect.centerX(), cy = rect.centerY();
            fill.setStyle(Paint.Style.FILL);
            rect.set(cx - w / 2 - dp(16), cy - dp(20), cx + w / 2 + dp(16), cy + dp(20));
            canvas.drawRoundRect(rect, dp(20), dp(20), fill);
            text.setColor(Theme.multAlpha(Theme.getColor(Theme.key_featuredStickers_buttonText, chat.getResourceProvider()), shown));
            canvas.drawText(s, cx - w / 2, cy + dp(6), text);
        }
    }
}

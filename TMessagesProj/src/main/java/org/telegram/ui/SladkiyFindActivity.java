package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyFind;
import org.telegram.messenger.SladkiyFindPhotos;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.FlickerLoadingView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** SladkiyGram 7.0: «Найди мне» — поиск по смыслу в том, что загружено на телефон. */
public class SladkiyFindActivity extends UniversalFragment {

    private static final int ID_EXAMPLE = 10, ID_MORE_PHOTOS = 1, ID_MORE = 2, ID_FORGET = 3, ID_ROW = 1000;
    private static final String[] EXAMPLES = {"фото с собакой", "адрес от Саши", "ссылка про ремонт", "голосовые за вчера", "чек за доставку", "видео с моря летом"};

    private final long only;
    private ActionBarMenuItem searchItem;
    private Grid grid;
    private String text = "";
    private SladkiyFind find;
    private SladkiyFindPhotos photos;
    private final ArrayList<SladkiyFind.Row> pictures = new ArrayList<>(), messages = new ArrayList<>(), shown = new ArrayList<>();
    private boolean done;
    private float progress;
    private int limit, picturesLimit, photoState = -1, photoDone, photoTotal, photoReported;
    private final Runnable search = this::search;

    /** only — номер чата, 0 — искать везде. */
    public SladkiyFindActivity(long only) {
        this.only = only;
    }

    @Override
    protected CharSequence getTitle() {
        return only == 0 ? "Найди мне" : "Найди мне в этом чате";
    }

    @Override
    public View createView(Context context) {
        grid = new Grid(context);
        View view = super.createView(context);
        searchItem = actionBar.createMenu().addItem(0, R.drawable.outline_header_search, getResourceProvider())
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchCollapse() {
                        setText("", 0);
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        setText(editText.getText().toString(), 450);
                    }

                    @Override
                    public void onSearchPressed(EditText editText) {
                        setText(editText.getText().toString(), 0);
                        AndroidUtilities.hideKeyboard(editText);
                    }
                });
        searchItem.setSearchFieldHint("Что найти?");
        searchItem.setContentDescription("Поиск");
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (photos == null) {
            photos = SladkiyFindPhotos.start(currentAccount, (state, done, total) -> {
                boolean fresh = done - photoReported >= 40 || state != 0 && done > photoReported;
                photoState = state;
                photoDone = done;
                photoTotal = total;
                // узнали новые фото — может, среди них есть нужное
                if (fresh) {
                    photoReported = done;
                    if (find != null && this.done) search();
                }
                refresh();
            });
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (photos != null) photos.stop();
        photos = null;
        photoReported = 0;
    }

    @Override
    public void onFragmentDestroy() {
        AndroidUtilities.cancelRunOnUIThread(search);
        if (find != null) find.cancel();
        super.onFragmentDestroy();
    }

    private void refresh() {
        if (listView != null) listView.adapter.update(true);
    }

    private void setText(String value, long delay) {
        value = value.trim();
        if (value.equals(text) && delay != 0) return;
        boolean same = value.equals(text) && find != null;
        text = value;
        AndroidUtilities.cancelRunOnUIThread(search);
        if (same) return;
        if (text.isEmpty()) {
            if (find != null) find.cancel();
            find = null;
            pictures.clear();
            messages.clear();
            refresh();
            return;
        }
        AndroidUtilities.runOnUIThread(search, delay);
    }

    private String searched;

    private void search() {
        if (text.isEmpty()) return;
        if (find != null) find.cancel();
        if (!text.equals(searched)) {
            pictures.clear();
            messages.clear();
            limit = 40;
            picturesLimit = 12;
            if (listView != null) listView.scrollToPosition(0);
        }
        searched = text;
        done = false;
        progress = 0;
        find = SladkiyFind.start(currentAccount, only, text, (rows, progress, done) -> {
            // при повторном поиске старое не мигает: меняем, когда есть чем
            if (done || rows.size() >= pictures.size() + messages.size()) {
                pictures.clear();
                messages.clear();
                for (SladkiyFind.Row r : rows) (r.picture() ? pictures : messages).add(r);
            }
            this.progress = progress;
            this.done = done;
            refresh();
        });
        refresh();
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        shown.clear();
        if (find == null) {
            items.add(UItem.asHeader("Например"));
            for (int i = 0; i < EXAMPLES.length; i++) items.add(UItem.asButton(ID_EXAMPLE + i, R.drawable.msg_search, EXAMPLES[i]));
            items.add(UItem.asShadow("Пиши своими словами: что это, про что, от кого и когда. Ищу только в том, что уже загружено на телефон, и ничего никуда не отправляю. "
                    + "В скрытые и секретные чаты и чаты под PIN не смотрю."));
            String eyes = photoStatus();
            if (eyes != null) {
                if (photoDone > 0 || photoState == 1) items.add(UItem.asButton(ID_FORGET, R.drawable.msg_delete, "Забыть, что видел на фото").red());
                items.add(UItem.asShadow(eyes));
            }
            return;
        }
        String understood = find.query().describe();
        items.add(UItem.asShadow("Ищу: " + understood + (done ? "" : "\nПросмотрено " + Math.round(progress * 100) + "%")));
        if (pictures.isEmpty() && messages.isEmpty()) {
            if (!done) {
                for (int i = 0; i < 6; i++) items.add(UItem.asFlicker(-10 - i, FlickerLoadingView.DIALOG_CELL_TYPE));
            } else {
                String eyes = photoStatus();
                items.add(UItem.asShadow("Ничего не нашлось. Может, это ещё не загружено на телефон: открой нужный чат и полистай его, или скажи другими словами."
                        + (eyes == null ? "" : "\n\n" + eyes)));
            }
            return;
        }
        if (!pictures.isEmpty()) {
            items.add(UItem.asHeader("Фото и видео"));
            grid.set(pictures.subList(0, Math.min(picturesLimit, pictures.size())));
            items.add(UItem.asCustom(-1, grid));
            if (pictures.size() > picturesLimit) items.add(UItem.asButton(ID_MORE_PHOTOS, R.drawable.msg_photos, "Показать ещё", String.valueOf(pictures.size() - picturesLimit)));
            String eyes = photoStatus();
            items.add(UItem.asShadow(eyes == null ? "" : eyes));
        }
        if (!messages.isEmpty()) {
            items.add(UItem.asHeader("Сообщения"));
            for (SladkiyFind.Row r : messages) {
                if (shown.size() >= limit) break;
                items.add(UItem.asSearchMessage(ID_ROW + shown.size(), r.object()));
                shown.add(r);
            }
            if (messages.size() > shown.size()) items.add(UItem.asButton(ID_MORE, R.drawable.msg_download, "Показать ещё", String.valueOf(messages.size() - shown.size())));
            items.add(UItem.asShadow("Нажми, чтобы открыть в чате. Удерживай, чтобы скопировать текст."));
        }
    }

    private String photoStatus() {
        switch (photoState) {
            case 0: return photoTotal == 0 ? null : "Рассматриваю скачанные фото, чтобы искать и по ним: " + photoDone + " из " + photoTotal + ". Это происходит на телефоне, пока открыт этот экран.";
            case 1: return "Скачанные фото рассмотрены, ищу и по тому, что на них видно.";
            case 2: return "Загружается распознавание фото из сервисов Google. Пока ищу по словам.";
            case 3: return "Рассмотреть фото не получилось: на телефоне нет распознавания из сервисов Google. Ищу по словам.";
            default: return null;
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_EXAMPLE && item.id < ID_EXAMPLE + EXAMPLES.length) {
            searchItem.openSearch(false);
            searchItem.getSearchField().setText(EXAMPLES[item.id - ID_EXAMPLE]);
            searchItem.getSearchField().setSelection(searchItem.getSearchField().length());
        } else if (item.id == ID_MORE) {
            limit += 40;
            refresh();
        } else if (item.id == ID_MORE_PHOTOS) {
            picturesLimit += 24;
            refresh();
        } else if (item.id == ID_FORGET) {
            showDialog(new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle("Забыть фото?")
                    .setMessage("Сами фото останутся. Сотрутся только пометки, что на них видно. При следующем открытии экрана я рассмотрю их заново.")
                    .setPositiveButton("Забыть", (d, w) -> {
                        if (photos != null) photos.stop();
                        SladkiyFindPhotos.clear();
                        photoState = -1;
                        photoDone = photoReported = 0;
                        refresh();
                    })
                    .setNegativeButton("Отмена", null)
                    .create());
        } else if (item.id >= ID_ROW && item.id - ID_ROW < shown.size()) {
            open(shown.get(item.id - ID_ROW));
        }
    }

    private void open(SladkiyFind.Row row) {
        long did = row.message.dialog_id;
        Bundle args = new Bundle();
        if (did > 0) args.putLong("user_id", did);
        else args.putLong("chat_id", -did);
        args.putInt("message_id", row.message.id);
        if (getMessagesController().checkCanOpenChat(args, this)) presentFragment(new ChatActivity(args));
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        int i = item.id - ID_ROW;
        if (i < 0 || i >= shown.size() || shown.get(i).message.message == null || shown.get(i).message.message.isEmpty()) return false;
        AndroidUtilities.addToClipboard(shown.get(i).message.message);
        BulletinFactory.of(this).createCopyBulletin("Текст скопирован").show();
        return true;
    }

    /** Найденные фото и видео плиткой по три в ряд. */
    private class Grid extends View {
        private final ArrayList<SladkiyFind.Row> rows = new ArrayList<>();
        private final ArrayList<ImageReceiver> images = new ArrayList<>();
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private int pressed = -1;

        Grid(Context context) {
            super(context);
            label.setTextSize(dp(11));
            label.setColor(0xffffffff);
            setPadding(dp(16), dp(4), dp(16), dp(12));
        }

        void set(java.util.List<SladkiyFind.Row> list) {
            if (rows.equals(list)) return;
            for (int i = 0; i < list.size(); i++) {
                if (images.size() <= i) {
                    ImageReceiver r = new ImageReceiver(this);
                    r.setRoundRadius(dp(12));
                    if (isAttachedToWindow()) r.onAttachedToWindow();
                    images.add(r);
                }
                if (i < rows.size() && rows.get(i).message.id == list.get(i).message.id && rows.get(i).message.dialog_id == list.get(i).message.dialog_id) continue;
                MessageObject o = list.get(i).object();
                TLRPC.PhotoSize size = o.photoThumbs == null ? null : FileLoader.getClosestPhotoSizeWithSize(o.photoThumbs, 320);
                if (size == null) images.get(i).setImageBitmap((android.graphics.drawable.Drawable) null);
                else images.get(i).setImage(ImageLocation.getForObject(size, o.photoThumbsObject), "120_120",
                        ImageLocation.getForObject(FileLoader.getClosestPhotoSizeWithSize(o.photoThumbs, 40), o.photoThumbsObject), "120_120_b", 0, null, o, 0);
            }
            rows.clear();
            rows.addAll(list);
            requestLayout();
            invalidate();
        }

        private float cell(int width) {
            return (width - getPaddingLeft() - getPaddingRight() - dp(6) * 2) / 3f;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec), lines = (rows.size() + 2) / 3;
            setMeasuredDimension(width, (int) (getPaddingTop() + getPaddingBottom() + lines * cell(width) + Math.max(0, lines - 1) * dp(6)));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            for (ImageReceiver r : images) r.onAttachedToWindow();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            for (ImageReceiver r : images) r.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cell = cell(getWidth());
            for (int i = 0; i < rows.size(); i++) {
                float x = getPaddingLeft() + i % 3 * (cell + dp(6)), y = getPaddingTop() + i / 3 * (cell + dp(6));
                rect.set(x, y, x + cell, y + cell);
                fill.setColor(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, getResourceProvider()), .15f));
                canvas.drawRoundRect(rect, dp(12), dp(12), fill);
                images.get(i).setImageCoords(x, y, cell, cell);
                images.get(i).setAlpha(pressed == i ? .7f : 1f);
                images.get(i).draw(canvas);
                String date = LocaleController.formatDateChat(rows.get(i).message.date);
                float w = label.measureText(date);
                if (w + dp(20) < cell) {
                    fill.setColor(0x73000000);
                    rect.set(x + dp(6), y + cell - dp(24), x + dp(18) + w, y + cell - dp(6));
                    canvas.drawRoundRect(rect, dp(9), dp(9), fill);
                    canvas.drawText(date, x + dp(12), y + cell - dp(11), label);
                }
            }
        }

        private int at(float x, float y) {
            float cell = cell(getWidth()) + dp(6);
            int column = (int) ((x - getPaddingLeft()) / cell), line = (int) ((y - getPaddingTop()) / cell), i = line * 3 + column;
            return x < getPaddingLeft() || y < getPaddingTop() || column > 2 || i >= rows.size() ? -1 : i;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = at(e.getX(), e.getY());
                    break;
                case MotionEvent.ACTION_UP:
                    int i = pressed;
                    pressed = -1;
                    invalidate();
                    if (i >= 0 && i == at(e.getX(), e.getY())) {
                        playSoundEffect(android.view.SoundEffectConstants.CLICK);
                        open(rows.get(i));
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    pressed = -1;
                    break;
            }
            invalidate();
            return pressed >= 0;
        }

        @Override
        public CharSequence getContentDescription() {
            return "Найденные фото и видео: " + rows.size();
        }
    }
}

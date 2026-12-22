package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyYear;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RadialProgressView;
import org.telegram.ui.Components.SladkiyYearCard;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import java.io.File;
import java.io.FileOutputStream;

/** SladkiyGram: итоги года — открытка с цифрами, которой можно поделиться. */
public class SladkiyYearActivity extends BaseFragment {

    private static final String NOTE = "Посчитано на этом телефоне и только по сообщениям, которые на нём загружены. "
            + "Скрытые чаты, чаты под PIN, секретные чаты и «Избранное» не входят.";

    private SladkiyYear task;
    private SladkiyYear.Result result;
    private FrameLayout root;
    private TextView status;
    private SladkiyYearCard card;
    private boolean sharing;

    @Override
    public boolean onFragmentCreate() {
        task = SladkiyYear.count(currentAccount, new SladkiyYear.Callback() {
            @Override
            public void onProgress(float done) {
                if (status != null) status.setText("Листаю год… " + Math.round(done * 100) + "%");
            }

            @Override
            public void onDone(SladkiyYear.Result r) {
                result = r;
                if (root != null) show();
            }
        });
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        task.cancel();
        super.onFragmentDestroy();
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle("Итоги года");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });
        root = new FrameLayout(context);
        root.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray));
        fragmentView = root;
        if (result != null) {
            show();
            return fragmentView;
        }
        LinearLayout waiting = new LinearLayout(context);
        waiting.setOrientation(LinearLayout.VERTICAL);
        waiting.setGravity(Gravity.CENTER_HORIZONTAL);
        RadialProgressView progress = new RadialProgressView(context);
        progress.setProgressColor(getThemedColor(Theme.key_progressCircle));
        waiting.addView(progress, LayoutHelper.createLinear(48, 48));
        status = label(context, "Листаю год…", 15);
        waiting.addView(status, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 16, 0, 0));
        root.addView(waiting, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));
        return fragmentView;
    }

    private TextView label(Context context, String text, int size) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        view.setGravity(Gravity.CENTER_HORIZONTAL);
        return view;
    }

    private void show() {
        Context context = root.getContext();
        root.removeAllViews();
        status = null;
        if (result.total == 0) {
            root.addView(label(context, "За " + result.year + " год на телефоне нет твоих сообщений.\nОткрой свои чаты, пролистай их и загляни сюда снова.", 15),
                    LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 32, 0, 32, 0));
            return;
        }
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        FrameLayout place = new FrameLayout(context);
        card = new SladkiyYearCard(context, result);
        place.addView(card, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.CENTER));
        column.addView(place, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f, 0, 24, 16, 24, 12));

        if (result.person != null) {
            TextCheckCell names = new TextCheckCell(context);
            names.setBackground(Theme.createRoundRectDrawable(dp(16), getThemedColor(Theme.key_windowBackgroundWhite)));
            names.setTextAndCheck("Показать имя на открытке", true, false);
            names.setOnClickListener(v -> {
                names.setChecked(!names.isChecked());
                card.setNames(names.isChecked());
            });
            column.addView(names, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50, 0f, 0, 16, 0, 16, 8));
        }

        ButtonWithCounterView share = new ButtonWithCounterView(context, getResourceProvider()).setRound();
        share.setText("Поделиться", false);
        share.setOnClickListener(v -> share());
        column.addView(share, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0f, 0, 16, 0, 16, 8));

        column.addView(label(context, NOTE, 12), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0, 24, 0, 24, 12));
    }

    private void share() {
        if (sharing || getParentActivity() == null) return;
        sharing = true;
        Bitmap picture = card.render();
        Utilities.globalQueue.postRunnable(() -> {
            File file = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), "SladkiyGram-" + result.year + ".jpg");
            boolean saved = false;
            try (FileOutputStream out = new FileOutputStream(file)) {
                saved = picture.compress(Bitmap.CompressFormat.JPEG, 92, out);
            } catch (Exception e) {
                FileLog.e(e);
            }
            picture.recycle();
            boolean ok = saved;
            AndroidUtilities.runOnUIThread(() -> {
                sharing = false;
                if (getParentActivity() == null) return;
                try {
                    if (!ok) throw new IllegalStateException("картинка не сохранилась");
                    Intent intent = new Intent(Intent.ACTION_SEND);
                    intent.setType("image/jpeg");
                    intent.putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(getParentActivity(), ApplicationLoader.getApplicationId() + ".provider", file));
                    intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivityForResult(Intent.createChooser(intent, "Итоги " + result.year), 500);
                } catch (Exception e) {
                    FileLog.e(e);
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error, "Не удалось поделиться картинкой").show();
                }
            });
        });
    }
}

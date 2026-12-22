package org.telegram.ui;

import android.view.View;

import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiyVibration;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.SladkiyInput;
import org.telegram.ui.Components.SladkiyVibrationSheet;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** SladkiyGram 7.0: вибрация на каждое событие. */
public class SladkiyVibrationActivity extends UniversalFragment {

    private static final int ID_EVENT = 100, ID_ADD = 1, ID_OWN = 1000;

    @Override
    protected CharSequence getTitle() {
        return "Вибрация";
    }

    private UItem row(int id, int pattern, String name, String value) {
        int color = Theme.getColor(pattern == SladkiyVibration.DEFAULT || pattern == SladkiyVibration.NONE
                ? Theme.key_windowBackgroundWhiteGrayIcon : Theme.key_windowBackgroundWhiteBlueIcon, getResourceProvider());
        UItem item = UItem.asButton(id, new SladkiyVibrationSheet.Wave(SladkiyVibration.timings(pattern), color, 24, 24, 0), name);
        item.textValue = value;
        return item;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader("Уведомления и звонки"));
        for (int i = 0; i < SladkiyVibration.EVENT_NAMES.length; i++) {
            if (i == SladkiyVibration.FIRST_INSIDE) {
                items.add(UItem.asShadow("Для одного чата: открой его, нажми ⋮ → SladkiyGram → «Вибрация чата». Если вибрация выключена в настройках Telegram, она останется выключенной."));
                items.add(UItem.asHeader("Внутри приложения"));
            }
            int pattern = SladkiyVibration.forEvent(i);
            String value = i >= SladkiyVibration.FIRST_INSIDE && pattern < SladkiyVibration.FIRST_READY ? "Нет" : SladkiyVibration.name(pattern);
            items.add(row(ID_EVENT + i, pattern, SladkiyVibration.EVENT_NAMES[i], value));
        }
        items.add(UItem.asShadow(null));
        items.add(UItem.asHeader("Сила"));
        items.add(UItem.asSlideView(SladkiyVibration.POWER_NAMES, SladkiyFeatures.vibroPower(), power -> {
            SladkiyFeatures.put(SladkiyFeatures.VIBRO_POWER, power);
            SladkiyVibration.play(SladkiyVibration.FIRST_READY + 1);
        }));
        items.add(UItem.asShadow("Действует внутри приложения. Силу вибрации уведомлений и звонков задаёт сам Android."));
        items.add(UItem.asHeader("Свои ритмы"));
        for (SladkiyVibration.Own own : SladkiyVibration.own()) {
            items.add(row(ID_OWN + own.id, own.id, own.name, null));
        }
        if (!SladkiyVibration.ownFull()) items.add(UItem.asButton(ID_ADD, R.drawable.msg_add, "Настучать ритм").accent());
        items.add(UItem.asShadow("Нажми на ритм, чтобы проверить его, переименовать или удалить."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (getParentActivity() == null) return;
        if (item.id == ID_ADD) {
            showDialog(SladkiyVibrationSheet.record(getParentActivity(), getResourceProvider(), id -> refresh()));
        } else if (item.id >= ID_OWN) {
            ownMenu(item.id - ID_OWN);
        } else if (item.id >= ID_EVENT) {
            int event = item.id - ID_EVENT;
            showDialog(SladkiyVibrationSheet.choose(getParentActivity(), SladkiyVibration.EVENT_NAMES[event], SladkiyVibration.forEvent(event), getResourceProvider(), id -> {
                SladkiyVibration.setEvent(event, id);
                refresh();
            }));
        }
    }

    private void ownMenu(int id) {
        SladkiyVibration.play(id);
        showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(SladkiyVibration.name(id))
                .setItems(new CharSequence[]{"Проверить", "Переименовать", "Удалить"}, (d, which) -> {
                    if (which == 0) {
                        SladkiyVibration.play(id);
                    } else if (which == 1) {
                        SladkiyInput.ask(this, "Название ритма", SladkiyVibration.name(id), "Мой ритм", 40, false, name -> {
                            if (!name.isEmpty()) SladkiyVibration.renameOwn(id, name);
                            refresh();
                        });
                    } else {
                        SladkiyVibration.removeOwn(id);
                        refresh();
                    }
                })
                .create());
    }

    private void refresh() {
        if (listView != null) listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

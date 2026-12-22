package org.telegram.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyFeatures;
import org.telegram.messenger.SladkiyRules;
import org.telegram.messenger.SladkiyRules.Rule;
import org.telegram.messenger.SladkiyVibration;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.SladkiyInput;
import org.telegram.ui.Components.SladkiyRuleCard;
import org.telegram.ui.Components.SladkiyVibrationSheet;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.HashMap;

/** SladkiyGram 7.0: «Правила». Без аргументов — список, с правилом — его настройка. */
public class SladkiyRulesActivity extends UniversalFragment {

    private static final int ID_NEW = 1, ID_WHO = 2, ID_TYPE = 3, ID_WORDS = 4, ID_TIME = 5, ID_MODE = 6, ID_LOUD = 7, ID_SHOW = 8, ID_QUIET = 9,
            ID_VIBRATION = 10, ID_COPY = 11, ID_REPLY = 12, ID_FORWARD = 13, ID_FOLDER = 14, ID_READ = 15, ID_DELETE = 16, ID_SAVE = 17, ID_MODE_NOW = 100;

    private final Rule rule;
    private boolean isNew;
    private final HashMap<Long, SladkiyRuleCard> cards = new HashMap<>();
    private ArrayList<Rule> examples;

    public SladkiyRulesActivity() {
        this(null, false);
    }

    private SladkiyRulesActivity(Rule rule, boolean isNew) {
        this.rule = rule;
        this.isNew = isNew;
    }

    @Override
    protected CharSequence getTitle() {
        return rule == null ? "Правила" : isNew ? "Новое правило" : "Правило";
    }

    @Override
    public View createView(Context context) {
        cards.clear();
        return super.createView(context);
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        if (listView != null) listView.adapter.update(true);
    }

    // ===================== список =====================

    /** Готовые примеры: нажал, выбрал своих людей — и готово. */
    private ArrayList<Rule> examples() {
        if (examples != null) return examples;
        examples = new ArrayList<>();
        Rule urgent = new Rule();
        urgent.who = MessagesController.DIALOG_FILTER_FLAG_CONTACTS;
        urgent.words = "срочно, перезвони, sos";
        urgent.loud = true;
        examples.add(urgent);
        Rule code = new Rule();
        code.type = SladkiyRules.CODE;
        code.copy = true;
        examples.add(code);
        Rule drive = new Rule();
        drive.who = MessagesController.DIALOG_FILTER_FLAG_CONTACTS;
        drive.mode = 1;
        drive.reply = SladkiyRules.modeReply(1);
        examples.add(drive);
        Rule files = new Rule();
        files.type = SladkiyRules.FILE;
        files.folder = "Работа";
        examples.add(files);
        Rule night = new Rule();
        night.who = MessagesController.DIALOG_FILTER_FLAG_GROUPS | MessagesController.DIALOG_FILTER_FLAG_CHANNELS;
        night.from = 23 * 60;
        night.to = 8 * 60;
        night.quiet = true;
        examples.add(night);
        for (int i = 0; i < examples.size(); i++) examples.get(i).id = -1 - i;
        return examples;
    }

    private SladkiyRuleCard card(Rule r, String note, Runnable open, Runnable toggled) {
        SladkiyRuleCard card = cards.get(r.id);
        if (card == null) cards.put(r.id, card = new SladkiyRuleCard(getContext(), getResourceProvider()));
        card.set(currentAccount, r, note, open, toggled);
        return card;
    }

    private void fillList(ArrayList<UItem> items) {
        ArrayList<Rule> mine = SladkiyRules.of(currentAccount);
        if (!mine.isEmpty()) items.add(UItem.asHeader("Мои правила"));
        for (Rule r : mine) {
            items.add(UItem.asCustom((int) (r.id ^ (r.id >>> 32)), card(r, SladkiyRules.history(r), () -> presentFragment(new SladkiyRulesActivity(r.copy(), false)), () -> {
                r.on = !r.on;
                SladkiyRules.save(currentAccount, r);
            })));
        }
        items.add(UItem.asButton(ID_NEW, R.drawable.msg_add, "Новое правило").accent());
        items.add(UItem.asShadow("Правило само следит за новыми сообщениями: если пришло то, что ты ждёшь, оно сделает то, что ты выбрал."));
        items.add(UItem.asHeader("Режим сейчас"));
        for (int i = 0; i < SladkiyRules.MODES.length; i++) {
            items.add(UItem.asRadio(ID_MODE_NOW + i, SladkiyRules.MODES[i]).setChecked(SladkiyRules.mode() == i));
        }
        items.add(UItem.asShadow("Правило может работать только в одном режиме, например отвечать за тебя, пока ты за рулём. Быстро включить режим можно плиткой «Режим SladkiyGram» в шторке."));
        items.add(UItem.asHeader("Примеры"));
        for (Rule r : examples()) {
            items.add(UItem.asCustom((int) r.id, card(r, null, () -> {
                Rule copy = r.copy();
                copy.id = System.currentTimeMillis();
                presentFragment(new SladkiyRulesActivity(copy, true));
            }, null)));
        }
        items.add(UItem.asShadow("Правила работают на этом телефоне, пока Telegram получает сообщения. Скрытые чаты, чаты под PIN, секретные чаты и коды входа от самого Telegram они не трогают."));
    }

    // ===================== одно правило =====================

    private static String or(String value, String empty) {
        return value == null || value.isEmpty() ? empty : value;
    }

    private String who() {
        String first = SladkiyRules.describeIf(currentAccount, rule).split("\n")[0];
        return first.startsWith("Пишет: ") ? first.substring(7) : "Кто угодно";
    }

    private void fillRule(ArrayList<UItem> items) {
        items.add(UItem.asHeader("Если"));
        items.add(UItem.asButton(ID_WHO, R.drawable.msg_contacts, "Пишет", who()));
        items.add(UItem.asButton(ID_TYPE, R.drawable.msg_media, "Пришло", SladkiyRules.TYPE_NAMES[rule.type]));
        items.add(UItem.asButton(ID_WORDS, R.drawable.msg_text_outlined, "В тексте есть", or(rule.words, "Не важно")));
        items.add(UItem.asButton(ID_TIME, R.drawable.msg_recent, "Время", rule.hasTime() ? SladkiyRules.time(rule.from) + "–" + SladkiyRules.time(rule.to) : "Всегда"));
        items.add(UItem.asButton(ID_MODE, R.drawable.msg_work, "Режим", rule.mode == 0 ? "Любой" : SladkiyRules.MODES[rule.mode]));
        items.add(UItem.asShadow("Должно совпасть всё сразу. Слова пиши через запятую: хватит любого из них, а «срочн» найдёт и «срочно», и «срочная»."));
        items.add(UItem.asHeader("То"));
        items.add(UItem.asButtonCheck(ID_LOUD, "Громкий сигнал", "Мелодия звонка, даже если чат или телефон без звука").setChecked(rule.loud));
        items.add(UItem.asButtonCheck(ID_SHOW, "Показать уведомление", "Даже если чат без звука").setChecked(rule.show));
        items.add(UItem.asButtonCheck(ID_QUIET, "Не показывать уведомление", "Сообщение останется в чате непрочитанным").setChecked(rule.quiet));
        items.add(UItem.asButton(ID_VIBRATION, R.drawable.msg_noise_on, "Вибрация", rule.vibration < SladkiyVibration.FIRST_READY ? "Нет" : SladkiyVibration.name(rule.vibration)));
        items.add(UItem.asButton(ID_REPLY, R.drawable.menu_reply, "Ответить", or(rule.reply, "Нет")));
        items.add(UItem.asButton(ID_FORWARD, R.drawable.msg_forward, "Переслать", rule.forward == 0 ? "Нет" : SladkiyRules.chatName(currentAccount, rule.forward)));
        items.add(UItem.asButton(ID_FOLDER, R.drawable.msg_download, "Сохранить файл в папку", or(rule.folder, "Нет")));
        items.add(UItem.asButtonCheck(ID_COPY, "Скопировать код", "Из сообщений вида «Ваш код 1234»").setChecked(rule.copy));
        items.add(UItem.asCheck(ID_READ, "Отметить прочитанным").setChecked(rule.read));
        items.add(UItem.asShadow("Громкий сигнал звучит на громкости будильника. Отвечает правило не чаще раза в 30 минут на чат, а в группе — только если выбрать её саму. "
                + "Файлы лежат в «Загрузки/SladkiyGram». Одноразовое и защищённое от копирования не пересылается и не сохраняется."));
        if (isNew) items.add(UItem.asButton(ID_SAVE, R.drawable.msg_select, "Добавить правило").accent());
        else items.add(UItem.asButton(ID_DELETE, R.drawable.msg_delete, "Удалить правило").red());
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (rule == null) fillList(items);
        else fillRule(items);
    }

    /** Готовое правило меняется сразу, новое — после «Добавить». */
    private void changed() {
        if (!isNew) SladkiyRules.save(currentAccount, rule);
        refresh();
    }

    private void choose(String title, String[] names, org.telegram.messenger.Utilities.Callback<Integer> done) {
        showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider()).setTitle(title).setItems(names, (d, w) -> {
            done.run(w);
            changed();
        }).create());
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (getParentActivity() == null) return;
        if (rule == null) {
            if (item.id == ID_NEW) {
                presentFragment(new SladkiyRulesActivity(new Rule(), true));
            } else if (item.id >= ID_MODE_NOW && item.id < ID_MODE_NOW + SladkiyRules.MODES.length) {
                SladkiyRules.setMode(item.id - ID_MODE_NOW);
                refresh();
            }
            return;
        }
        switch (item.id) {
            case ID_WHO: pickWho(); break;
            case ID_TYPE: choose("Что пришло", SladkiyRules.TYPE_NAMES, w -> rule.type = w); break;
            case ID_WORDS: SladkiyInput.ask(this, "Слова через запятую", rule.words, "срочно, перезвони", 300, true, s -> { rule.words = s; changed(); }); break;
            case ID_TIME: pickTime(); break;
            case ID_MODE: {
                String[] names = SladkiyRules.MODES.clone();
                names[0] = "Любой";
                choose("В каком режиме работает", names, w -> {
                    rule.mode = w;
                    if (w != 0 && rule.reply.isEmpty() && !rule.hasAction()) rule.reply = SladkiyRules.modeReply(w);
                });
                break;
            }
            case ID_LOUD:
                rule.loud = !rule.loud;
                if (rule.loud) rule.quiet = false;
                changed();
                break;
            case ID_SHOW:
                rule.show = !rule.show;
                if (rule.show) rule.quiet = false;
                changed();
                break;
            case ID_QUIET:
                rule.quiet = !rule.quiet;
                if (rule.quiet) rule.loud = rule.show = false;
                changed();
                break;
            case ID_VIBRATION:
                showDialog(SladkiyVibrationSheet.choose(getParentActivity(), "Вибрация", rule.vibration, getResourceProvider(), id -> { rule.vibration = id; changed(); }));
                break;
            case ID_COPY: rule.copy = !rule.copy; changed(); break;
            case ID_READ: rule.read = !rule.read; changed(); break;
            case ID_REPLY:
                SladkiyInput.ask(this, "Что ответить", rule.reply, SladkiyRules.modeReply(rule.mode), 1000, true, s -> { rule.reply = s; changed(); });
                break;
            case ID_FORWARD: pickForward(); break;
            case ID_FOLDER:
                SladkiyInput.ask(this, "Папка в «Загрузках»", rule.folder, "Работа", 40, false, s -> { rule.folder = s; changed(); });
                break;
            case ID_SAVE:
                if (!rule.hasAction()) {
                    SladkiyFeatures.toast("Выбери, что сделать");
                    break;
                }
                isNew = false;
                SladkiyRules.save(currentAccount, rule);
                finishFragment();
                break;
            case ID_DELETE:
                SladkiyRules.remove(rule.id);
                finishFragment();
                break;
        }
    }

    private void pickWho() {
        UsersSelectActivity picker = new UsersSelectActivity(true, new ArrayList<>(rule.chats), rule.who) {
            @Override
            public View createView(Context context) {
                View v = super.createView(context);
                actionBar.setTitle("Кто пишет");
                return v;
            }
        };
        picker.setDelegate((ids, flags) -> {
            rule.chats = new ArrayList<>(ids);
            rule.who = flags & MessagesController.DIALOG_FILTER_FLAG_ALL_CHATS;
            changed();
        });
        presentFragment(picker);
    }

    private void pickTime() {
        if (rule.hasTime()) {
            choose("Время", new String[]{"Изменить", "Всегда"}, w -> {
                if (w == 0) pickHours();
                else rule.from = rule.to = -1;
            });
        } else {
            pickHours();
        }
    }

    private void pickHours() {
        BottomSheet from = AlertsCreator.createTimePickerDialog(getParentActivity(), "С какого часа", rule.hasTime() ? rule.from : 22 * 60, 0, 24 * 60 - 1, start ->
                org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> {
                    if (getParentActivity() == null) return;
                    showDialog(AlertsCreator.createTimePickerDialog(getParentActivity(), "До какого часа", rule.hasTime() ? rule.to : 8 * 60, 0, 24 * 60 - 1, end -> {
                        rule.from = start;
                        rule.to = end;
                        changed();
                    }));
                }, 250));
        showDialog(from);
    }

    private void pickForward() {
        if (rule.forward != 0) {
            choose("Переслать", new String[]{"Выбрать другой чат", "Не пересылать"}, w -> {
                if (w == 0) openForward();
                else rule.forward = 0;
            });
        } else {
            openForward();
        }
    }

    private void openForward() {
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_FORWARD);
        args.putBoolean("resetDelegate", false);
        DialogsActivity picker = new DialogsActivity(args);
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topics) -> {
            if (!dids.isEmpty()) rule.forward = dids.get(0).dialogId;
            changed();
            fragment.finishFragment();
            return true;
        });
        presentFragment(picker);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

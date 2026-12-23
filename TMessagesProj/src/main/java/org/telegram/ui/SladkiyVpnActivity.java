package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyVpn;
import org.telegram.messenger.SladkiyVpnRoad;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.SladkiyInput;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;

/** SladkiyGram 12.0: экран VPN. */
public class SladkiyVpnActivity extends UniversalFragment implements NotificationCenter.NotificationCenterDelegate {

    private static final int ID_PASTE = 1, ID_QR = 2, ID_FILE = 3, ID_TYPE = 4, ID_ADD = 5, ID_PROBE = 6, ID_AUTO = 7, ID_LEAVE = 8, ID_STRICT = 9,
            ID_SPARE = 10, ID_WHOLE = 11, ID_ICON = 12, ID_SUB = 100, ID_SERVER = 1000;
    private static final int RC_PERMISSION = 0x5b10, RC_FILE = 0x5b11;

    /** Ключ, с которым открыли экран: из сообщения или файла. */
    private String incoming;

    private LinearLayout card;
    private SladkiyVpnRoad road;
    private TextView title, server, details;
    private ButtonWithCounterView button;
    private ArrayList<SladkiyVpn.Server> servers = new ArrayList<>();
    private ArrayList<SladkiyVpn.Sub> subs = new ArrayList<>();
    private long lastBytes, speed;
    private int shownState = -1;
    private String shownList = "";
    private boolean loading;

    public SladkiyVpnActivity() {
        this(null);
    }

    public SladkiyVpnActivity(String key) {
        incoming = key;
    }

    @Override
    protected CharSequence getTitle() {
        return "VPN";
    }

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.sladkiyVpnChanged);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.sladkiyVpnChanged);
        AndroidUtilities.cancelRunOnUIThread(tick);
        super.onFragmentDestroy();
    }

    @Override
    public View createView(Context context) {
        servers = SladkiyVpn.servers();
        subs = SladkiyVpn.subs();
        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.addView(road = new SladkiyVpnRoad(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 132, 12, 12, 12, 0));
        card.addView(title = line(context, 20, Theme.key_windowBackgroundWhiteBlackText, true), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 20, 16, 20, 0));
        card.addView(server = line(context, 15, Theme.key_windowBackgroundWhiteGrayText, false), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 20, 4, 20, 0));
        card.addView(details = line(context, 15, Theme.key_windowBackgroundWhiteGrayText, false), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 20, 2, 20, 0));
        server.setMaxLines(3);
        details.setFontFeatureSettings("tnum");
        button = new ButtonWithCounterView(context, true, getResourceProvider());
        button.setRoundRadius(12);
        button.setOnClickListener(v -> toggle());
        card.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 16, 16, 16, 16));
        View view = super.createView(context);
        show(false);
        return view;
    }

    private TextView line(Context context, int size, int color, boolean bold) {
        TextView v = new TextView(context);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        v.setTextColor(getThemedColor(color));
        if (bold) v.setTypeface(AndroidUtilities.bold());
        v.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        v.setMaxLines(1);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        tick.run();
        if (incoming != null) {
            String key = incoming;
            incoming = null;
            add(key);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        AndroidUtilities.cancelRunOnUIThread(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            AndroidUtilities.cancelRunOnUIThread(this);
            SladkiyVpn.askTraffic();
            show(true);
            AndroidUtilities.runOnUIThread(this, 1000);
        }
    };

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id != NotificationCenter.sladkiyVpnChanged || listView == null) return;
        long bytes = SladkiyVpn.received() + SladkiyVpn.sent();
        if (bytes != lastBytes) {
            speed = Math.max(0, bytes - lastBytes);
            lastBytes = bytes;
        }
        servers = SladkiyVpn.servers();
        subs = SladkiyVpn.subs();
        StringBuilder sb = new StringBuilder();
        for (SladkiyVpn.Server s : servers) sb.append(s.id).append(s.name).append(s.delay).append(s.chosen).append(SladkiyVpn.isProbing(s.id)).append(';');
        for (SladkiyVpn.Sub s : subs) sb.append(s.id).append(s.name).append(s.info).append(';');
        sb.append(SladkiyVpn.leaveIndex()).append(SladkiyVpn.strict());
        if (!sb.toString().equals(shownList)) {
            shownList = sb.toString();
            listView.adapter.update(true);
        }
        show(true);
    }

    // ---------- карточка ----------

    private void show(boolean animated) {
        if (card == null) return;
        int state = SladkiyVpn.state();
        road.set(state, speed, animated);
        speed = speed / 2;
        title.setText(SladkiyVpn.title());
        String line = SladkiyVpn.serverName(), more = "";
        if (!SladkiyVpn.has()) {
            line = "Ключ даёт сервис, где у тебя куплен VPN, или знакомый со своим сервером. Скопируй его и вставь сюда";
        } else if (state == SladkiyVpn.ON) {
            if (SladkiyVpn.delay() > 0) line += ", " + SladkiyVpn.delay() + " мс";
            more = AndroidUtilities.formatLongDuration((int) SladkiyVpn.seconds()) + "  ·  получено " + size(SladkiyVpn.received()) + ", отправлено " + size(SladkiyVpn.sent());
        } else if (!SladkiyVpn.note().isEmpty()) {
            more = SladkiyVpn.note();
        }
        server.setText(line);
        details.setText(more);
        details.setMaxLines(state == SladkiyVpn.ON ? 1 : 4);
        details.setVisibility(more.isEmpty() ? View.GONE : View.VISIBLE);
        if (shownState != state || !animated || !SladkiyVpn.has()) {
            boolean active = SladkiyVpn.active();
            button.setText(!SladkiyVpn.has() ? "Вставить ключ" : active ? "Выключить" : "Включить", animated && shownState >= 0);
            int ink = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
            button.setTextColor(active ? ink : Theme.getColor(Theme.key_featuredStickers_buttonText, getResourceProvider()));
            button.setColor(active ? androidx.core.graphics.ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider()), ink, 0.12f)
                    : Theme.getColor(Theme.key_featuredStickers_addButton, getResourceProvider()));
            shownState = state;
        }
    }

    private static String size(long bytes) {
        return AndroidUtilities.formatFileSize(bytes);
    }

    // ---------- список ----------

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asCustom(card));
        if (servers.isEmpty()) {
            items.add(UItem.asShadow("Через VPN пойдёт только SladkiyGram, остальной телефон останется как был. Это можно поменять."));
            items.add(UItem.asHeader("Другие способы"));
            items.add(UItem.asButton(ID_QR, R.drawable.msg_qrcode, "Сканировать QR-код"));
            items.add(UItem.asButton(ID_FILE, R.drawable.msg_sendfile, "Выбрать файл"));
            items.add(UItem.asButton(ID_TYPE, R.drawable.msg_edit, "Ввести ключ или ссылку"));
            items.add(UItem.asShadow("Подходят ключи VLESS, VMess, Trojan, Shadowsocks, Hysteria 2, WireGuard и AmneziaWG, ключи AmneziaVPN и ссылки-подписки.\n\n"
                    + "Своих серверов у SladkiyGram нет. Ключ хранится только на этом телефоне и не попадает ни в резервную копию, ни в отчёты об ошибках."));
            return;
        }
        items.add(UItem.asShadow(null));
        boolean mixed = !subs.isEmpty();
        boolean own = false;
        for (int i = 0; i < servers.size(); i++) {
            if (!servers.get(i).sub.isEmpty()) continue;
            if (!own) items.add(UItem.asHeader(mixed ? "Мои ключи" : "Серверы"));
            own = true;
            items.add(row(i));
        }
        if (own && mixed) items.add(UItem.asShadow(null));
        for (int k = 0; k < subs.size(); k++) {
            SladkiyVpn.Sub sub = subs.get(k);
            items.add(UItem.asHeader(sub.name));
            for (int i = 0; i < servers.size(); i++) if (servers.get(i).sub.equals(sub.id)) items.add(row(i));
            items.add(UItem.asButton(ID_SUB + k, R.drawable.msg_link, "Подписка", sub.info));
            items.add(UItem.asShadow(null));
        }
        if (mixed) items.add(UItem.asHeader("Ещё серверы"));
        items.add(UItem.asButton(ID_ADD, R.drawable.msg_add, "Добавить").accent());
        items.add(UItem.asButton(ID_PROBE, R.drawable.msg_speed, "Проверить задержку"));
        items.add(UItem.asShadow("Долгое нажатие на сервер: переименовать, скопировать ключ, удалить."));

        items.add(UItem.asHeader("Когда работает"));
        items.add(UItem.asCheck(ID_AUTO, "Включать при входе").setChecked(SladkiyVpn.auto()));
        items.add(UItem.asButton(ID_LEAVE, R.drawable.msg_autodelete, "Выключать после выхода", SladkiyVpn.LEAVE_NAMES[SladkiyVpn.leaveIndex()].toLowerCase()));
        items.add(UItem.asCheck(ID_STRICT, "Без VPN не подключаться").setChecked(SladkiyVpn.strict()));
        items.add(UItem.asShadow(SladkiyVpn.strict() ? "Чаты ждут, пока VPN включится. Если он выключен, сообщения не приходят даже в фоне, поэтому после выхода он продолжает работать."
                : "Если без VPN Telegram не открывается, выбери «Не выключать»: иначе после выхода не придут уведомления. Звонок и музыка не прервутся. Если выключить VPN самому, до следующего входа он не включится."));

        items.add(UItem.asHeader("Как работает"));
        items.add(UItem.asCheck(ID_SPARE, "Запасной сервер").setChecked(SladkiyVpn.spare()));
        items.add(UItem.asCheck(ID_WHOLE, "На весь телефон").setChecked(SladkiyVpn.whole()));
        items.add(UItem.asCheck(ID_ICON, "Щит над списком чатов").setChecked(SladkiyVpn.icon()));
        items.add(UItem.asShadow("Если сервер перестал отвечать, запасным станет самый быстрый из списка. В шторку можно добавить плитку VPN."));
    }

    private UItem row(int i) {
        SladkiyVpn.Server s = servers.get(i);
        String value = SladkiyVpn.isProbing(s.id) ? "проверяю" : s.delay > 0 ? s.delay + " мс" : s.delay < 0 ? "не отвечает" : s.kind;
        return UItem.asRadio(ID_SERVER + i, s.name, value).setChecked(s.chosen);
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= ID_SERVER) {
            int i = item.id - ID_SERVER;
            if (i < servers.size()) SladkiyVpn.choose(servers.get(i).id);
            return;
        }
        if (item.id >= ID_SUB) {
            if (item.id - ID_SUB < subs.size()) sub(subs.get(item.id - ID_SUB), view);
            return;
        }
        switch (item.id) {
            case ID_ADD: choose(); break;
            case ID_PASTE: paste(); break;
            case ID_QR: scan(); break;
            case ID_FILE: file(); break;
            case ID_TYPE: type(); break;
            case ID_PROBE: SladkiyVpn.probe(servers); break;
            case ID_AUTO: SladkiyVpn.setAuto(!SladkiyVpn.auto()); update(); break;
            case ID_SPARE: SladkiyVpn.setSpare(!SladkiyVpn.spare()); update(); break;
            case ID_ICON: SladkiyVpn.setIcon(!SladkiyVpn.icon()); update(); break;
            case ID_WHOLE: SladkiyVpn.setWhole(!SladkiyVpn.whole()); update(); break;
            case ID_STRICT: SladkiyVpn.setStrict(!SladkiyVpn.strict()); update(); break;
            case ID_LEAVE:
                showDialog(new BottomSheet.Builder(getParentActivity(), false, getResourceProvider()).setTitle("Выключать после выхода")
                        .setItems(SladkiyVpn.LEAVE_NAMES, (d, w) -> {
                            SladkiyVpn.setLeaveIndex(w);
                            update();
                        }).create());
                break;
        }
    }

    private void update() {
        if (listView != null) listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        int i = item.id - ID_SERVER;
        if (i < 0 || i >= servers.size()) return false;
        SladkiyVpn.Server s = servers.get(i);
        ArrayList<SladkiyVpn.Server> one = new ArrayList<>();
        one.add(s);
        ItemOptions.makeOptions(this, view)
                .add(R.drawable.msg_speed, "Проверить задержку", () -> SladkiyVpn.probe(one))
                .add(R.drawable.msg_edit, "Переименовать", () -> SladkiyInput.ask(this, "Название сервера", s.name, "Название", 60, false, name -> SladkiyVpn.rename(s.id, name)))
                .add(R.drawable.msg_copy, "Скопировать ключ", () -> {
                    AndroidUtilities.addToClipboard(SladkiyVpn.source(s.id));
                    BulletinFactory.of(this).createCopyBulletin("Ключ скопирован. С ним любой сможет ходить через этот сервер").show();
                })
                .add(R.drawable.msg_delete, "Удалить", true, () -> sure("Удалить сервер?", "«" + s.name + "» пропадёт из списка. Вернуть его можно только ключом.", () -> SladkiyVpn.remove(s.id)))
                .setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT)
                .show();
        return true;
    }

    private void sub(SladkiyVpn.Sub s, View view) {
        ItemOptions.makeOptions(this, view)
                .add(R.drawable.msg_retry, "Обновить список", () -> {
                    loading = true;
                    SladkiyVpn.refresh(s.id, this::added);
                })
                .add(R.drawable.msg_delete, "Удалить подписку", true, () -> sure("Удалить подписку?", "Вместе с ней пропадут все её серверы.", () -> SladkiyVpn.removeSub(s.id)))
                .setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT)
                .show();
    }

    private void sure(String title, String text, Runnable yes) {
        AlertDialog d = new AlertDialog.Builder(getParentActivity(), getResourceProvider()).setTitle(title).setMessage(text)
                .setPositiveButton("Удалить", (dialog, which) -> yes.run()).setNegativeButton("Отмена", null).create();
        showDialog(d);
        View red = d.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        if (red instanceof TextView) ((TextView) red).setTextColor(getThemedColor(Theme.key_text_RedBold));
    }

    // ---------- включение ----------

    private void toggle() {
        if (!SladkiyVpn.has()) {
            paste();
        } else if (SladkiyVpn.active()) {
            SladkiyVpn.disconnect();
        } else if (SladkiyVpn.foreign()) {
            showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider()).setTitle("Уже работает другой VPN")
                    .setMessage("Одновременно может работать только один, поэтому тот выключится.")
                    .setPositiveButton("Включить этот", (d, w) -> ask()).setNegativeButton("Отмена", null).create());
        } else ask();
    }

    private void ask() {
        Intent permission = SladkiyVpn.permission();
        if (permission == null) {
            SladkiyVpn.connect(false);
            return;
        }
        try {
            startActivityForResult(permission, RC_PERMISSION);
        } catch (Exception e) {
            FileLog.e(e);
            BulletinFactory.of(this).createErrorBulletin("На этом телефоне VPN отключён в системе").show();
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode == RC_PERMISSION) {
            if (resultCode == Activity.RESULT_OK) SladkiyVpn.connect(false);
            else BulletinFactory.of(this).createErrorBulletin("Без разрешения Android VPN не включить").show();
        } else if (requestCode == RC_FILE && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            String text = read(getParentActivity(), data.getData());
            if (text == null) BulletinFactory.of(this).createErrorBulletin("Не получилось прочитать файл").show();
            else add(text);
        }
    }

    /** Файл с ключом. Больше четверти мегабайта ключи не бывают. */
    private static String read(Context context, Uri uri) {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int r; (r = in.read(b)) > 0; ) {
                out.write(b, 0, r);
                if (out.size() > 262_144) return null;
            }
            return out.toString("UTF-8");
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    // ---------- добавление ----------

    private void choose() {
        showDialog(new BottomSheet.Builder(getParentActivity(), false, getResourceProvider()).setTitle("Добавить сервер")
                .setItems(new CharSequence[]{"Вставить из буфера", "Сканировать QR-код", "Выбрать файл", "Ввести ключ или ссылку"},
                        new int[]{R.drawable.msg_copy, R.drawable.msg_qrcode, R.drawable.msg_sendfile, R.drawable.msg_edit}, (d, w) -> {
                            if (w == 0) paste();
                            else if (w == 1) scan();
                            else if (w == 2) file();
                            else type();
                        }).create());
    }

    private void paste() {
        CharSequence text = null;
        try {
            android.content.ClipboardManager m = (android.content.ClipboardManager) getParentActivity().getSystemService(Context.CLIPBOARD_SERVICE);
            android.content.ClipData clip = m.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) text = clip.getItemAt(0).coerceToText(getParentActivity());
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (TextUtils.isEmpty(text)) {
            BulletinFactory.of(this).createErrorBulletin("В буфере пусто. Сначала скопируй ключ").show();
            return;
        }
        add(text.toString());
    }

    private void type() {
        SladkiyInput.ask(this, "Ключ или ссылка", "", "vless://, https://", 100_000, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, this::add);
    }

    private void file() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), RC_FILE);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void scan() {
        CameraScanActivity.showAsSheet(this, true, CameraScanActivity.TYPE_QR_WEB_BOT, new CameraScanActivity.CameraScanActivityDelegate() {
            @Override
            public String getSubtitleText() {
                return "Наведи камеру на QR-код с ключом";
            }

            @Override
            public boolean processQr(String text, Runnable onLoadEnd) {
                AndroidUtilities.runOnUIThread(() -> {
                    onLoadEnd.run();
                    add(text);
                });
                return true;
            }
        });
    }

    private void add(String text) {
        if (text == null || text.trim().isEmpty() || loading) return;
        loading = true;
        SladkiyVpn.add(text, this::added);
    }

    private void added(String error, int count) {
        loading = false;
        if (listView == null || getParentActivity() == null) return;
        if (error != null) {
            BulletinFactory.of(this).createErrorBulletin(error).show();
            return;
        }
        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, count == 0 ? "Этот ключ уже есть" : count == 1 ? "Сервер добавлен" : "Добавлено серверов: " + count).show();
        servers = SladkiyVpn.servers();
        if (count > 0 && servers.size() <= 40) SladkiyVpn.probe(servers);
    }
}

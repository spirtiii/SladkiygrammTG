package org.telegram.ui;

import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SladkiyPlugins;
import org.telegram.messenger.Utilities;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** SladkiyGram: магазин плагинов (каталог из GitHub). */
public class SladkiyStoreActivity extends UniversalFragment {

    public static final String CATALOG = "https://raw.githubusercontent.com/spirtiii/SladkiygrammTG/main/plugins/catalog.json";
    private static final int ID_ITEM = 1000;
    private static final int ID_RETRY = 1;

    private static class Entry {
        String file, name, description, author, url;
    }

    private final ArrayList<Entry> entries = new ArrayList<>();
    private boolean loading = true;
    private String error;
    private boolean busy;

    @Override
    public boolean onFragmentCreate() {
        load();
        return super.onFragmentCreate();
    }

    @Override
    protected CharSequence getTitle() {
        return "Магазин плагинов";
    }

    private void load() {
        loading = true;
        error = null;
        Utilities.globalQueue.postRunnable(() -> {
            ArrayList<Entry> list = new ArrayList<>();
            String err = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(CATALOG + "?t=" + System.currentTimeMillis() / 60000).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                InputStream in = c.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                JSONArray arr = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8)).getJSONArray("plugins");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    Entry e = new Entry();
                    e.file = o.getString("file");
                    e.name = o.optString("name", e.file);
                    e.description = o.optString("description", "");
                    e.author = o.optString("author", "");
                    e.url = o.getString("url");
                    list.add(e);
                }
            } catch (Exception e) {
                err = "Не удалось загрузить каталог. Проверь интернет.";
            }
            final String fErr = err;
            AndroidUtilities.runOnUIThread(() -> {
                entries.clear();
                entries.addAll(list);
                loading = false;
                error = fErr;
                if (listView != null) listView.adapter.update(true);
            });
        });
    }

    private boolean installed(Entry e) {
        return new File(SladkiyPlugins.dir(), e.file).exists();
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (loading) {
            items.add(UItem.asShadow("Загружаю каталог…"));
            return;
        }
        if (error != null) {
            items.add(UItem.asShadow(error));
            items.add(UItem.asButton(ID_RETRY, R.drawable.msg_photo_switch2, "Попробовать снова"));
            return;
        }
        items.add(UItem.asHeader("Плагины от сообщества 🍬"));
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            String sub = e.description + (e.author.isEmpty() ? "" : " · " + e.author);
            items.add(UItem.asButtonCheck(ID_ITEM + i, e.name, sub).setChecked(installed(e)));
        }
        items.add(UItem.asShadow("Нажми, чтобы установить или удалить. Хочешь добавить свой плагин в магазин? Положи его в папку plugins репозитория SladkiygrammTG и допиши в catalog.json."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_RETRY) {
            load();
            listView.adapter.update(true);
            return;
        }
        int idx = item.id - ID_ITEM;
        if (idx < 0 || idx >= entries.size() || busy) return;
        Entry e = entries.get(idx);
        if (installed(e)) {
            SladkiyPlugins.delete(e.file);
            listView.adapter.update(true);
            BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "«" + e.name + "» удалён").show();
            return;
        }
        busy = true;
        SladkiyPlugins.install(e.url, err -> {
            busy = false;
            if (listView != null) listView.adapter.update(true);
            if (err == null) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "«" + e.name + "» установлен 🍬").show();
            } else {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.error, err).show();
            }
        });
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}

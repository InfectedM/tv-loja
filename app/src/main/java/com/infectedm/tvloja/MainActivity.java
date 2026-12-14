package com.infectedm.tvloja;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final List<Item> addons = new ArrayList<>(), themes = new ArrayList<>(), apps = new ArrayList<>();
    /** What "Atualizar tudo" still has to install, one confirmation at a time. */
    private static final List<Item> queue = new ArrayList<>();
    private static MainActivity visible;
    private Button updates;
    private final ExecutorService images = Executors.newFixedThreadPool(2);
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) {
            return b.getByteCount();
        }
    };
    private String base = "";
    private List<Item> shown = addons;
    private TextView status;
    private final Adapter adapter = new Adapter();
    private boolean busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0E1014"));
        root.setPadding(dp(32), dp(20), dp(32), 0);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(button("Add-ons", () -> show(addons)));
        bar.addView(button("Temas", () -> show(themes)));
        bar.addView(button("Repor o meu tema", this::confirmReset));
        bar.addView(button("Atualizar lista", this::load));
        updates = button("", this::confirmUpdates);
        updates.setVisibility(View.GONE);
        bar.addView(updates);
        status = text(14, "#9AA0A6");
        status.setPadding(dp(16), 0, 0, 0);
        bar.addView(status);
        root.addView(bar);

        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(16));
        grid.setHorizontalSpacing(dp(16));
        grid.setPadding(0, dp(16), 0, dp(16));
        grid.setClipToPadding(false);
        grid.setSelector(R.drawable.selector);
        grid.setDrawSelectorOnTop(true);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> detail(shown.get(pos)));
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = this;
        markUpdates();
        adapter.notifyDataSetChanged();   // back from the installer: the "installed" marks change
    }

    private void load() {
        status.setText("A carregar…");
        work.execute(() -> {
            try {
                JSONObject c = new JSONObject(new String(
                        Net.bytes(BuildConfig.CATALOG_URL), StandardCharsets.UTF_8));
                List<Item> a = items(c.getJSONArray("addons"), false), t = items(c.getJSONArray("themes"), true);
                JSONArray own = c.optJSONArray("apps");
                List<Item> p = own == null ? new ArrayList<>() : items(own, false);
                String b = c.getString("base");
                ui.post(() -> {
                    base = b;
                    addons.clear();
                    addons.addAll(a);
                    themes.clear();
                    themes.addAll(t);
                    apps.clear();
                    apps.addAll(p);
                    show(shown);
                    markUpdates();
                });
            } catch (Exception e) {
                ui.post(() -> status.setText("Sem lista: " + e.getMessage()));
            }
        });
    }

    private static List<Item> items(JSONArray a, boolean theme) throws org.json.JSONException {
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) out.add(new Item(a.getJSONObject(i), theme));
        return out;
    }

    private void show(List<Item> list) {
        shown = list;
        status.setText(list.size() + (list == addons ? " add-ons" : " temas"));
        adapter.notifyDataSetChanged();
    }

    private List<Item> pending() {
        return Updates.pending(addons, apps, this::installedVersion);
    }

    private void markUpdates() {
        int n = pending().size();
        updates.setText("Atualizar tudo (" + n + ")");
        updates.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
    }

    private void confirmUpdates() {
        List<Item> found = pending();
        StringBuilder names = new StringBuilder();
        for (Item i : found) names.append("\n• ").append(i.name);
        new AlertDialog.Builder(this).setTitle("Há atualizações")
                .setMessage("O Android pede confirmação em cada uma." + names)
                .setNegativeButton("Depois", null)
                .setPositiveButton("Atualizar", (d, w) -> {
                    queue.clear();
                    queue.addAll(found);
                    next();
                }).show();
    }

    private void next() {
        if (!queue.isEmpty()) fetch(queue.remove(0));
    }

    /** Called when the system installer finishes. A refusal or failure stops the queue. */
    static void installed(boolean ok) {
        if (!ok) queue.clear();
        else if (visible != null) visible.ui.postDelayed(() -> {
            visible.markUpdates();
            visible.next();
        }, 3000);
    }

    private long installedVersion(String pkg) {
        try {
            return getPackageManager().getPackageInfo(pkg, 0).getLongVersionCode();
        } catch (PackageManager.NameNotFoundException e) {
            return -1;
        }
    }

    private void detail(Item item) {
        String message = item.desc + "\n\n" + Math.max(1, item.size / 1024) + " KB"
                + (item.needsPc ? "\nParte das funções precisa de um passo no PC." : "");
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle(item.name).setMessage(message)
                .setNegativeButton("Voltar", null);
        if (item.theme) {
            d.setPositiveButton("Aplicar", (x, y) -> fetch(item));
        } else {
            long have = installedVersion(item.pkg);
            if (have < item.versionCode) {
                d.setPositiveButton(have < 0 ? "Instalar" : "Atualizar", (x, y) -> fetch(item));
            } else {
                Intent open = getPackageManager().getLeanbackLaunchIntentForPackage(item.pkg);
                if (open != null) d.setPositiveButton("Abrir", (x, y) -> startActivity(open));
                d.setNeutralButton("Reinstalar", (x, y) -> fetch(item));
            }
        }
        d.show();
    }

    private void confirmReset() {
        new AlertDialog.Builder(this).setTitle("Repor o teu tema anterior?").setNegativeButton("Voltar", null)
                .setPositiveButton("Repor", (d, w) -> run(() -> {
                    Themes.reset(this);
                    return "O teu tema foi reposto";
                })).show();
    }

    private void fetch(Item item) {
        run(() -> {
            // A name of our own: nothing from the catalog decides where the download is written.
            File file = File.createTempFile("loja-", item.theme ? ".zip" : ".apk", getCacheDir());
            try {
                Net.verified(base + item.file, item.sha256, file);
                if (item.theme) {
                    Themes.apply(this, file);
                    return "Tema aplicado. Carrega em Home para ver.";
                }
                if (Updates.LAUNCHER.equals(item.pkg)) KeyServices.remember(this);
                Installer.install(this, file, item.pkg);
                return null;
            } finally {
                file.delete();
            }
        });
    }

    private interface Job {
        String run() throws Exception;
    }

    private void run(Job job) {
        if (busy) return;
        busy = true;
        status.setText("A trabalhar…");
        work.execute(() -> {
            String result;
            try {
                result = job.run();
            } catch (SecurityException e) {
                result = "Falta uma permissão da Loja (ver README)";
            } catch (Exception e) {
                android.util.Log.w("TvLoja", "job failed", e);
                result = "Falhou: " + e.getMessage();
                queue.clear();
            }
            String text = result;
            ui.post(() -> {
                busy = false;
                show(shown);
                if (text != null) Toast.makeText(this, text, Toast.LENGTH_LONG).show();
            });
        });
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View reuse, ViewGroup parent) {
            LinearLayout cell = (LinearLayout) reuse;
            if (cell == null) {
                cell = new LinearLayout(MainActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setPadding(dp(6), dp(6), dp(6), dp(6));
                ImageView image = new ImageView(MainActivity.this);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setBackgroundColor(Color.parseColor("#1B1E24"));
                cell.addView(image, new LinearLayout.LayoutParams(-1, dp(112)));
                TextView name = text(15, "#FFFFFF");
                name.setSingleLine(true);
                name.setPadding(0, dp(6), 0, 0);
                cell.addView(name);
            }
            Item item = shown.get(i);
            boolean installed = !item.theme && installedVersion(item.pkg) >= 0;
            ((TextView) cell.getChildAt(1)).setText(installed ? "✓ " + item.name : item.name);
            picture((ImageView) cell.getChildAt(0), base + item.image);
            return cell;
        }
    }

    private void picture(ImageView view, String url) {
        view.setTag(url);
        Bitmap hit = cache.get(url);
        view.setImageBitmap(hit);
        if (hit != null) return;
        images.execute(() -> {
            if (!url.equals(view.getTag())) return;   // scrolled away before its turn
            try {
                byte[] data = Net.bytes(url);
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 3;
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                if (b == null) return;
                cache.put(url, b);
                ui.post(() -> {
                    if (url.equals(view.getTag())) view.setImageBitmap(b);
                });
            } catch (Exception ignored) {
                // no picture: the name is still there
            }
        });
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private TextView text(int sp, String color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(Color.parseColor(color));
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}

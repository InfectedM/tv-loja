package com.infectedm.tvloja;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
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
    private TextView updates, tabAddons, tabThemes, focusName, focusDesc;
    private GridView grid;
    private View glow;
    private int glowColor;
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
        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(Ui.NIGHT);
        glow = new View(this);
        screen.addView(glow, new FrameLayout.LayoutParams(-1, dp(360)));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(26), dp(48), 0);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, 24, Ui.TEXT, 500);
        title.setText("Loja");
        add(bar, title, 24);
        add(bar, tabAddons = Ui.pill(this, "Add-ons", 0, Ui.MUTED, () -> show(addons)), 4);
        add(bar, tabThemes = Ui.pill(this, "Temas", 0, Ui.MUTED, () -> show(themes)), 4);
        status = Ui.text(this, 13, Ui.MUTED, 400);
        status.setPadding(dp(12), 0, 0, 0);
        status.setSingleLine(true);
        bar.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        updates = Ui.pill(this, "", Ui.AMBER, Ui.NIGHT, this::confirmUpdates);
        updates.setVisibility(View.GONE);
        add(bar, updates, 8);
        add(bar, Ui.pill(this, "Repor o meu tema", 0x14FFFFFF, Ui.TEXT, this::confirmReset), 8);
        add(bar, Ui.pill(this, "Atualizar lista", 0x14FFFFFF, Ui.TEXT, this::load), 0);
        root.addView(bar);

        focusName = Ui.text(this, 40, Ui.TEXT, 200);
        focusName.setSingleLine(true);
        focusName.setPadding(0, dp(24), 0, 0);
        root.addView(focusName);
        focusDesc = Ui.text(this, 14, Ui.MUTED, 400);
        focusDesc.setSingleLine(true);
        focusDesc.setEllipsize(android.text.TextUtils.TruncateAt.END);
        focusDesc.setPadding(0, dp(6), dp(240), dp(6));
        root.addView(focusDesc);

        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(18));
        grid.setHorizontalSpacing(dp(20));
        grid.setPadding(0, dp(14), 0, dp(32));
        grid.setClipToPadding(false);
        grid.setClipChildren(false);
        grid.setVerticalScrollBarEnabled(false);
        grid.setSelector(android.R.color.transparent);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> detail(shown.get(pos)));
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                focusChanged();
            }

            @Override public void onNothingSelected(AdapterView<?> p) {
                focusChanged();
            }
        });
        grid.setOnFocusChangeListener((v, has) -> focusChanged());
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        screen.addView(root);
        setContentView(screen);
        show(addons);
        load();
    }

    private void add(LinearLayout row, View v, int gapDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.rightMargin = dp(gapDp);
        row.addView(v, p);
    }

    private Item focused() {
        if (shown.isEmpty()) return null;
        int i = grid.getSelectedItemPosition();
        return shown.get(i >= 0 && i < shown.size() ? i : 0);
    }

    /** The big name, the line under it, the glow and which cover is lifted all follow the selection. */
    private void focusChanged() {
        Item item = focused();
        focusName.setText(item == null ? "" : item.name);
        focusDesc.setText(item == null ? "" : item.desc);
        for (int i = 0; i < grid.getChildCount(); i++) {
            lift(grid.getChildAt(i), grid.getFirstVisiblePosition() + i, true);
        }
        Bitmap cover = item == null ? null : cache.get(base + item.image);
        tint(cover == null ? 0xFF3A3F63 : Bitmap.createScaledBitmap(cover, 1, 1, true).getPixel(0, 0));
    }

    private void tint(int color) {
        if (color == glowColor) return;
        glowColor = color;
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{(color & 0x00FFFFFF) | 0x59000000, color & 0x00FFFFFF});
        glow.setBackground(d);
    }

    private void lift(View cell, int position, boolean animate) {
        View cover = ((LinearLayout) cell).getChildAt(0);
        boolean on = grid.hasFocus() && position == grid.getSelectedItemPosition();
        cover.setForeground(on ? Ui.ring(this, 12) : null);
        float scale = on ? 1.07f : 1f;
        if (animate) cover.animate().scaleX(scale).scaleY(scale).setDuration(140);
        else {
            cover.setScaleX(scale);
            cover.setScaleY(scale);
        }
        ((TextView) ((LinearLayout) cell).getChildAt(1)).setTextColor(on ? Ui.TEXT : Ui.MUTED);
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
                    grid.requestFocus();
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
        tabAddons.setSelected(list == addons);
        tabThemes.setSelected(list == themes);
        status.setText(list.isEmpty() ? "" : list.size() + (list == addons ? " add-ons" : " temas"));
        adapter.notifyDataSetChanged();
        grid.post(this::focusChanged);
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
        for (Item i : found) names.append(names.length() == 0 ? "" : ", ").append(i.name);
        Ui.sheet(this, null, "Há atualizações", names + ".", "O Android pede confirmação em cada uma.",
                new Ui.Action("Atualizar", () -> {
                    queue.clear();
                    queue.addAll(found);
                    next();
                }), new Ui.Action("Depois", null));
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
        List<Ui.Action> actions = new ArrayList<>();
        if (item.theme) {
            actions.add(new Ui.Action("Aplicar", () -> fetch(item)));
        } else {
            long have = installedVersion(item.pkg);
            if (have < item.versionCode) {
                actions.add(new Ui.Action(have < 0 ? "Instalar" : "Atualizar", () -> fetch(item)));
            } else {
                Intent open = getPackageManager().getLeanbackLaunchIntentForPackage(item.pkg);
                if (open != null) actions.add(new Ui.Action("Abrir", () -> startActivity(open)));
                actions.add(new Ui.Action("Reinstalar", () -> fetch(item)));
            }
        }
        actions.add(new Ui.Action("Voltar", null));
        Ui.sheet(this, cache.get(base + item.image), item.name, item.desc,
                item.needsPc ? "Parte das funções precisa de um passo no PC." : null,
                actions.toArray(new Ui.Action[0]));
    }

    private void confirmReset() {
        Ui.sheet(this, null, "Repor o teu tema anterior?", "Volta ao que a TV tinha antes do primeiro tema da loja.",
                null, new Ui.Action("Repor", () -> run(() -> {
                    Themes.reset(this);
                    return "O teu tema foi reposto";
                })), new Ui.Action("Voltar", null));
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
                cell.setClipChildren(false);
                ImageView image = new ImageView(MainActivity.this);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setBackground(Ui.round(MainActivity.this, Ui.SURFACE, 12));
                Ui.corners(image, 12);
                cell.addView(image, new LinearLayout.LayoutParams(-1, dp(113)));
                TextView name = Ui.text(MainActivity.this, 13, Ui.MUTED, 400);
                name.setSingleLine(true);
                name.setPadding(dp(2), dp(11), 0, 0);
                cell.addView(name);
            }
            Item item = shown.get(i);
            boolean installed = !item.theme && installedVersion(item.pkg) >= 0;
            ((TextView) cell.getChildAt(1)).setText(installed ? item.name + "  ✓" : item.name);
            picture((ImageView) cell.getChildAt(0), base + item.image);
            lift(cell, i, false);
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
                    Item now = focused();
                    if (now != null && url.equals(base + now.image)) focusChanged();
                });
            } catch (Exception ignored) {
                // no picture: the name is still there
            }
        });
    }

    private int dp(int v) {
        return Ui.dp(this, v);
    }
}

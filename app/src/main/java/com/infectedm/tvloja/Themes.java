package com.infectedm.tvloja;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Writes themes through the launcher's ThemeProvider, as tools/theme.sh does; needs WRITE_SECURE_SETTINGS. */
final class Themes {
    private static final Uri BASE = Uri.parse("content://com.gathin.tvhome.theme");

    static void apply(Context ctx, File zip) throws Exception {
        // Read and check everything before touching the current theme.
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (ZipFile z = new ZipFile(zip)) {
            for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
                ZipEntry entry = e.nextElement();
                if (!ThemeRules.allowed(entry.getName())) throw new IOException("tema com ficheiros inesperados");
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = z.getInputStream(entry)) {
                    Net.copy(in, out);
                }
                files.put(entry.getName(), out.toByteArray());
            }
        }
        byte[] config = files.get("config.json");
        if (config == null) throw new IOException("tema sem config.json");
        ContentResolver cr = ctx.getContentResolver();
        File own = backupOnce(ctx, cr);
        files.put("config.json", ThemeRules.merge(new String(config, StandardCharsets.UTF_8),
                current(cr), text(new File(own, "config.json"))).getBytes(StandardCharsets.UTF_8));
        clear(cr);
        for (Map.Entry<String, byte[]> f : files.entrySet()) write(cr, f.getKey(), f.getValue());
        bump(cr);
    }

    /** Puts back the theme that was on the TV before the store first changed it. */
    static void reset(Context ctx) throws IOException {
        ContentResolver cr = ctx.getContentResolver();
        File own = new File(ctx.getFilesDir(), "own-theme");
        if (!own.isDirectory()) throw new IOException("ainda não aplicaste nenhum tema");
        String backup = text(new File(own, "config.json"));
        String now = current(cr);
        String restored;
        try {
            restored = ThemeRules.restore(backup == null ? "{}" : backup, now);
        } catch (org.json.JSONException e) {
            throw new IOException(e);
        }
        clear(cr);
        if (!"{}".equals(restored)) write(cr, "config.json", restored.getBytes(StandardCharsets.UTF_8));
        restore(cr, own, "wallpaper.jpg");
        String[] pictures = new File(own, "wallpapers").list();
        if (pictures != null) for (String name : pictures) restore(cr, own, "wallpapers/" + name);
        bump(cr);
    }

    private static String text(File f) throws IOException {
        return f.exists() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : null;
    }

    /** The config on the TV now, or null when there is none. */
    private static String current(ContentResolver cr) throws IOException {
        try (InputStream in = cr.openInputStream(Uri.withAppendedPath(BASE, "config.json"))) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Net.copy(in, out);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    private static void restore(ContentResolver cr, File own, String path) throws IOException {
        File f = new File(own, path);
        if (f.exists()) write(cr, path, Files.readAllBytes(f.toPath()));
    }

    /** Copies the current theme into the app once; nothing is touched unless the whole copy worked. */
    private static File backupOnce(Context ctx, ContentResolver cr) throws IOException {
        File own = new File(ctx.getFilesDir(), "own-theme");
        if (own.isDirectory()) return own;
        List<String> paths = new ArrayList<>();
        paths.add("config.json");
        paths.add("wallpaper.jpg");
        try (Cursor c = cr.query(Uri.withAppendedPath(BASE, "wallpapers"), null, null, null, null)) {
            if (c == null) throw new IOException("atualiza o launcher antes de aplicar temas");
            while (c.moveToNext()) paths.add("wallpapers/" + c.getString(0));
        }
        File partial = new File(ctx.getFilesDir(), "own-theme.partial");
        new File(partial, "wallpapers").mkdirs();
        for (String path : paths) {
            if (!ThemeRules.allowed(path)) continue;
            try (InputStream in = cr.openInputStream(Uri.withAppendedPath(BASE, path));
                 OutputStream out = new FileOutputStream(new File(partial, path))) {
                Net.copy(in, out);
            } catch (FileNotFoundException e) {
                new File(partial, path).delete();   // the TV has no such file
            }
        }
        if (!partial.renameTo(own)) throw new IOException("não consegui guardar o teu tema");
        return own;
    }

    private static void clear(ContentResolver cr) {
        for (String p : new String[]{"config.json", "wallpaper.jpg", "wallpapers/captions.txt", "wallpapers"}) {
            cr.delete(Uri.withAppendedPath(BASE, p), null, null);
        }
    }

    /** The launcher reloads when this changes. */
    private static void bump(ContentResolver cr) throws IOException {
        write(cr, "theme_revision", UUID.randomUUID().toString().replace("-", "").getBytes(StandardCharsets.UTF_8));
    }

    private static void write(ContentResolver cr, String path, byte[] data) throws IOException {
        try (OutputStream out = cr.openOutputStream(Uri.withAppendedPath(BASE, path), "wt")) {
            if (out == null) throw new IOException("o launcher recusou o tema");
            out.write(data);
        }
    }
}

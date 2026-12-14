package com.infectedm.tvloja;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.LinkedHashMap;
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
        files.put("config.json", ThemeRules.filter(new String(config, StandardCharsets.UTF_8))
                .getBytes(StandardCharsets.UTF_8));
        ContentResolver cr = ctx.getContentResolver();
        clear(cr);
        for (Map.Entry<String, byte[]> f : files.entrySet()) write(cr, f.getKey(), f.getValue());
        bump(cr);
    }

    static void reset(Context ctx) throws IOException {
        ContentResolver cr = ctx.getContentResolver();
        clear(cr);
        bump(cr);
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

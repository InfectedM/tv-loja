package com.infectedm.tvloja;

import android.content.ContentResolver;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/** Reinstalling the launcher can leave its button services unbound: remember the list and write it again. */
final class KeyServices {
    private static final String KEY = "services";

    static void remember(Context ctx) {
        String on = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE).edit().putString(KEY, on).commit();
    }

    static void restore(Context ctx) {
        String on = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE).getString(KEY, null);
        if (on == null || on.isEmpty()) return;
        ContentResolver cr = ctx.getContentResolver();
        // Android binds again only when the list changes.
        Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "");
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, on);
            Settings.Secure.putString(cr, Settings.Secure.ACCESSIBILITY_ENABLED, "1");
        }, 1500);
    }
}

package com.infectedm.tvloja;

import org.json.JSONException;
import org.json.JSONObject;

/** What a downloaded theme may change. Plain Java, so it is unit tested. */
final class ThemeRules {
    /** The owner's choices about apps and behaviour: a theme changes the look, never these. */
    private static final String[] OWNER_KEYS = {"dock_apps", "hidden_apps", "live_tv_package",
            "settings_key_panel", "home_idle_clock_minutes"};

    /** The theme's config with the owner's keys taken from their own config (null: they had none). */
    static String merge(String themeJson, String ownJson) throws JSONException {
        JSONObject theme = new JSONObject(themeJson);
        JSONObject own = ownJson == null ? new JSONObject() : new JSONObject(ownJson);
        for (String key : OWNER_KEYS) {
            theme.remove(key);
            if (own.has(key)) theme.put(key, own.get(key));
        }
        return theme.toString();
    }

    static boolean allowed(String path) {
        return path.equals("config.json") || path.equals("wallpaper.jpg") || path.equals("wallpapers/captions.txt")
                || (path.matches("(?i)wallpapers/[A-Za-z0-9_.-]+\\.(jpg|jpeg|png|webp)") && !path.contains(".."));
    }
}

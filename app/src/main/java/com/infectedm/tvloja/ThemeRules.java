package com.infectedm.tvloja;

import org.json.JSONException;
import org.json.JSONObject;

/** What a downloaded theme may change. Plain Java, so it is unit tested. */
final class ThemeRules {
    /** The owner's choices about apps and behaviour: a theme changes the look, never these. */
    private static final String[] OWNER_KEYS = {"dock_apps", "hidden_apps", "live_tv_package",
            "settings_key_panel", "home_idle_clock_minutes",
            "app_keys", "volume_pauses_filter"};

    /** A theme's config, with the owner's keys as they are on the TV now, else as they were backed up. */
    static String merge(String themeJson, String currentJson, String backupJson) throws JSONException {
        JSONObject theme = new JSONObject(themeJson);
        for (String key : OWNER_KEYS) theme.remove(key);
        keep(theme, currentJson, backupJson);
        return theme.toString();
    }

    /** The backed up config, keeping whatever the owner's keys are now. */
    static String restore(String backupJson, String currentJson) throws JSONException {
        JSONObject out = new JSONObject(backupJson);
        keep(out, currentJson, backupJson);
        return out.toString();
    }

    private static void keep(JSONObject into, String currentJson, String backupJson) throws JSONException {
        JSONObject current = parse(currentJson), backup = parse(backupJson);
        for (String key : OWNER_KEYS) {
            if (current.has(key)) into.put(key, current.get(key));
            else if (backup.has(key)) into.put(key, backup.get(key));
        }
    }

    private static JSONObject parse(String json) throws JSONException {
        return json == null ? new JSONObject() : new JSONObject(json);
    }

    static boolean allowed(String path) {
        return path.equals("config.json") || path.equals("wallpaper.jpg") || path.equals("wallpapers/captions.txt")
                || (path.matches("(?i)wallpapers/[A-Za-z0-9_.-]+\\.(jpg|jpeg|png|webp)") && !path.contains(".."));
    }
}

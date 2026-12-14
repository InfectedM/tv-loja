package com.infectedm.tvloja;

import org.json.JSONException;
import org.json.JSONObject;

/** What a downloaded theme may change. Plain Java, so it is unit tested. */
final class ThemeRules {
    /** Chosen by the TV's owner when the launcher was built; a theme does not get to replace them. */
    private static final String[] OWNER_KEYS = {"dock_apps", "hidden_apps", "live_tv_package"};

    static String filter(String configJson) throws JSONException {
        JSONObject o = new JSONObject(configJson);
        for (String key : OWNER_KEYS) o.remove(key);
        return o.toString();
    }

    static boolean allowed(String path) {
        return path.equals("config.json") || path.equals("wallpaper.jpg") || path.equals("wallpapers/captions.txt")
                || (path.matches("(?i)wallpapers/[A-Za-z0-9_.-]+\\.(jpg|jpeg|png|webp)") && !path.contains(".."));
    }
}

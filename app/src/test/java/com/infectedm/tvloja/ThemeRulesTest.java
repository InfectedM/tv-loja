package com.infectedm.tvloja;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class ThemeRulesTest {
    @Test public void aThemeNeverSetsTheOwnersKeys() throws Exception {
        String out = ThemeRules.merge("{\"columns\":6,\"dock_apps\":[\"a\"],\"hidden_apps\":[],\"live_tv_package\":\"x\"}", null);
        JSONObject o = new JSONObject(out);
        assertEquals(1, o.length());
        assertEquals(6, o.getInt("columns"));
    }

    @Test public void theOwnersOwnValuesStay() throws Exception {
        JSONObject o = new JSONObject(ThemeRules.merge("{\"home_idle_clock_minutes\":0,\"columns\":6}",
                "{\"home_idle_clock_minutes\":10,\"settings_key_panel\":true,\"columns\":4}"));
        assertEquals(10, o.getInt("home_idle_clock_minutes"));
        assertTrue(o.getBoolean("settings_key_panel"));
        assertEquals(6, o.getInt("columns"));
    }

    @Test(expected = org.json.JSONException.class) public void refusesBrokenJson() throws Exception {
        ThemeRules.merge("<html>", null);
    }

    @Test public void acceptsThemeFiles() {
        assertTrue(ThemeRules.allowed("config.json"));
        assertTrue(ThemeRules.allowed("wallpaper.jpg"));
        assertTrue(ThemeRules.allowed("wallpapers/01-dusk.JPG"));
        assertTrue(ThemeRules.allowed("wallpapers/captions.txt"));
    }

    @Test public void refusesAnythingElse() {
        assertFalse(ThemeRules.allowed("../config.json"));
        assertFalse(ThemeRules.allowed("wallpapers/../x.jpg"));
        assertFalse(ThemeRules.allowed("wallpapers/a/b.jpg"));
        assertFalse(ThemeRules.allowed("theme_revision"));
        assertFalse(ThemeRules.allowed("wallpapers/run.sh"));
    }
}

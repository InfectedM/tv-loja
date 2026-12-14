package com.infectedm.tvloja;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class ThemeRulesTest {
    @Test public void keepsTheOwnersApps() throws Exception {
        String out = ThemeRules.filter("{\"columns\":6,\"dock_apps\":[\"a\"],\"hidden_apps\":[],\"live_tv_package\":\"x\"}");
        JSONObject o = new JSONObject(out);
        assertEquals(1, o.length());
        assertEquals(6, o.getInt("columns"));
    }

    @Test(expected = org.json.JSONException.class) public void refusesBrokenJson() throws Exception {
        ThemeRules.filter("<html>");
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

package com.infectedm.tvloja;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class ThemeRulesTest {
    @Test public void aThemeNeverSetsTheOwnersKeys() throws Exception {
        String out = ThemeRules.merge("{\"columns\":6,\"dock_apps\":[\"a\"],\"hidden_apps\":[],\"live_tv_package\":\"x\"}", null, null);
        JSONObject o = new JSONObject(out);
        assertEquals(1, o.length());
        assertEquals(6, o.getInt("columns"));
    }

    @Test public void theOwnersOwnValuesStay() throws Exception {
        JSONObject o = new JSONObject(ThemeRules.merge("{\"home_idle_clock_minutes\":0,\"columns\":6}",
                "{\"home_idle_clock_minutes\":10,\"settings_key_panel\":true,\"columns\":4}", null));
        assertEquals(10, o.getInt("home_idle_clock_minutes"));
        assertTrue(o.getBoolean("settings_key_panel"));
        assertEquals(6, o.getInt("columns"));
    }

    @Test(expected = org.json.JSONException.class) public void refusesBrokenJson() throws Exception {
        ThemeRules.merge("<html>", null, null);
    }

    @Test public void theCurrentChoicesBeatTheBackup() throws Exception {
        JSONObject o = new JSONObject(ThemeRules.merge("{}", "{\"dock_apps\":[\"new\"]}",
                "{\"dock_apps\":[\"old\"],\"live_tv_package\":\"tv\"}"));
        assertEquals("new", o.getJSONArray("dock_apps").getString(0));
        assertEquals("tv", o.getString("live_tv_package"));
    }

    @Test public void restoringTheBackupKeepsTheCurrentDock() throws Exception {
        JSONObject o = new JSONObject(ThemeRules.restore("{\"columns\":4}",
                "{\"columns\":6,\"dock_apps\":[\"a\"]}"));
        assertEquals(4, o.getInt("columns"));
        assertEquals("a", o.getJSONArray("dock_apps").getString(0));
    }

    @Test public void theRemotesShortcutsStay() throws Exception {
        String current = "{\"app_keys\":[\"313:tv.app\"],\"volume_pauses_filter\":true}";
        JSONObject applied = new JSONObject(ThemeRules.merge(
                "{\"app_keys\":[\"313:other\"],\"volume_pauses_filter\":false}", current, null));
        assertEquals("313:tv.app", applied.getJSONArray("app_keys").getString(0));
        assertTrue(applied.getBoolean("volume_pauses_filter"));
        JSONObject restored = new JSONObject(ThemeRules.restore("{\"columns\":4}", current));
        assertEquals("313:tv.app", restored.getJSONArray("app_keys").getString(0));
        assertTrue(restored.getBoolean("volume_pauses_filter"));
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

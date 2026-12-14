package com.infectedm.tvloja;

import org.json.JSONObject;

/** One add-on or theme from catalog.json. */
final class Item {
    final boolean theme, needsPc;
    final String id, name, desc, file, sha256, image, pkg;
    final long size, versionCode;

    Item(JSONObject o, boolean theme) throws org.json.JSONException {
        this.theme = theme;
        id = o.getString("id");
        name = o.getString("name");
        desc = o.optString("desc");
        file = o.getString(theme ? "zip" : "apk");
        sha256 = o.getString("sha256");
        image = o.optString("image");
        size = o.getLong("size");
        pkg = o.optString("package");
        versionCode = o.optLong("versionCode");
        needsPc = o.optBoolean("needsPc");
    }
}

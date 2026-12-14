package com.infectedm.tvloja;

import static org.junit.Assert.assertEquals;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class UpdatesTest {
    private static Item app(String pkg, long version) throws Exception {
        return new Item(new JSONObject().put("id", pkg).put("name", pkg).put("apk", pkg + ".apk")
                .put("sha256", "x").put("size", 1).put("package", pkg).put("versionCode", version), false);
    }

    private static List<String> ids(List<Item> items) {
        List<String> out = new ArrayList<>();
        for (Item i : items) out.add(i.id);
        return out;
    }

    @Test public void onlyInstalledAndOlder() throws Exception {
        List<Item> addons = Arrays.asList(app("old", 2), app("same", 2), app("absent", 2));
        List<Item> out = Updates.pending(addons, new ArrayList<>(),
                p -> p.equals("old") ? 1 : p.equals("same") ? 2 : -1);
        assertEquals(Arrays.asList("old"), ids(out));
    }

    @Test public void theStoreGoesLast() throws Exception {
        List<Item> apps = Arrays.asList(app(Updates.STORE, 9), app(Updates.LAUNCHER, 9));
        List<Item> out = Updates.pending(Arrays.asList(app("addon", 9)), apps, p -> 1);
        assertEquals(Arrays.asList("addon", Updates.LAUNCHER, Updates.STORE), ids(out));
    }
}

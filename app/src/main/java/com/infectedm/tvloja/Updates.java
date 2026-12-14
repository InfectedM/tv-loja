package com.infectedm.tvloja;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

/** Which installed apps are behind the catalog, and in what order to update them. */
final class Updates {
    static final String LAUNCHER = "com.gathin.tvhome";
    static final String STORE = "com.infectedm.tvloja";

    /** installed gives the version on the TV, or -1. The store is last: replacing it ends this process. */
    static List<Item> pending(List<Item> addons, List<Item> apps, ToLongFunction<String> installed) {
        List<Item> all = new ArrayList<>(addons);
        for (Item i : apps) if (!i.pkg.equals(STORE)) all.add(i);
        for (Item i : apps) if (i.pkg.equals(STORE)) all.add(i);
        List<Item> out = new ArrayList<>();
        for (Item i : all) {
            long have = installed.applyAsLong(i.pkg);
            if (have >= 0 && have < i.versionCode) out.add(i);
        }
        return out;
    }
}

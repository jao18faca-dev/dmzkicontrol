package com.dmzkicontrol.registry;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Ids ("dmzkicontrol:disc_...") dos discos do add-on, sem carregar o registro inteiro (usado pelo mixin do Character). */
public final class DiscKeys {
    private static final Set<String> KEYS = new LinkedHashSet<>();
    public static final Set<String> ALL = Collections.unmodifiableSet(KEYS);

    private DiscKeys() {}

    static void add(String key) {
        KEYS.add(key);
    }

    public static boolean ours(String key) {
        return key != null && KEYS.contains(key);
    }
}

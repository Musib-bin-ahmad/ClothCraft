package com.clothcraft.fabric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Holds one instance of every available fabric, looked up by name (HashMap).
 * The display order is kept in a separate list because a HashMap has no order.
 */
public final class FabricRegistry {

    private static final Map<String, Fabric> FABRICS = new HashMap<>();
    private static final List<String> ORDER = new ArrayList<>();

    static {
        register(new Cotton());
        register(new Denim());
        register(new Linen());
        register(new Silk());
    }

    private FabricRegistry() {
    }

    private static void register(Fabric fabric) {
        String key = fabric.getName().toLowerCase();
        FABRICS.put(key, fabric);
        ORDER.add(key);
    }

    /** Returns the fabric with the given name (case insensitive) or null if unknown. */
    public static Fabric get(String name) {
        return name == null ? null : FABRICS.get(name.toLowerCase());
    }

    /** All fabrics in display order (cheapest first). */
    public static List<Fabric> getAll() {
        List<Fabric> result = new ArrayList<>();
        for (String key : ORDER) {
            result.add(FABRICS.get(key));
        }
        return Collections.unmodifiableList(result);
    }

    public static Fabric getDefault() {
        return FABRICS.get("cotton");
    }
}

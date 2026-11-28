package me.minebuilders.clearlag.integrations;

import me.minebuilders.clearlag.Clearlag;

/** Loaded reflectively only when PlaceholderAPI is installed and enabled. */
public final class PlaceholderApiHook {
    private PlaceholderApiHook() { }
    public static Object register() {
        ClearLagExpansion expansion = new ClearLagExpansion();
        expansion.register();
        return expansion;
    }
    public static void unregister(Object expansion) {
        if (expansion instanceof ClearLagExpansion clearLagExpansion) clearLagExpansion.unregister();
    }
}

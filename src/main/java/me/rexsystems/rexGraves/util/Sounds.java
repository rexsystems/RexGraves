package me.rexsystems.rexGraves.util;

import org.bukkit.Keyed;
import org.bukkit.Registry;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Turns config sound names into sound keys. Works with BLOCK_CHEST_OPEN, block.chest.open
 * and resource pack sounds like mypack:grave.open, on every version (Sound stopped being an enum in 1.21.3).
 */
public final class Sounds {

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    private Sounds() {
    }

    /** @return a sound key, or empty if the name is blank or unknown */
    public static String key(String configured) {
        if (configured == null || configured.isBlank()) {
            return "";
        }
        return CACHE.computeIfAbsent(configured.trim(), Sounds::resolve);
    }

    private static String resolve(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.indexOf('.') >= 0 || lower.indexOf(':') >= 0) {
            return lower;
        }
        for (Keyed sound : Registry.SOUNDS) {
            if (sound.getKey().getKey().replace('.', '_').equals(lower)) {
                return sound.getKey().toString();
            }
        }
        return "";
    }
}

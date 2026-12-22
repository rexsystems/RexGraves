package me.rexsystems.rexGraves.util;

import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.util.List;
import java.util.Locale;

/**
 * Numbers inside permissions, e.g. rexgraves.limit.5. The best one wins and 0 means "no limit".
 */
public final class PermissionLimits {

    private PermissionLimits() {
    }

    public static long of(Player player, String prefix, long fallback) {
        return best(player.getEffectivePermissions().stream()
                .filter(PermissionAttachmentInfo::getValue)
                .map(PermissionAttachmentInfo::getPermission)
                .toList(), prefix, fallback);
    }

    static long best(List<String> permissions, String prefix, long fallback) {
        long best = -1L;
        for (String permission : permissions) {
            String lower = permission.toLowerCase(Locale.ROOT);
            if (!lower.startsWith(prefix)) {
                continue;
            }
            try {
                long value = Long.parseLong(lower.substring(prefix.length()));
                if (value == 0L) {
                    return 0L;
                }
                best = Math.max(best, value);
            } catch (NumberFormatException ignored) {
                // e.g. rexgraves.limit.* - not a number
            }
        }
        return best < 0L ? fallback : best;
    }
}

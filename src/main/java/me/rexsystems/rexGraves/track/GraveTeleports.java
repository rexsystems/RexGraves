package me.rexsystems.rexGraves.track;

import me.rexsystems.rexGraves.RexGraves;
import me.rexsystems.rexGraves.grave.Grave;
import me.rexsystems.rexGraves.util.LocationUtil;
import me.rexsystems.rexGraves.util.MessageService;
import me.rexsystems.rexGraves.util.SchedulerUtils;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Teleports to graves: optional warmup and cooldown, and a landing spot that does not kill the player again.
 */
public class GraveTeleports {

    private final RexGraves plugin;
    /** Player -> when they may teleport again */
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> warmingUp = ConcurrentHashMap.newKeySet();

    public GraveTeleports(RexGraves plugin) {
        this.plugin = plugin;
    }

    /** Teleport to an own grave, with warmup and cooldown unless the player is staff. */
    public void request(Player player, Grave grave, int index) {
        Map<String, String> placeholders = plugin.getGraveManager().placeholders(grave, index);
        boolean staff = player.hasPermission("rexgraves.admin");
        long now = System.currentTimeMillis();
        long readyAt = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (!staff && readyAt > now) {
            placeholders.put("seconds", String.valueOf((readyAt - now + 999L) / 1000L));
            MessageService.send(player, plugin.getConfigManager().prefixed("teleport-cooldown"), placeholders);
            return;
        }

        long warmup = staff ? 0L : plugin.getConfigManager().teleportWarmupSeconds();
        if (warmup <= 0L) {
            teleport(player, grave, index, false);
            return;
        }
        if (!warmingUp.add(player.getUniqueId())) {
            return;
        }
        placeholders.put("seconds", String.valueOf(warmup));
        MessageService.send(player, plugin.getConfigManager().prefixed("teleport-warmup"), placeholders);
        waitStill(player, player.getLocation(), grave, index, warmup * 4L);
    }

    private void waitStill(Player player, Location start, Grave grave, int index, long checksLeft) {
        player.getScheduler().runDelayed(plugin, task -> {
            Location now = player.getLocation();
            if (player.isDead() || !now.getWorld().equals(start.getWorld()) || now.distanceSquared(start) > 0.25) {
                warmingUp.remove(player.getUniqueId());
                MessageService.send(player, plugin.getConfigManager().prefixed("teleport-moved"));
            } else if (checksLeft > 1L) {
                waitStill(player, start, grave, index, checksLeft - 1L);
            } else {
                warmingUp.remove(player.getUniqueId());
                teleport(player, grave, index, false);
            }
        }, () -> warmingUp.remove(player.getUniqueId()), 5L);
    }

    /** @param force go to the exact grave if there is no safe spot next to it (staff) */
    public void teleport(Player player, Grave grave, int index, boolean force) {
        Location location = grave.getLocation();
        if (location == null || plugin.getGraveManager().get(grave.getId()).isEmpty()) {
            MessageService.send(player, plugin.getConfigManager().prefixed("not-found"));
            return;
        }
        location.getWorld().getChunkAtAsync(location).thenAccept(chunk ->
                SchedulerUtils.runAtLocation(plugin, location, () -> {
                    Location landing = LocationUtil.safeLanding(location);
                    if (landing == null && force) {
                        landing = location.clone().add(0, 1, 0);
                    }
                    if (landing == null) {
                        MessageService.send(player, plugin.getConfigManager().prefixed("teleport-unsafe"),
                                plugin.getGraveManager().placeholders(grave, index));
                        return;
                    }
                    player.teleportAsync(landing).thenAccept(success -> {
                        if (Boolean.TRUE.equals(success)) {
                            cooldowns.put(player.getUniqueId(), System.currentTimeMillis()
                                    + plugin.getConfigManager().teleportCooldownSeconds() * 1000L);
                            MessageService.send(player, plugin.getConfigManager().prefixed("teleported"),
                                    plugin.getGraveManager().placeholders(grave, index));
                        }
                    });
                }));
    }
}

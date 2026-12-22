package me.rexsystems.rexGraves.track;

import me.rexsystems.rexGraves.RexGraves;
import me.rexsystems.rexGraves.grave.Grave;
import me.rexsystems.rexGraves.util.Directions;
import me.rexsystems.rexGraves.util.MessageService;
import me.rexsystems.rexGraves.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows an arrow and the distance to a grave in the action bar until the player gets there.
 */
public class GraveTracker {

    private static final double ARRIVED = 3.0;

    private final RexGraves plugin;
    /** Player -> grave id */
    private final Map<UUID, String> tracked = new ConcurrentHashMap<>();

    public GraveTracker(RexGraves plugin) {
        this.plugin = plugin;
    }

    public void start(Player player, Grave grave, int index) {
        tracked.put(player.getUniqueId(), grave.getId());
        MessageService.send(player, plugin.getConfigManager().prefixed("track-started"),
                plugin.getGraveManager().placeholders(grave, index));
        update(player);
    }

    /** @return false if nothing was tracked */
    public boolean stop(UUID playerId) {
        return tracked.remove(playerId) != null;
    }

    /** Called twice a second. */
    public void tick() {
        for (UUID playerId : tracked.keySet()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null) {
                tracked.remove(playerId);
            } else {
                SchedulerUtils.runForPlayer(plugin, player, () -> update(player));
            }
        }
    }

    private void update(Player player) {
        String graveId = tracked.get(player.getUniqueId());
        if (graveId == null || player.isDead()) {
            return;
        }
        Grave grave = plugin.getGraveManager().get(graveId).orElse(null);
        if (grave == null) {
            // Looted or expired; both have their own message.
            stop(player.getUniqueId());
            player.sendActionBar(MessageService.parse(""));
            return;
        }

        Map<String, String> placeholders = plugin.getGraveManager().placeholders(grave, 1);
        Location target = grave.getLocation();
        Location from = player.getLocation();
        if (target == null || !from.getWorld().equals(target.getWorld())) {
            player.sendActionBar(MessageService.parse(plugin.getConfigManager().message("track-other-world"), placeholders));
            return;
        }
        double distance = from.distance(target);
        if (distance <= ARRIVED) {
            stop(player.getUniqueId());
            player.sendActionBar(MessageService.parse(plugin.getConfigManager().message("track-arrived"), placeholders));
            return;
        }
        placeholders.put("arrow", Directions.arrow(from.getYaw(), target.getX() - from.getX(), target.getZ() - from.getZ()));
        placeholders.put("distance", String.valueOf(Math.round(distance)));
        placeholders.put("height", String.valueOf(Math.round(target.getY() - from.getY())));
        player.sendActionBar(MessageService.parse(plugin.getConfigManager().message("track"), placeholders));
    }
}

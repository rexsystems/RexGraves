package me.rexsystems.rexGraves.gui;

import me.rexsystems.rexGraves.RexGraves;
import me.rexsystems.rexGraves.grave.Grave;
import me.rexsystems.rexGraves.util.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * A player's own graves. Left click tracks one, right click teleports to it.
 */
public class GravesMenu implements InventoryHolder {

    private final RexGraves plugin;
    private final List<Grave> graves;
    private final Inventory inventory;

    public GravesMenu(RexGraves plugin, Player player) {
        this.plugin = plugin;
        List<Grave> owned = plugin.getGraveManager().getByOwner(player.getUniqueId());
        // Newest 54 if somebody really has more than that
        this.graves = owned.subList(Math.max(0, owned.size() - 54), owned.size());
        int offset = owned.size() - graves.size();
        int size = Math.max(9, (graves.size() + 8) / 9 * 9);
        this.inventory = Bukkit.createInventory(this, size, MessageService.parse(
                plugin.getConfigManager().raw().getString("menu.title", "Graves"),
                Map.of("count", String.valueOf(owned.size()))));
        for (int i = 0; i < graves.size(); i++) {
            Map<String, String> placeholders = plugin.getGraveManager().placeholders(graves.get(i), offset + i + 1);
            placeholders.put("distance", plugin.getGraveManager().distance(player, graves.get(i)));
            String icon = player.hasPermission("rexgraves.teleport") ? "menu.grave-teleport" : "menu.grave";
            inventory.setItem(i, MenuItems.fromConfig(plugin, icon, placeholders));
        }
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public void click(Player player, int rawSlot, boolean rightClick) {
        if (rawSlot < 0 || rawSlot >= graves.size()) {
            return;
        }
        Grave grave = graves.get(rawSlot);
        player.closeInventory();
        // Look it up again, it may have expired while the menu was open.
        int index = plugin.getGraveManager().getByOwner(player.getUniqueId()).indexOf(grave) + 1;
        if (index == 0) {
            MessageService.send(player, plugin.getConfigManager().prefixed("not-found"));
        } else if (rightClick && player.hasPermission("rexgraves.teleport")) {
            plugin.getTeleports().request(player, grave, index);
        } else if (player.hasPermission("rexgraves.locate")) {
            plugin.getTracker().start(player, grave, index);
        }
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}

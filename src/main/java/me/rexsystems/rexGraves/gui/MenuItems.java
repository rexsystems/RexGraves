package me.rexsystems.rexGraves.gui;

import me.rexsystems.rexGraves.RexGraves;
import me.rexsystems.rexGraves.util.MessageService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds menu items from a config section with material, name and lore.
 */
final class MenuItems {

    private MenuItems() {
    }

    static ItemStack fromConfig(RexGraves plugin, String path, Map<String, String> placeholders) {
        ConfigurationSection section = plugin.getConfigManager().raw().getConfigurationSection(path);
        Material material = section == null ? null : Material.matchMaterial(section.getString("material", ""));
        if (material == null || !material.isItem() || material.isAir()) {
            material = Material.PAPER;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (section == null || meta == null) {
            return item;
        }
        meta.displayName(line(section.getString("name", ""), placeholders));
        List<Component> lore = new ArrayList<>();
        for (String raw : section.getStringList("lore")) {
            lore.add(line(raw, placeholders));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    /** Item text is italic unless told otherwise. */
    private static Component line(String raw, Map<String, String> placeholders) {
        return Component.empty().decoration(TextDecoration.ITALIC, false)
                .append(MessageService.parse(raw, placeholders));
    }
}

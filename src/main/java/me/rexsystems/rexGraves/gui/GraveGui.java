package me.rexsystems.rexGraves.gui;

import me.rexsystems.rexGraves.RexGraves;
import me.rexsystems.rexGraves.grave.Grave;
import me.rexsystems.rexGraves.util.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Grave loot GUI. Shows the items in the slots they had in the player's inventory, with an
 * optional button row below. Items can only be taken out.
 */
public class GraveGui implements InventoryHolder {

    private static final int BUTTON_ROW = 45;
    private static final int INFO_SLOT = 48;
    private static final int TAKE_ALL_SLOT = 50;

    private final RexGraves plugin;
    private final Grave grave;
    private final Inventory inventory;
    /** Slots below this hold grave items, the rest are buttons. */
    private final int itemSlots;
    private final AtomicBoolean syncPending = new AtomicBoolean();
    private volatile boolean detached;

    public GraveGui(RexGraves plugin, Grave grave) {
        this.plugin = plugin;
        this.grave = grave;

        int needed = Math.max(usedLength(grave.getItems()), 9);
        boolean buttons = plugin.getConfigManager().guiButtons() && needed <= BUTTON_ROW;
        int size = Math.max(plugin.getConfigManager().guiSize(), ((needed + 8) / 9) * 9);
        size = buttons ? 54 : Math.min(54, size);
        this.itemSlots = buttons ? BUTTON_ROW : size;

        Map<String, String> placeholders = plugin.getGraveManager().placeholders(grave, 1);
        this.inventory = Bukkit.createInventory(this, size,
                MessageService.parse(plugin.getConfigManager().guiTitle(), placeholders));
        ItemStack[] items = grave.getItems();
        for (int i = 0; i < items.length && i < itemSlots; i++) {
            if (items[i] != null && !items[i].getType().isAir()) {
                inventory.setItem(i, items[i].clone());
            }
        }
        if (buttons) {
            ItemStack filler = MenuItems.fromConfig(plugin, "gui.filler", placeholders);
            for (int slot = BUTTON_ROW; slot < size; slot++) {
                inventory.setItem(slot, filler);
            }
            inventory.setItem(INFO_SLOT, MenuItems.fromConfig(plugin, "gui.info", placeholders));
            inventory.setItem(TAKE_ALL_SLOT, MenuItems.fromConfig(plugin, "gui.take-all", placeholders));
        }
    }

    /** Index after the last item. Older versions saved graves with empty slots at the end. */
    private static int usedLength(ItemStack[] items) {
        int length = items.length;
        while (length > 0 && (items[length - 1] == null || items[length - 1].getType().isAir())) {
            length--;
        }
        return length;
    }

    public Grave getGrave() {
        return grave;
    }

    public boolean isItemSlot(int rawSlot) {
        return rawSlot >= 0 && rawSlot < itemSlots;
    }

    public boolean isTakeAll(int rawSlot) {
        return itemSlots == BUTTON_ROW && inventory.getSize() > BUTTON_ROW && rawSlot == TAKE_ALL_SLOT;
    }

    /** @return true if the caller should schedule a sync (none pending yet) */
    public boolean markSyncPending() {
        return syncPending.compareAndSet(false, true);
    }

    public void clearSyncPending() {
        syncPending.set(false);
    }

    /** The window no longer belongs to the grave: later clicks and the close event are ignored. */
    public void detach() {
        detached = true;
    }

    public boolean isDetached() {
        return detached;
    }

    /** Copies what is left into the grave and empties the window, so nothing can be taken twice. */
    public void drain() {
        if (!detached) {
            syncFromInventory();
            detached = true;
            inventory.clear();
        }
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public void syncFromInventory() {
        ItemStack[] synced = grave.getItems().clone();
        for (int i = 0; i < synced.length && i < itemSlots; i++) {
            ItemStack item = inventory.getItem(i);
            synced[i] = item == null || item.getType().isAir() ? null : item.clone();
        }
        grave.setItems(synced);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}

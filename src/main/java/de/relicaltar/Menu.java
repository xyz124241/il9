package de.relicaltar;

import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/** Base of all menus. Clicks in the menu are cancelled and passed to click(). Clicks in the player's own inventory work normally. */
abstract class Menu implements InventoryHolder {
    protected Inventory inv;

    @Override
    public @NotNull Inventory getInventory() {
        return inv;
    }

    /** Click inside the menu (already cancelled). */
    abstract void click(InventoryClickEvent e);

    /** Shift-click on an item in the player's own inventory (already cancelled). */
    void bottomShiftClick(InventoryClickEvent e) { }
}

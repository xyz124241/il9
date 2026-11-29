package de.relicaltar;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

final class MenuListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu menu)) return;
        int top = e.getView().getTopInventory().getSize();
        if (e.getRawSlot() >= 0 && e.getRawSlot() < top) {
            e.setCancelled(true);
            menu.click(e);
            return;
        }
        if (e.getRawSlot() < 0) return; // outside the window: normal behaviour
        // Player's own inventory: picking up / placing items is allowed (needed to put items on the cursor).
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
        } else if (e.isShiftClick()) {
            e.setCancelled(true);
            menu.bottomShiftClick(e);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu)) return;
        int top = e.getView().getTopInventory().getSize();
        for (int raw : e.getRawSlots()) {
            if (raw < top) {
                e.setCancelled(true);
                return;
            }
        }
    }
}
